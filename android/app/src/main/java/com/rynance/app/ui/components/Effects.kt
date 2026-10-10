package com.rynance.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import com.rynance.app.ui.LocalSnackbarHostState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shows [message] once in the shared snackbar, then immediately calls [onShown] to consume it. */
@Composable
fun MessageEffect(message: String?, onShown: () -> Unit) {
    val snackbar = LocalSnackbarHostState.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(message) {
        if (message != null) {
            // Separate scope: consuming the message must not cancel the visible snackbar.
            scope.launch { snackbar.showSnackbar(message) }
            onShown()
        }
    }
}

/** Wall-clock millis that ticks every [tickMillis] — drives live countdowns. */
@Composable
fun rememberNow(tickMillis: Long = 1_000L): State<Long> =
    produceState(initialValue = System.currentTimeMillis(), tickMillis) {
        while (true) {
            delay(tickMillis)
            value = System.currentTimeMillis()
        }
    }
