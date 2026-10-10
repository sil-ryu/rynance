package com.rynance.app.ui.sanctum

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.dto.DashboardResponse
import com.rynance.app.data.repo.FinanceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SanctumUiState(
    val dashboard: DashboardResponse? = null,
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val syncing: Boolean = false,
    val error: String? = null,
    val message: String? = null,
)

class SanctumViewModel(private val finance: FinanceRepository) : ViewModel() {

    private val _state = MutableStateFlow(SanctumUiState())
    val state: StateFlow<SanctumUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = it.dashboard == null, error = null) }
        viewModelScope.launch { fetch() }
    }

    fun refresh() {
        _state.update { it.copy(refreshing = true) }
        viewModelScope.launch { fetch() }
    }

    private suspend fun fetch() {
        when (val r = finance.dashboard()) {
            is ApiResult.Success -> _state.update {
                it.copy(dashboard = r.data, loading = false, refreshing = false, error = null)
            }
            is ApiResult.Failure -> _state.update {
                it.copy(
                    loading = false,
                    refreshing = false,
                    error = if (it.dashboard == null) r.error.message else null,
                    message = if (it.dashboard != null) r.error.message else null,
                )
            }
        }
    }

    fun syncBank() {
        if (_state.value.syncing) return
        _state.update { it.copy(syncing = true) }
        viewModelScope.launch {
            val message = when (val r = finance.syncBank()) {
                is ApiResult.Success -> {
                    val allocations = r.data.allocations.size
                    buildString {
                        append("Synced: ${r.data.imported} new transaction")
                        if (r.data.imported != 1) append("s")
                        if (allocations > 0) {
                            append(" · $allocations income allocation")
                            if (allocations != 1) append("s")
                            append(" sealed")
                        }
                    }
                }
                is ApiResult.Failure -> r.error.message
            }
            _state.update { it.copy(syncing = false, message = message) }
            fetch()
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }
}
