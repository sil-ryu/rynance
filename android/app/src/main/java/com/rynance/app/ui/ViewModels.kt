package com.rynance.app.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.rynance.app.AppContainer

/** Manual-DI ViewModel lookup: `val vm = rynanceViewModel { SanctumViewModel(it.financeRepository) }`. */
@Composable
inline fun <reified VM : ViewModel> rynanceViewModel(crossinline create: (AppContainer) -> VM): VM {
    val container = LocalAppContainer.current
    return viewModel(
        factory = viewModelFactory {
            initializer { create(container) }
        },
    )
}
