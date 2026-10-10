package com.rynance.app.ui.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.dto.UnlockReason
import com.rynance.app.data.remote.dto.UnlockStatus
import com.rynance.app.data.remote.dto.VaultResponse
import com.rynance.app.data.repo.FinanceRepository
import com.rynance.app.domain.model.Money
import com.rynance.app.domain.model.TimeFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class VaultUiState(
    val vault: VaultResponse? = null,
    val loading: Boolean = true,
    val error: String? = null,
    /** id of the request currently being released/cancelled */
    val busyId: String? = null,
    val submitting: Boolean = false,
    /** error shown inside the request sheet (422 rule violations, validation) */
    val sheetError: String? = null,
    val sheetErrorIsRule: Boolean = false,
    /** 422 from release, shown on the main screen */
    val violation: String? = null,
    val message: String? = null,
    /** increments when a request was created, so the sheet can close */
    val createdSignal: Int = 0,
) {
    val pendingAmountMinor: Long
        get() = vault?.requests?.filter { it.status == UnlockStatus.PENDING }?.sumOf { it.amountMinor } ?: 0L
    val hasPending: Boolean
        get() = vault?.requests?.any { it.status == UnlockStatus.PENDING } == true
}

class VaultViewModel(private val finance: FinanceRepository) : ViewModel() {

    private val _state = MutableStateFlow(VaultUiState())
    val state: StateFlow<VaultUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        _state.update { it.copy(loading = it.vault == null, error = null) }
        viewModelScope.launch {
            when (val r = finance.vault()) {
                is ApiResult.Success -> _state.update { it.copy(vault = r.data, loading = false, error = null) }
                is ApiResult.Failure -> _state.update {
                    it.copy(
                        loading = false,
                        error = if (it.vault == null) r.error.message else null,
                        message = if (it.vault != null) r.error.message else null,
                    )
                }
            }
        }
    }

    fun create(reason: UnlockReason, amountMinor: Long, note: String, tripStartDate: LocalDate?) {
        if (_state.value.submitting) return
        _state.update { it.copy(submitting = true, sheetError = null, sheetErrorIsRule = false) }
        viewModelScope.launch {
            when (val r = finance.requestUnlock(reason, amountMinor, note, tripStartDate?.toString())) {
                is ApiResult.Success -> {
                    val remaining = TimeFormat.millisUntil(r.data.availableAt, System.currentTimeMillis())
                    val msg = if (remaining > 0) {
                        "Request sealed. ${Money.format(r.data.amountMinor)} opens ${TimeFormat.dateTime(r.data.availableAt)}."
                    } else {
                        "Request sealed. ${Money.format(r.data.amountMinor)} is ready to release."
                    }
                    _state.update {
                        it.copy(submitting = false, message = msg, createdSignal = it.createdSignal + 1)
                    }
                    load()
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(
                        submitting = false,
                        sheetError = r.error.message,
                        sheetErrorIsRule = r.error.isRuleViolation,
                    )
                }
            }
        }
    }

    fun release(id: String) = act(id) { finance.releaseUnlock(id) to "Released to your allowance. Spend it on what you promised." }

    fun cancel(id: String) = act(id) { finance.cancelUnlock(id) to "Request cancelled. The vault stays sealed — well done." }

    private fun act(
        id: String,
        call: suspend () -> Pair<ApiResult<*>, String>,
    ) {
        if (_state.value.busyId != null) return
        _state.update { it.copy(busyId = id, violation = null) }
        viewModelScope.launch {
            val (result, successMessage) = call()
            when (result) {
                is ApiResult.Success -> {
                    _state.update { it.copy(busyId = null, message = successMessage) }
                    load()
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(
                        busyId = null,
                        violation = if (result.error.isRuleViolation) result.error.message else null,
                        message = if (result.error.isRuleViolation) null else result.error.message,
                    )
                }
            }
        }
    }

    fun clearSheetError() = _state.update { it.copy(sheetError = null, sheetErrorIsRule = false) }
    fun dismissViolation() = _state.update { it.copy(violation = null) }
    fun messageShown() = _state.update { it.copy(message = null) }
}
