package com.rynance.app.ui.oracle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.dto.InsightsResponse
import com.rynance.app.data.repo.FinanceRepository
import com.rynance.app.domain.model.TimeFormat
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

data class OracleUiState(
    val month: YearMonth = YearMonth.now(),
    val insights: InsightsResponse? = null,
    val loading: Boolean = true,
    val error: String? = null,
) {
    val canGoForward: Boolean get() = month.isBefore(YearMonth.now())
}

class OracleViewModel(private val finance: FinanceRepository) : ViewModel() {

    private val _state = MutableStateFlow(OracleUiState())
    val state: StateFlow<OracleUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        load()
    }

    fun previousMonth() = setMonth(_state.value.month.minusMonths(1))

    fun nextMonth() {
        if (_state.value.canGoForward) setMonth(_state.value.month.plusMonths(1))
    }

    private fun setMonth(month: YearMonth) {
        _state.update { it.copy(month = month, insights = null) }
        load()
    }

    fun load() {
        val month = _state.value.month
        _state.update { it.copy(loading = true, error = null) }
        job?.cancel()
        job = viewModelScope.launch {
            when (val r = finance.insights(TimeFormat.monthParam(month))) {
                is ApiResult.Success -> _state.update { it.copy(insights = r.data, loading = false) }
                is ApiResult.Failure -> _state.update { it.copy(loading = false, error = r.error.message) }
            }
        }
    }
}
