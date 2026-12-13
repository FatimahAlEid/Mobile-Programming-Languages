package com.example.brideline.navigation

import android.net.Uri

/** Routes of the groom screens (Aeshah Almaghrabi), written the same way as BrideRoutes.kt. */
sealed class GroomRoute(val route: String) {
    data object Home : GroomRoute("groom_home")
    data object PaymentHistory : GroomRoute("payment_history")
    data object Budget : GroomRoute("groom_budget")
    data object Profile : GroomRoute("groom_profile")

    data object Reviews : GroomRoute("provider_reviews/{businessId}") {
        fun createRoute(businessId: String): String = "provider_reviews/${Uri.encode(businessId)}"
    }
}

object GroomRouteFunctions {
    fun homeRoute(): String = GroomRoute.Home.route
    fun paymentHistoryRoute(): String = GroomRoute.PaymentHistory.route
    fun budgetRoute(): String = GroomRoute.Budget.route
    fun profileRoute(): String = GroomRoute.Profile.route
    fun reviewsRoute(businessId: String): String = GroomRoute.Reviews.createRoute(businessId)
}
