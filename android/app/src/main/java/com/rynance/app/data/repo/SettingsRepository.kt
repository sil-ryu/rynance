package com.rynance.app.data.repo

import com.rynance.app.data.remote.ApiProvider
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.ErrorMapper
import com.rynance.app.data.remote.dto.BankLinkDto
import com.rynance.app.data.remote.dto.BankProvider
import com.rynance.app.data.remote.dto.CreateBankLinkRequest
import com.rynance.app.data.remote.dto.MeResponse
import com.rynance.app.data.remote.dto.PendingChangeDto
import com.rynance.app.data.remote.dto.SettingsPatchRequest
import com.rynance.app.data.remote.dto.SettingsPatchResponse
import com.rynance.app.data.remote.map

/** Profile, settings (with deferred changes) and bank links. */
class SettingsRepository(
    apiProvider: ApiProvider,
    errorMapper: ErrorMapper,
) : BaseRepository(apiProvider, errorMapper) {

    suspend fun me(): ApiResult<MeResponse> = call { it.me() }

    suspend fun updateSettings(patch: SettingsPatchRequest): ApiResult<SettingsPatchResponse> =
        call { it.patchSettings(patch) }

    suspend fun cancelPendingChange(id: String): ApiResult<List<PendingChangeDto>> =
        call { it.cancelPendingChange(id) }.map { it.pendingChanges }

    suspend fun bankLinks(): ApiResult<List<BankLinkDto>> = call { it.bankLinks() }.map { it.links }

    suspend fun linkBank(provider: BankProvider, iban: String): ApiResult<BankLinkDto> =
        call { it.createBankLink(CreateBankLinkRequest(provider, iban)) }.map { it.link }

    suspend fun unlinkBank(id: String): ApiResult<Boolean> = call { it.deleteBankLink(id) }.map { it.ok }

    /** Bank login URL for the Kuveyt Türk consent flow; open it in the browser. */
    suspend fun connectKuveytTurk(): ApiResult<String> = call { it.connectKuveytTurk() }.map { it.authorizeUrl }
}
