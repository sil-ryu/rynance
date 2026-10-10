package com.rynance.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.fragment.app.FragmentActivity
import com.rynance.app.ui.LocalAppContainer
import com.rynance.app.ui.navigation.RynanceRoot
import com.rynance.app.ui.theme.RynanceTheme

/** Single activity. Extends FragmentActivity because BiometricPrompt requires it. */
class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val container = (application as RynanceApp).container
        setContent {
            RynanceTheme {
                CompositionLocalProvider(LocalAppContainer provides container) {
                    RynanceRoot(container)
                }
            }
        }
    }
}
