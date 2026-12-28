package com.rynance.app.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/*
 * Wire objects for Rynance API v1 (docs/API.md). Money is always Long minor units (kuruş),
 * timestamps are ISO-8601 UTC strings, dates are YYYY-MM-DD strings, percentages are Ints.
 */

// ---------- Errors ----------

@Serializable
data class ErrorEnvelope(val error: ErrorBody)

@Serializable
data class ErrorBody(val code: String, val message: String)

// ---------- Core objects ----------

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    val name: String,
    val occupation: String? = null,
    val createdAt: String? = null,
)

@Serializable
data class SettingsDto(
    val monthlyIncomeMinor: Long,
    val currency: String = "TRY",
    val savingsPct: Int,
    val investPct: Int,
    val allowancePct: Int,
    val investShortPct: Int,
    val paydayDay: Int,
    val emergencyCooldownHours: Int,
    val tripNoticeDays: Int,
    val tripMaxPct: Int,
)

@Serializable
data class PendingChangeDto(
    val id: String,
    val field: String,
    val fromValue: JsonElement,
    val toValue: JsonElement,
    val effectiveAt: String,
    val createdAt: String,
)

@Serializable
data class TransactionDto(
    val id: String,
    val bookedAt: String,
    val amountMinor: Long,
    val description: String,
    val merchant: String? = null,
    val category: Category,
    val impulse: Boolean = false,
)

@Serializable
data class AllocationRunDto(
    val id: String,
    val transactionId: String? = null,
    val incomeMinor: Long,
    val vaultMinor: Long,
    val investShortMinor: Long,
    val investLongMinor: Long,
    val allowanceMinor: Long,
    val createdAt: String,
)

@Serializable
data class UnlockRequestDto(
    val id: String,
    val reason: UnlockReason,
    val amountMinor: Long,
    val note: String,
    val tripStartDate: String? = null,
    val status: UnlockStatus,
    val availableAt: String,
    val createdAt: String,
    val resolvedAt: String? = null,
)

@Serializable
data class BankLinkDto(
    val id: String,
    val provider: BankProvider,
    val ibanMasked: String,
    val status: String,
    val lastSyncAt: String? = null,
)

// ---------- Health & auth ----------

@Serializable
data class HealthResponse(val ok: Boolean, val version: String? = null)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    val name: String,
    val occupation: String? = null,
)

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class AuthResponse(val token: String, val user: UserDto)

// ---------- Profile & settings ----------

@Serializable
data class MeResponse(
    val user: UserDto,
    val settings: SettingsDto,
    val pendingChanges: List<PendingChangeDto> = emptyList(),
)

/**
 * PATCH /settings accepts any subset of writable fields. Null fields are omitted from the
 * JSON body (defaults are not encoded and the Json instance uses explicitNulls = false).
 * `allowancePct` and `currency` are intentionally absent (read-only / not writable).
 */
@Serializable
data class SettingsPatchRequest(
    val name: String? = null,
    val occupation: String? = null,
    val monthlyIncomeMinor: Long? = null,
    val savingsPct: Int? = null,
    val investPct: Int? = null,
    val investShortPct: Int? = null,
    val paydayDay: Int? = null,
    val emergencyCooldownHours: Int? = null,
    val tripNoticeDays: Int? = null,
    val tripMaxPct: Int? = null,
) {
    val isEmpty: Boolean
        get() = this == SettingsPatchRequest()
}

@Serializable
data class SettingsPatchResponse(
    val settings: SettingsDto,
    val pendingChanges: List<PendingChangeDto> = emptyList(),
    val applied: List<String> = emptyList(),
    val deferred: List<String> = emptyList(),
)

@Serializable
data class PendingChangesResponse(val pendingChanges: List<PendingChangeDto> = emptyList())

// ---------- Dashboard ----------

@Serializable
data class BalancesDto(
    val vaultMinor: Long,
    val investShortMinor: Long,
    val investLongMinor: Long,
    val allowanceMinor: Long,
    val netWorthMinor: Long,
)

@Serializable
data class MonthSummaryDto(
    val label: String,
    val incomeMinor: Long,
    val spentMinor: Long,
    val allowanceBudgetMinor: Long,
    val dailySafeSpendMinor: Long,
    val daysUntilPayday: Int,
)

@Serializable
data class DashboardResponse(
    val balances: BalancesDto,
    val month: MonthSummaryDto,
    val impulseScore: Int,
    val activeUnlock: UnlockRequestDto? = null,
    val recentTransactions: List<TransactionDto> = emptyList(),
)

// ---------- Bank ----------

@Serializable
data class BankLinksResponse(val links: List<BankLinkDto> = emptyList())

@Serializable
data class CreateBankLinkRequest(val provider: BankProvider, val iban: String)

@Serializable
data class BankLinkResponse(val link: BankLinkDto)

@Serializable
data class OkResponse(val ok: Boolean)

@Serializable
data class ConnectResponse(val authorizeUrl: String)

@Serializable
data class SyncResponse(
    val imported: Int,
    val allocations: List<AllocationRunDto> = emptyList(),
)

// ---------- Transactions & allocations ----------

@Serializable
data class TransactionsPage(
    val items: List<TransactionDto> = emptyList(),
    val nextBefore: String? = null,
)

@Serializable
data class UpdateTransactionRequest(val category: Category)

@Serializable
data class TransactionResponse(val transaction: TransactionDto)

@Serializable
data class AllocationsResponse(val items: List<AllocationRunDto> = emptyList())

@Serializable
data class AllocationPreviewRequest(val incomeMinor: Long)

@Serializable
data class AllocationPreviewDto(
    val vaultMinor: Long,
    val investShortMinor: Long,
    val investLongMinor: Long,
    val allowanceMinor: Long,
)

// ---------- Vault ----------

@Serializable
data class NewYearWindowDto(val start: String, val end: String)

@Serializable
data class VaultRulesDto(
    val emergencyCooldownHours: Int,
    val tripNoticeDays: Int,
    val tripMaxPct: Int,
    val newYearWindow: NewYearWindowDto,
    val newYearOpenNow: Boolean,
)

@Serializable
data class VaultResponse(
    val balanceMinor: Long,
    val requests: List<UnlockRequestDto> = emptyList(),
    val rules: VaultRulesDto,
)

@Serializable
data class CreateUnlockRequest(
    val reason: UnlockReason,
    val amountMinor: Long,
    val note: String,
    val tripStartDate: String? = null,
)

@Serializable
data class UnlockRequestResponse(val request: UnlockRequestDto)

// ---------- Invest ----------

@Serializable
data class PositionDto(
    val symbol: String,
    val name: String,
    val quantity: Double,
    val priceMinor: Long,
    val valueMinor: Long,
    val costMinor: Long,
    val targetWeight: Double,
    val weight: Double,
)

@Serializable
data class SleeveDto(
    val sleeve: Sleeve,
    val cashMinor: Long,
    val valueMinor: Long,
    val costMinor: Long,
    val pnlMinor: Long,
    val pnlPct: Double,
    val positions: List<PositionDto> = emptyList(),
)

@Serializable
data class InvestResponse(
    val mode: String,
    val sleeves: List<SleeveDto> = emptyList(),
    val lastRebalanceAt: String? = null,
)

@Serializable
data class TradeDto(
    val sleeve: Sleeve,
    val symbol: String,
    val side: String, // "BUY" | "SELL"
    val quantity: Double,
    val priceMinor: Long,
    val amountMinor: Long,
)

@Serializable
data class RebalanceResponse(val trades: List<TradeDto> = emptyList())

@Serializable
data class HarvestResponse(val harvestedMinor: Long)

// ---------- Insights ----------

@Serializable
data class CategorySpendDto(
    val category: Category,
    val spentMinor: Long,
    val pct: Double,
    val count: Int,
)

@Serializable
data class ImpulseSignalDto(
    val key: String,
    val label: String,
    val detail: String,
    val weight: Double,
)

@Serializable
data class ImpulseDto(
    val score: Int,
    val signals: List<ImpulseSignalDto> = emptyList(),
)

@Serializable
data class ForecastDto(
    val projectedSpendMinor: Long,
    val allowanceBudgetMinor: Long,
    val onTrack: Boolean,
)

@Serializable
data class InsightsResponse(
    val month: String,
    val spentMinor: Long,
    val byCategory: List<CategorySpendDto> = emptyList(),
    val impulse: ImpulseDto,
    val forecast: ForecastDto,
    val recommendations: List<String> = emptyList(),
)
