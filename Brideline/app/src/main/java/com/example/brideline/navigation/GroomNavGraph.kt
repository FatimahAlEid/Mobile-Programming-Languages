package com.example.brideline.navigation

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
import com.example.brideline.GroomProfileRoute
import com.example.brideline.PaymentHistoryRoute
import com.example.brideline.ReviewsRoute

/**
 * Groom flow: Home -> Payment History -> Reviews, plus the three bottom tabs
 * (Home, Budget, Profile). Every tab goes through this one NavHost, so the
 * system back button always returns to Groom Home before leaving the app.
 *
 * The Budget tab shows the budget pages (Fatimah Albannai). MainActivity passes them in
 * through [budgetContent], so this file doesn't need to know how the wedding is loaded.
 */
@Composable
fun GroomNavGraph(
    onLogout: () -> Unit,
    budgetContent: @Composable (onHome: () -> Unit, onProfile: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: String = GroomRouteFunctions.homeRoute(),
) {
    val navigateToHomeRoot: () -> Unit = {
        navController.navigate(GroomRouteFunctions.homeRoute()) {
            popUpTo(GroomRouteFunctions.homeRoute()) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }
    // Budget and Profile sit right above Home, so switching tabs never piles up screens.
    val openTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(GroomRouteFunctions.homeRoute()) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }
    val openBudget: () -> Unit = { openTab(GroomRouteFunctions.budgetRoute()) }
    val openProfile: () -> Unit = { openTab(GroomRouteFunctions.profileRoute()) }
    val onTabSelected: (BridelineTab) -> Unit = { tab ->
        when (tab) {
            BridelineTab.Home -> navigateToHomeRoot()
            BridelineTab.Budget -> openBudget()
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
                // Due dates and invoices are part of the budget pages.
                onDueDatesClick = openBudget,
                onInvoicesClick = openBudget,
                onTabSelected = onTabSelected,
                onBudgetClick = openBudget,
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
                onTabSelected = onTabSelected,
            )
        }

        composable(route = GroomRoute.Budget.route) {
            budgetContent(navigateToHomeRoot, openProfile)
        }

        composable(route = GroomRoute.Profile.route) {
            GroomProfileRoute(
                onBackClick = navigateToHomeRoot,
                onLogout = onLogout,
                onTabSelected = onTabSelected,
            )
        }
    }
}
