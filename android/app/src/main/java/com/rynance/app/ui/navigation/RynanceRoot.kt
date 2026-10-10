package com.rynance.app.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rynance.app.AppContainer
import com.rynance.app.AuthState
import com.rynance.app.ui.LocalSnackbarHostState
import com.rynance.app.ui.auth.AuthScreen
import com.rynance.app.ui.components.EnsoSpinner
import com.rynance.app.ui.forge.ForgeScreen
import com.rynance.app.ui.codex.CodexScreen
import com.rynance.app.ui.oracle.OracleScreen
import com.rynance.app.ui.purse.PurseScreen
import com.rynance.app.ui.sanctum.SanctumScreen
import com.rynance.app.ui.theme.BrassDim
import com.rynance.app.ui.theme.Jade
import com.rynance.app.ui.theme.JadeDeep
import com.rynance.app.ui.theme.MutedInk
import com.rynance.app.ui.theme.Obsidian
import com.rynance.app.ui.theme.Parchment
import com.rynance.app.ui.theme.RuneShapes
import com.rynance.app.ui.theme.Slate
import com.rynance.app.ui.theme.SlateRaised
import com.rynance.app.ui.vault.VaultScreen

/** Bottom-nav destinations: themed title + plain subtitle. */
enum class TopDestination(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
) {
    SANCTUM("sanctum", "Sanctum", "Dashboard", Icons.Filled.Home),
    VAULT("vault", "Vault", "Savings lock", Icons.Filled.Lock),
    FORGE("forge", "Forge", "Investments", Icons.Filled.Build),
    PURSE("purse", "Purse", "Allowance & transactions", Icons.Filled.ShoppingCart),
    ORACLE("oracle", "Oracle", "Insights", Icons.Filled.Star),
    CODEX("codex", "Codex", "Settings", Icons.Filled.Settings),
}

@Composable
fun RynanceRoot(container: AppContainer) {
    val authState by container.authState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CompositionLocalProvider(LocalSnackbarHostState provides snackbar) {
        when (authState) {
            AuthState.Loading -> Splash()
            AuthState.LoggedOut -> Scaffold(
                containerColor = Obsidian,
                snackbarHost = { RuneSnackbarHost(snackbar) },
            ) { padding ->
                AuthScreen(Modifier.padding(padding))
            }
            AuthState.LoggedIn -> MainScaffold(snackbar)
        }
    }
}

@Composable
private fun Splash() {
    Box(
        Modifier
            .fillMaxSize()
            .background(Obsidian),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EnsoSpinner(size = 96.dp)
            Spacer(Modifier.height(20.dp))
            Text("RYNANCE", style = MaterialTheme.typography.headlineMedium, color = Parchment)
        }
    }
}

@Composable
private fun RuneSnackbarHost(state: SnackbarHostState) {
    SnackbarHost(state) { data ->
        Snackbar(
            snackbarData = data,
            shape = RuneShapes.Plate,
            containerColor = SlateRaised,
            contentColor = Parchment,
            actionColor = Jade,
        )
    }
}

@Composable
private fun MainScaffold(snackbar: SnackbarHostState) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    RequestNotificationPermission()

    Scaffold(
        containerColor = Obsidian,
        snackbarHost = { RuneSnackbarHost(snackbar) },
        bottomBar = {
            RuneNavigationBar(currentRoute = currentRoute) { dest -> navController.navigateTop(dest) }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = TopDestination.SANCTUM.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(TopDestination.SANCTUM.route) {
                SanctumScreen(
                    onOpenVault = { navController.navigateTop(TopDestination.VAULT) },
                    onOpenPurse = { navController.navigateTop(TopDestination.PURSE) },
                )
            }
            composable(TopDestination.VAULT.route) { VaultScreen() }
            composable(TopDestination.FORGE.route) { ForgeScreen() }
            composable(TopDestination.PURSE.route) { PurseScreen() }
            composable(TopDestination.ORACLE.route) { OracleScreen() }
            composable(TopDestination.CODEX.route) { CodexScreen() }
        }
    }
}

private fun NavHostController.navigateTop(dest: TopDestination) {
    navigate(dest.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun RuneNavigationBar(currentRoute: String?, onSelect: (TopDestination) -> Unit) {
    NavigationBar(
        containerColor = Slate,
        tonalElevation = 0.dp,
        modifier = Modifier.drawBehind {
            drawLine(BrassDim, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
        },
    ) {
        TopDestination.entries.forEach { dest ->
            NavigationBarItem(
                selected = currentRoute == dest.route,
                onClick = { onSelect(dest) },
                icon = { Icon(dest.icon, contentDescription = null) },
                label = {
                    Text(dest.title, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Jade,
                    selectedTextColor = Jade,
                    indicatorColor = JadeDeep.copy(alpha = 0.55f),
                    unselectedIconColor = MutedInk,
                    unselectedTextColor = MutedInk,
                ),
            )
        }
    }
}

@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { /* best effort */ }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

