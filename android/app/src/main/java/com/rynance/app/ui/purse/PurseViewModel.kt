package com.rynance.app.ui.purse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.dto.Category
import com.rynance.app.data.remote.dto.DashboardResponse
import com.rynance.app.data.remote.dto.TransactionDto
import com.rynance.app.data.repo.FinanceRepository
import com.rynance.app.ui.components.label
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PurseUiState(
    val dashboard: DashboardResponse? = null,
    val items: List<TransactionDto> = emptyList(),
    val nextBefore: String? = null,
    val endReached: Boolean = false,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val refreshing: Boolean = false,
    val filter: Category? = null,
    val error: String? = null,
    val message: String? = null,
    val savingCategory: Boolean = false,
)

class PurseViewModel(private val finance: FinanceRepository) : ViewModel() {

    private val _state = MutableStateFlow(PurseUiState())
    val state: StateFlow<PurseUiState> = _state.asStateFlow()

    /** Bumped on every reset so late pages from an old filter are dropped. */
    private var generation = 0

    init {
        reload(initial = true)
    }

    fun refresh() = reload(initial = false)

    private fun reload(initial: Boolean) {
        val gen = ++generation
        val filter = _state.value.filter
        _state.update {
            it.copy(
                loading = initial || it.items.isEmpty(),
                refreshing = !initial,
                error = null,
                loadingMore = false,
            )
        }
        viewModelScope.launch {
            finance.dashboard().let { r ->
                if (r is ApiResult.Success) _state.update { it.copy(dashboard = r.data) }
            }
        }
        viewModelScope.launch {
            val r = finance.transactions(before = null, category = filter)
            if (gen != generation) return@launch
            when (r) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        items = r.data.items,
                        nextBefore = r.data.nextBefore,
                        endReached = r.data.nextBefore == null,
                        loading = false,
                        refreshing = false,
                    )
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = if (it.items.isEmpty()) r.error.message else null,
                        message = if (it.items.isNotEmpty()) r.error.message else null,
                    )
                }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || s.endReached || s.nextBefore == null) return
        val gen = generation
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            val r = finance.transactions(before = s.nextBefore, category = s.filter)
            if (gen != generation) return@launch
            when (r) {
                is ApiResult.Success -> _state.update {
                    val known = it.items.mapTo(HashSet()) { tx -> tx.id }
                    it.copy(
                        items = it.items + r.data.items.filter { tx -> tx.id !in known },
                        nextBefore = r.data.nextBefore,
                        endReached = r.data.nextBefore == null,
                        loadingMore = false,
                    )
                }
                is ApiResult.Failure -> _state.update { it.copy(loadingMore = false, message = r.error.message) }
            }
        }
    }

    fun setFilter(category: Category?) {
        if (_state.value.filter == category) return
        _state.update { it.copy(filter = category, items = emptyList(), nextBefore = null, endReached = false) }
        reload(initial = true)
    }

    fun recategorize(tx: TransactionDto, category: Category, onDone: () -> Unit) {
        if (tx.category == category) {
            onDone()
            return
        }
        _state.update { it.copy(savingCategory = true) }
        viewModelScope.launch {
            when (val r = finance.recategorize(tx.id, category)) {
                is ApiResult.Success -> {
                    val updated = r.data
                    val who = updated.merchant?.takeIf { it.isNotBlank() } ?: "this merchant"
                    _state.update { s ->
                        val items = if (s.filter != null && s.filter != updated.category) {
                            s.items.filterNot { it.id == updated.id }
                        } else {
                            s.items.map { if (it.id == updated.id) updated else it }
                        }
                        s.copy(
                            items = items,
                            savingCategory = false,
                            message = "Learned: $who → ${updated.category.label()}. Future ones will follow.",
                        )
                    }
                    onDone()
                }
                is ApiResult.Failure -> _state.update { it.copy(savingCategory = false, message = r.error.message) }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(message = null) }
}
