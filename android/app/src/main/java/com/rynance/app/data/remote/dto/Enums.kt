package com.rynance.app.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Enums exactly as defined in docs/API.md. */

@Serializable
enum class Bucket { VAULT, INVEST_SHORT, INVEST_LONG, ALLOWANCE }

@Serializable
enum class UnlockReason { EMERGENCY, NEW_YEAR, TRIP }

@Serializable
enum class UnlockStatus { PENDING, RELEASED, CANCELLED }

@Serializable
enum class Sleeve { SHORT, LONG }

@Serializable
enum class BankProvider(val wireName: String) {
    @SerialName("mock")
    MOCK("mock"),

    @SerialName("kuveytturk")
    KUVEYTTURK("kuveytturk"),
}

@Serializable
enum class Category {
    INCOME,
    GROCERIES,
    FOOD_DELIVERY,
    DINING,
    SHOPPING,
    TRANSPORT,
    BILLS,
    RENT,
    HEALTH,
    ENTERTAINMENT,
    GAMING,
    SUBSCRIPTIONS,
    TRAVEL,
    TRANSFER,
    EDUCATION,
    OTHER,
}
