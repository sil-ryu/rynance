package com.rynance.app.data.repo

import com.rynance.app.data.remote.ApiProvider
import com.rynance.app.data.remote.ApiResult
import com.rynance.app.data.remote.ErrorMapper
import com.rynance.app.data.remote.dto.AllocationPreviewDto
import com.rynance.app.data.remote.dto.AllocationPreviewRequest
import com.rynance.app.data.remote.dto.AllocationRunDto
import com.rynance.app.data.remote.dto.Category
import com.rynance.app.data.remote.dto.CreateUnlockRequest
import com.rynance.app.data.remote.dto.DashboardResponse
import com.rynance.app.data.remote.dto.HarvestResponse
import com.rynance.app.data.remote.dto.InsightsResponse
import com.rynance.app.data.remote.dto.InvestResponse
import com.rynance.app.data.remote.dto.RebalanceResponse
import com.rynance.app.data.remote.dto.SyncResponse
import com.rynance.app.data.remote.dto.TransactionDto
import com.rynance.app.data.remote.dto.TransactionsPage
import com.rynance.app.data.remote.dto.UnlockReason
import com.rynance.app.data.remote.dto.UnlockRequestDto
import com.rynance.app.data.remote.dto.UpdateTransactionRequest
import com.rynance.app.data.remote.dto.VaultResponse
import com.rynance.app.data.remote.map

/** Dashboard, bank sync, transactions, allocations, vault, invest and insights. */
class FinanceRepository(
    apiProvider: ApiProvider,
    errorMapper: ErrorMapper,
) : BaseRepository(apiProvider, errorMapper) {

    suspend fun dashboard(): ApiResult<DashboardResponse> = call { it.dashboard() }

    suspend fun syncBank(): ApiResult<SyncResponse> = call { it.syncBank() }

    suspend fun transactions(
        before: String? = null,
        category: Category? = null,
        limit: Int = PAGE_SIZE,
    ): ApiResult<TransactionsPage> = call { it.transactions(limit, before, category?.name) }

    suspend fun recategorize(id: String, category: Category): ApiResult<TransactionDto> =
        call { it.updateTransaction(id, UpdateTransactionRequest(category)) }.map { it.transaction }

    suspend fun allocations(): ApiResult<List<AllocationRunDto>> = call { it.allocations() }.map { it.items }

    suspend fun previewAllocation(incomeMinor: Long): ApiResult<AllocationPreviewDto> =
        call { it.previewAllocation(AllocationPreviewRequest(incomeMinor)) }

    suspend fun vault(): ApiResult<VaultResponse> = call { it.vault() }

    suspend fun requestUnlock(
        reason: UnlockReason,
        amountMinor: Long,
        note: String,
        tripStartDate: String?,
    ): ApiResult<UnlockRequestDto> = call { api ->
        api.createUnlock(
            CreateUnlockRequest(
                reason = reason,
                amountMinor = amountMinor,
                note = note.trim(),
                tripStartDate = if (reason == UnlockReason.TRIP) tripStartDate else null,
            ),
        )
    }.map { it.request }

    suspend fun releaseUnlock(id: String): ApiResult<UnlockRequestDto> =
        call { it.releaseUnlock(id) }.map { it.request }

    suspend fun cancelUnlock(id: String): ApiResult<UnlockRequestDto> =
        call { it.cancelUnlock(id) }.map { it.request }

    suspend fun invest(): ApiResult<InvestResponse> = call { it.invest() }

    suspend fun rebalance(): ApiResult<RebalanceResponse> = call { it.rebalance() }

    suspend fun harvest(): ApiResult<HarvestResponse> = call { it.harvest() }

    /** [month] is `YYYY-MM`. */
    suspend fun insights(month: String): ApiResult<InsightsResponse> = call { it.insights(month) }

    companion object {
        const val PAGE_SIZE = 50
    }
}
