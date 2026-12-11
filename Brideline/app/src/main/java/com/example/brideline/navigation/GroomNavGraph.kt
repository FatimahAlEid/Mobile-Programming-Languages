package com.example.brideline.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.brideline.BridelineTab
import com.example.brideline.GroomHomeRoute
import com.example.brideline.PaymentHistoryRoute
import com.example.brideline.ReviewsRoute
import com.example.brideline.ui.ServicesNavTab

/** Routes of Aeshah's groom screens. */
object GroomRoutes {
    const val HOME = "groom_home"
    const val PAYMENT_HISTORY = "payment_history"
    const val REVIEWS = "provider_reviews/{businessId}"

    fun reviews(businessId: String): String = "provider_reviews/${Uri.encode(businessId)}"
}

/**
 * Groom Home -> Payment History -> Reviews.
 * The Budget tab opens the budget pages (Fatimah Albannai), and Profile belongs to another
 * member, so MainActivity passes both in.
 */
@Composable
fun GroomNavGraph(
    onOpenBudget: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    onOpenProfile: () -> Unit = {},
) {
    val goHome: () -> Unit = {
        navController.navigate(GroomRoutes.HOME) {
            popUpTo(GroomRoutes.HOME) { inclusive = false }
            launchSingleTop = true
        }
    }
    val onTabSelected: (BridelineTab) -> Unit = { tab ->
        when (tab) {
            BridelineTab.Home -> goHome()
            BridelineTab.Budget -> onOpenBudget()
            BridelineTab.Profile -> onOpenProfile()
        }
    }
    val openPaymentHistory: () -> Unit = {
        navController.navigate(GroomRoutes.PAYMENT_HISTORY) { launchSingleTop = true }
    }

    NavHost(navController = navController, startDestination = GroomRoutes.HOME, modifier = modifier) {
        composable(GroomRoutes.HOME) {
            GroomHomeRoute(
                onPaymentHistory = openPaymentHistory,
                // Due dates and invoices are part of the budget pages for now.
                onDueDates = onOpenBudget,
                onInvoices = onOpenBudget,
                onTabSelected = onTabSelected,
            )
        }

        composable(GroomRoutes.PAYMENT_HISTORY) {
            PaymentHistoryRoute(
                onBack = { navController.popBackStack() },
                onOpenReviews = { businessId -> navController.navigate(GroomRoutes.reviews(businessId)) },
                onTabSelected = onTabSelected,
            )
        }

        composable(
            route = GroomRoutes.REVIEWS,
            arguments = listOf(navArgument("businessId") { type = NavType.StringType }),
        ) { entry ->
            ReviewsRoute(
                businessId = entry.arguments?.getString("businessId").orEmpty(),
                onBack = { navController.popBackStack() },
                onTabSelected = { tab ->
                    when (tab) {
                        ServicesNavTab.Home -> goHome()
                        ServicesNavTab.Services -> navController.popBackStack()
                        ServicesNavTab.Profile -> onOpenProfile()
                    }
                },
            )
        }
    }
}
