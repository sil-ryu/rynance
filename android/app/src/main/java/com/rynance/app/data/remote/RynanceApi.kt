package com.rynance.app.data.remote

import com.rynance.app.data.remote.dto.AllocationPreviewDto
import com.rynance.app.data.remote.dto.AllocationPreviewRequest
import com.rynance.app.data.remote.dto.AllocationsResponse
import com.rynance.app.data.remote.dto.AuthResponse
import com.rynance.app.data.remote.dto.BankLinkResponse
import com.rynance.app.data.remote.dto.BankLinksResponse
import com.rynance.app.data.remote.dto.ConnectResponse
import com.rynance.app.data.remote.dto.CreateBankLinkRequest
import com.rynance.app.data.remote.dto.CreateUnlockRequest
import com.rynance.app.data.remote.dto.DashboardResponse
import com.rynance.app.data.remote.dto.HarvestResponse
import com.rynance.app.data.remote.dto.HealthResponse
import com.rynance.app.data.remote.dto.InsightsResponse
import com.rynance.app.data.remote.dto.InvestResponse
import com.rynance.app.data.remote.dto.LoginRequest
import com.rynance.app.data.remote.dto.MeResponse
import com.rynance.app.data.remote.dto.OkResponse
import com.rynance.app.data.remote.dto.PendingChangesResponse
import com.rynance.app.data.remote.dto.RebalanceResponse
import com.rynance.app.data.remote.dto.RegisterRequest
import com.rynance.app.data.remote.dto.SettingsPatchRequest
import com.rynance.app.data.remote.dto.SettingsPatchResponse
import com.rynance.app.data.remote.dto.SyncResponse
import com.rynance.app.data.remote.dto.TransactionResponse
import com.rynance.app.data.remote.dto.TransactionsPage
import com.rynance.app.data.remote.dto.UnlockRequestResponse
import com.rynance.app.data.remote.dto.UpdateTransactionRequest
import com.rynance.app.data.remote.dto.VaultResponse
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Rynance API v1. Paths are relative to the base URL, which always ends in `/api/v1/`.
 * Non-2xx responses throw retrofit2.HttpException; see [ErrorMapper].
 */
interface RynanceApi {

    // Health & auth
    @GET("health")
    suspend fun health(): HealthResponse

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequest): AuthResponse

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    // Profile & settings
    @GET("me")
    suspend fun me(): MeResponse

    @PATCH("settings")
    suspend fun patchSettings(@Body body: SettingsPatchRequest): SettingsPatchResponse

    @DELETE("settings/pending/{id}")
    suspend fun cancelPendingChange(@Path("id") id: String): PendingChangesResponse

    // Dashboard
    @GET("dashboard")
    suspend fun dashboard(): DashboardResponse

    // Bank
    @GET("bank/links")
    suspend fun bankLinks(): BankLinksResponse

    @POST("bank/links")
    suspend fun createBankLink(@Body body: CreateBankLinkRequest): BankLinkResponse

    @DELETE("bank/links/{id}")
    suspend fun deleteBankLink(@Path("id") id: String): OkResponse

    @POST("bank/sync")
    suspend fun syncBank(): SyncResponse

    @POST("bank/kuveytturk/connect")
    suspend fun connectKuveytTurk(): ConnectResponse

    // Transactions & allocations
    @GET("transactions")
    suspend fun transactions(
        @Query("limit") limit: Int,
        @Query("before") before: String?,
        @Query("category") category: String?,
    ): TransactionsPage

    @PATCH("transactions/{id}")
    suspend fun updateTransaction(
        @Path("id") id: String,
        @Body body: UpdateTransactionRequest,
    ): TransactionResponse

    @GET("allocations")
    suspend fun allocations(): AllocationsResponse

    @POST("allocations/preview")
    suspend fun previewAllocation(@Body body: AllocationPreviewRequest): AllocationPreviewDto

    // Vault
    @GET("vault")
    suspend fun vault(): VaultResponse

    @POST("vault/unlocks")
    suspend fun createUnlock(@Body body: CreateUnlockRequest): UnlockRequestResponse

    @POST("vault/unlocks/{id}/release")
    suspend fun releaseUnlock(@Path("id") id: String): UnlockRequestResponse

    @POST("vault/unlocks/{id}/cancel")
    suspend fun cancelUnlock(@Path("id") id: String): UnlockRequestResponse

    // Invest
    @GET("invest")
    suspend fun invest(): InvestResponse

    @POST("invest/rebalance")
    suspend fun rebalance(): RebalanceResponse

    @POST("invest/harvest")
    suspend fun harvest(): HarvestResponse

    // Insights
    @GET("insights")
    suspend fun insights(@Query("month") month: String): InsightsResponse
}
