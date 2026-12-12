package com.example.brideline.navigation

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.brideline.BridelineTab
import com.example.brideline.GroomHomeRoute
import com.example.brideline.PaymentHistoryRoute
import com.example.brideline.R
import com.example.brideline.ReviewsRoute
import com.example.brideline.ui.ServicesNavTab

/**
 * Groom Home -> Payment History -> Reviews.
 * The Budget tab opens the budget pages (Fatimah Albannai). There is no groom Profile screen
 * on main yet, so until MainActivity passes one in, the Profile tab shows a short message.
 */
@Composable
fun GroomNavGraph(
    onNavigateBudget: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: String = GroomRouteFunctions.homeRoute(),
    onNavigateProfile: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val openProfile: () -> Unit = onNavigateProfile ?: {
        Toast.makeText(context, context.getString(R.string.groom_profile_coming_soon), Toast.LENGTH_SHORT).show()
    }
    val navigateToHomeRoot: () -> Unit = {
        navController.navigate(GroomRouteFunctions.homeRoute()) {
            popUpTo(GroomRouteFunctions.homeRoute()) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }
    val onTabSelected: (BridelineTab) -> Unit = { tab ->
        when (tab) {
            BridelineTab.Home -> navigateToHomeRoot()
            BridelineTab.Budget -> onNavigateBudget()
            BridelineTab.Profile -> openProfile()
        }
    }
    val openPaymentHistory: () -> Unit = {
        navController.navigate(GroomRouteFunctions.paymentHistoryRoute()) {
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable(route = GroomRoute.Home.route) {
            GroomHomeRoute(
                onPaymentHistoryClick = openPaymentHistory,
                // Due dates and invoices are part of the budget pages for now.
                onDueDatesClick = onNavigateBudget,
                onInvoicesClick = onNavigateBudget,
                onTabSelected = onTabSelected,
                onBudgetClick = onNavigateBudget,
            )
        }

        composable(route = GroomRoute.PaymentHistory.route) {
            PaymentHistoryRoute(
                onBackClick = { navController.popBackStack() },
                onPaymentClick = { businessId ->
                    navController.navigate(GroomRouteFunctions.reviewsRoute(businessId)) {
                        launchSingleTop = true
                    }
                },
                onTabSelected = onTabSelected,
            )
        }

        composable(
            route = GroomRoute.Reviews.route,
            arguments = listOf(
                navArgument("businessId") {
                    type = NavType.StringType
                }
            ),
        ) { backStackEntry ->
            ReviewsRoute(
                businessId = backStackEntry.arguments?.getString("businessId").orEmpty(),
                onBackClick = { navController.popBackStack() },
                onTabSelected = { tab ->
                    when (tab) {
                        ServicesNavTab.Home -> navigateToHomeRoot()
                        ServicesNavTab.Services -> navController.popBackStack()
                        ServicesNavTab.Profile -> openProfile()
                    }
                },
            )
        }
    }
}
