package com.rynance.app.ui.codex

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rynance.app.data.prefs.UserPreferences
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.dto.AllocationPreviewDto
import com.rynance.app.data.remote.dto.BankLinkDto
import com.rynance.app.data.remote.dto.BankProvider
import com.rynance.app.data.remote.dto.PendingChangeDto
import com.rynance.app.data.remote.dto.SettingsDto
import com.rynance.app.data.remote.dto.UserDto
import com.rynance.app.data.repo.AuthRepository
import com.rynance.app.data.repo.FinanceRepository
import com.rynance.app.data.repo.SettingsRepository
import com.rynance.app.domain.model.AllocationMath
import com.rynance.app.domain.model.BaseUrl
import com.rynance.app.domain.model.Iban
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CodexUiState(
    val user: UserDto? = null,
    val settings: SettingsDto? = null,
    val pending: List<PendingChangeDto> = emptyList(),
    val draft: SettingsDraft? = null,
    val serverPreview: AllocationPreviewDto? = null,
    val previewIncomeMinor: Long? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val saving: Boolean = false,
    val saveError: String? = null,
    val lastApplied: List<String> = emptyList(),
    val lastDeferred: List<String> = emptyList(),
    val cancellingPendingId: String? = null,
    val links: List<BankLinkDto> = emptyList(),
    val linkProvider: BankProvider = BankProvider.KUVEYTTURK,
    val ibanInput: String = "",
    val ibanTouched: Boolean = false,
    val linkBusy: Boolean = false,
    val syncing: Boolean = false,
    /** Bank login URL waiting to be opened in the browser. */
    val connectUrl: String? = null,
    val baseUrl: String = "",
    val defaultBaseUrl: String = "",
    val message: String? = null,
) {
    val patchIsEmpty: Boolean
        get() {
            val u = user ?: return true
            val s = settings ?: return true
            val d = draft ?: return true
            return d.toPatch(u, s).isEmpty
        }
    val ibanError: String? get() = if (ibanTouched) Iban.validationMessage(ibanInput) else null
}

@OptIn(FlowPreview::class)
class CodexViewModel(
    private val settingsRepo: SettingsRepository,
    private val finance: FinanceRepository,
    private val auth: AuthRepository,
    private val prefs: UserPreferences,
) : ViewModel() {

    private val _state = MutableStateFlow(CodexUiState(defaultBaseUrl = prefs.buildDefaultBaseUrl))
    val state: StateFlow<CodexUiState> = _state.asStateFlow()

    private val previewIncome = MutableStateFlow<Long?>(null)

    init {
        load()
        loadLinks()
        viewModelScope.launch {
            prefs.effectiveBaseUrl.collect { url -> _state.update { it.copy(baseUrl = url) } }
        }
        viewModelScope.launch {
            previewIncome
                .filterNotNull()
                .debounce(400)
                .distinctUntilChanged()
                .collectLatest { income ->
                    val r = finance.previewAllocation(income)
                    if (r is ApiResult.Success) {
                        _state.update { it.copy(serverPreview = r.data, previewIncomeMinor = income) }
                    }
                }
        }
    }

    fun load() {
        _state.update { it.copy(loading = it.settings == null, error = null) }
        viewModelScope.launch {
            when (val r = settingsRepo.me()) {
                is ApiResult.Success -> {
                    val me = r.data
                    _state.update {
                        it.copy(
                            user = me.user,
                            settings = me.settings,
                            pending = me.pendingChanges,
                            draft = SettingsDraft.from(me.user, me.settings),
                            loading = false,
                        )
                    }
                    previewIncome.value = me.settings.monthlyIncomeMinor
                }
                is ApiResult.Failure -> _state.update {
                    it.copy(
                        loading = false,
                        error = if (it.settings == null) r.error.message else null,
                        message = if (it.settings != null) r.error.message else null,
                    )
                }
            }
        }
    }

    // ---- Draft editing ----

    private fun edit(transform: (SettingsDraft) -> SettingsDraft) {
        _state.update { s -> s.draft?.let { s.copy(draft = transform(it), saveError = null) } ?: s }
    }

    fun onName(v: String) = edit { it.copy(name = v) }
    fun onOccupation(v: String) = edit { it.copy(occupation = v) }
    fun onIncome(v: String) {
        edit { it.copy(incomeText = v) }
        _state.value.draft?.incomeMinor?.let { previewIncome.value = it }
    }
    fun onSavings(v: Int) = edit { it.copy(savingsPct = AllocationMath.clampSavings(v, it.investPct)) }
    fun onInvest(v: Int) = edit { it.copy(investPct = AllocationMath.clampInvest(v, it.savingsPct)) }
    fun onInvestShort(v: Int) = edit { it.copy(investShortPct = v.coerceIn(0, 100)) }
    fun onPayday(v: Int) = edit { it.copy(paydayDay = v.coerceIn(1, 28)) }
    fun onCooldown(v: Int) = edit { it.copy(emergencyCooldownHours = v.coerceIn(0, 168)) }
    fun onNotice(v: Int) = edit { it.copy(tripNoticeDays = v.coerceIn(0, 90)) }
    fun onTripMax(v: Int) = edit { it.copy(tripMaxPct = v.coerceIn(0, 100)) }

    fun resetDraft() {
        val s = _state.value
        val u = s.user ?: return
        val st = s.settings ?: return
        _state.update { it.copy(draft = SettingsDraft.from(u, st), saveError = null) }
        previewIncome.value = st.monthlyIncomeMinor
    }

    /** Call only after the biometric gate succeeded. */
    fun save() {
        val s = _state.value
        val user = s.user ?: return
        val settings = s.settings ?: return
        val draft = s.draft ?: return
        draft.validationError?.let { err ->
            _state.update { it.copy(saveError = err) }
            return
        }
        val patch = draft.toPatch(user, settings)
        if (patch.isEmpty) return
        _state.update { it.copy(saving = true, saveError = null) }
        viewModelScope.launch {
            when (val r = settingsRepo.updateSettings(patch)) {
                is ApiResult.Success -> {
                    val res = r.data
                    val newUser = user.copy(
                        name = if ("name" in res.applied) patch.name ?: user.name else user.name,
                        occupation = if ("occupation" in res.applied) patch.occupation else user.occupation,
                    )
                    val msg = buildString {
                        append("Sealed ${res.applied.size} change")
                        if (res.applied.size != 1) append("s")
                        if (res.deferred.isNotEmpty()) append(" · ${res.deferred.size} deferred 7 days")
                    }
                    _state.update {
                        it.copy(
                            user = newUser,
                            settings = res.settings,
                            pending = res.pendingChanges,
                            draft = SettingsDraft.from(newUser, res.settings),
                            saving = false,
                            lastApplied = res.applied,
                            lastDeferred = res.deferred,
                            message = msg,
                        )
                    }
                    previewIncome.value = res.settings.monthlyIncomeMinor
                }
                is ApiResult.Failure -> _state.update { it.copy(saving = false, saveError = r.error.message) }
            }
        }
    }

    fun cancelPending(id: String) {
        if (_state.value.cancellingPendingId != null) return
        _state.update { it.copy(cancellingPendingId = id) }
        viewModelScope.launch {
            when (val r = settingsRepo.cancelPendingChange(id)) {
                is ApiResult.Success -> _state.update {
                    it.copy(
                        pending = r.data,
                        cancellingPendingId = null,
                        message = "Pending change withdrawn. Your protection stays as it is.",
                    )
                }
                is ApiResult.Failure -> _state.update { it.copy(cancellingPendingId = null, message = r.error.message) }
            }
        }
    }

    fun dismissLastResult() = _state.update { it.copy(lastApplied = emptyList(), lastDeferred = emptyList()) }

    // ---- Bank ----

    fun loadLinks() {
        viewModelScope.launch {
            when (val r = settingsRepo.bankLinks()) {
                is ApiResult.Success -> _state.update { it.copy(links = r.data) }
                is ApiResult.Failure -> Unit // the bank card shows "no link"; errors surface on actions
            }
        }
    }

    fun onProvider(p: BankProvider) = _state.update { it.copy(linkProvider = p) }
    fun onIban(v: String) = _state.update { it.copy(ibanInput = v.uppercase(), ibanTouched = false) }
    fun touchIban() = _state.update { it.copy(ibanTouched = true) }

    /** Validates first; returns false (and shows the error) when the IBAN is invalid. */
    fun canLink(): Boolean {
        val ok = Iban.isValidTr(_state.value.ibanInput)
        if (!ok) _state.update { it.copy(ibanTouched = true) }
        return ok
    }

    /** Call only after the biometric gate succeeded. */
    fun linkBank() {
        val s = _state.value
        if (!Iban.isValidTr(s.ibanInput)) return
        _state.update { it.copy(linkBusy = true) }
        viewModelScope.launch {
            when (val r = settingsRepo.linkBank(s.linkProvider, Iban.normalize(s.ibanInput))) {
                is ApiResult.Success -> {
                    _state.update {
                        it.copy(
                            linkBusy = false,
                            ibanInput = "",
                            ibanTouched = false,
                            message = "Linked ${r.data.ibanMasked}",
                        )
                    }
                    loadLinks()
                }
                is ApiResult.Failure -> _state.update { it.copy(linkBusy = false, message = r.error.message) }
            }
        }
    }

    /** Call only after the biometric gate succeeded. */
    fun unlink(id: String) {
        _state.update { it.copy(linkBusy = true) }
        viewModelScope.launch {
            when (val r = settingsRepo.unlinkBank(id)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(linkBusy = false, message = "Bank unlinked.") }
                    loadLinks()
                }
                is ApiResult.Failure -> _state.update { it.copy(linkBusy = false, message = r.error.message) }
            }
        }
    }

    /** Call only after the biometric gate succeeded. */
    fun connectKuveytTurk() {
        _state.update { it.copy(linkBusy = true) }
        viewModelScope.launch {
            when (val r = settingsRepo.connectKuveytTurk()) {
                is ApiResult.Success -> _state.update {
                    it.copy(linkBusy = false, connectUrl = r.data, message = "Log in at Kuveyt Türk, approve, then come back and tap Sync.")
                }
                is ApiResult.Failure -> _state.update { it.copy(linkBusy = false, message = r.error.message) }
            }
        }
    }

    fun connectUrlOpened() = _state.update { it.copy(connectUrl = null) }

    fun syncBank() {
        if (_state.value.syncing) return
        _state.update { it.copy(syncing = true) }
        viewModelScope.launch {
            val msg = when (val r = finance.syncBank()) {
                is ApiResult.Success ->
                    "Synced: ${r.data.imported} new · ${r.data.allocations.size} allocation(s)"
                is ApiResult.Failure -> r.error.message
            }
            _state.update { it.copy(syncing = false, message = msg) }
            loadLinks()
        }
    }

    // ---- Server & session ----

    /** Call only after the biometric gate succeeded. Returns false when the URL is invalid. */
    fun saveBaseUrl(raw: String): Boolean {
        val normalized = if (raw.isBlank()) null else (BaseUrl.normalize(raw) ?: return false)
        viewModelScope.launch {
            prefs.setBaseUrlOverride(normalized)
            _state.update { it.copy(message = "Server set to ${normalized ?: it.defaultBaseUrl}") }
        }
        return true
    }

    fun logout() {
        viewModelScope.launch { auth.logout() }
    }

    fun messageShown() = _state.update { it.copy(message = null) }
}
