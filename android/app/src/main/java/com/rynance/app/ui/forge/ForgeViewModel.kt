package com.rynance.app.ui.forge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.dto.InvestResponse
import com.rynance.app.data.remote.dto.Sleeve
import com.rynance.app.data.remote.dto.TradeDto
import com.rynance.app.data.repo.FinanceRepository
import com.rynance.app.domain.model.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ForgeAction { REBALANCE, HARVEST }

data class ForgeUiState(
    val invest: InvestResponse? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val selected: Sleeve = Sleeve.SHORT,
    val busy: ForgeAction? = null,
    val trades: List<TradeDto>? = null,
    val message: String? = null,
)

class ForgeViewModel(private val finance: FinanceRepository) : ViewModel() {

    private val _state = MutableStateFlow(ForgeUiState())
    val state: StateFlow<ForgeUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = it.invest == null, error = null) }
        viewModelScope.launch {
            when (val r = finance.invest()) {
                is ApiResult.Success -> _state.update { it.copy(invest = r.data, loading = false) }
                is ApiResult.Failure -> _state.update {
                    it.copy(
                        loading = false,
                        error = if (it.invest == null) r.error.message else null,
                        message = if (it.invest != null) r.error.message else null,
                    )
                }
            }
        }
    }

    fun select(sleeve: Sleeve) = _state.update { it.copy(selected = sleeve) }

    fun rebalance() {
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = ForgeAction.REBALANCE) }
        viewModelScope.launch {
            when (val r = finance.rebalance()) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            busy = null,
                            trades = r.data.trades,
                            message = if (r.data.trades.isEmpty()) "Already balanced. No trades needed." else null,
                        )
                    }
                    load()
                }
                is ApiResult.Failure -> _state.update { it.copy(busy = null, message = r.error.message) }
            }
        }
    }

    fun harvest() {
        if (_state.value.busy != null) return
        _state.update { it.copy(busy = ForgeAction.HARVEST) }
        viewModelScope.launch {
            when (val r = finance.harvest()) {
                is ApiResult.Success -> {
                    val msg = if (r.data.harvestedMinor > 0) {
                        "Harvested ${Money.format(r.data.harvestedMinor)} into your Allowance."
                    } else {
                        "Nothing to harvest yet. The short sleeve has no gains above cost."
                    }
                    _state.update { it.copy(busy = null, message = msg) }
                    load()
                }
                is ApiResult.Failure -> _state.update { it.copy(busy = null, message = r.error.message) }
            }
        }
    }

    fun tradesShown() = _state.update { it.copy(trades = null) }
    fun messageShown() = _state.update { it.copy(message = null) }
}
