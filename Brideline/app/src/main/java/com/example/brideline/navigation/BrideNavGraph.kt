package com.example.brideline.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.brideline.ui.screens.BookingScreen
import com.example.brideline.ui.screens.BrowseDesignersBoutiquesScreen
import com.example.brideline.ui.screens.BrowseDjsScreen
import com.example.brideline.ui.screens.BrowseFlowerShopsScreen
import com.example.brideline.ui.screens.BrowseHairStylistsScreen
import com.example.brideline.ui.screens.BrowseMakeupArtistsScreen
import com.example.brideline.ui.screens.BrowseVenuesDecorScreen
import com.example.brideline.ui.screens.ServiceCategoriesScreen

@Composable
fun BrideNavGraph(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    startDestination: String = BrideRouteFunctions.serviceCategoriesRoute(),
    onNavigateHome: () -> Unit = {},
    onNavigateProfile: () -> Unit = {}
) {
    val navigateToServicesRoot: () -> Unit = {
        navController.navigate(BrideRouteFunctions.serviceCategoriesRoute()) {
            popUpTo(BrideRouteFunctions.serviceCategoriesRoute()) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(route = BrideRoute.ServiceCategories.route) {
            ServiceCategoriesScreen(
                onBackClick = { navController.popBackStack() },
                onCategoryClick = { routeKey ->
                    val targetRoute = when (routeKey) {
                        "browse_flowers" -> BrideRouteFunctions.browseFlowerShopsRoute()
                        "browse_makeup" -> BrideRouteFunctions.browseMakeupArtistsRoute()
                        "browse_hair" -> BrideRouteFunctions.browseHairStylistsRoute()
                        "browse_venues" -> BrideRouteFunctions.browseVenuesDecorRoute()
                        "browse_designers" -> BrideRouteFunctions.browseDesignersBoutiquesRoute()
                        "browse_djs" -> BrideRouteFunctions.browseDjsRoute()
                        else -> BrideRouteFunctions.serviceCategoriesRoute()
                    }
                    navController.navigate(targetRoute) {
                        launchSingleTop = true
                    }
                },
                onSeeAllClick = {
                    navController.navigate(BrideRouteFunctions.browseFlowerShopsRoute()) {
                        launchSingleTop = true
                    }
                },
                onNavigateHome = onNavigateHome,
                onNavigateServices = navigateToServicesRoot,
                onNavigateProfile = onNavigateProfile
            )
        }

        composable(route = BrideRoute.BrowseFlowerShops.route) {
            BrowseFlowerShopsScreen(
                onBackClick = { navController.popBackStack() },
                onViewDetailsClick = {
                    navController.navigate(
                        BrideRouteFunctions.bookingRoute(
                            providerName = "Rose Land",
                            serviceCategory = "Florist · Eastern Province"
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onNavigateHome = onNavigateHome,
                onNavigateServices = navigateToServicesRoot,
                onNavigateProfile = onNavigateProfile
            )
        }

        composable(route = BrideRoute.BrowseMakeupArtists.route) {
            BrowseMakeupArtistsScreen(
                onBackClick = { navController.popBackStack() },
                onViewDetailsClick = {
                    navController.navigate(
                        BrideRouteFunctions.bookingRoute(
                            providerName = "Noura Glam Studio",
                            serviceCategory = "Makeup Artist · Eastern Province"
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onNavigateHome = onNavigateHome,
                onNavigateServices = navigateToServicesRoot,
                onNavigateProfile = onNavigateProfile
            )
        }

        composable(route = BrideRoute.BrowseHairStylists.route) {
            BrowseHairStylistsScreen(
                onBackClick = { navController.popBackStack() },
                onViewDetailsClick = {
                    navController.navigate(
                        BrideRouteFunctions.bookingRoute(
                            providerName = "Sara Hair Atelier",
                            serviceCategory = "Hair Stylist · Eastern Province"
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onNavigateHome = onNavigateHome,
                onNavigateServices = navigateToServicesRoot,
                onNavigateProfile = onNavigateProfile
            )
        }

        composable(route = BrideRoute.BrowseVenuesDecor.route) {
            BrowseVenuesDecorScreen(
                onBackClick = { navController.popBackStack() },
                onViewDetailsClick = {
                    navController.navigate(
                        BrideRouteFunctions.bookingRoute(
                            providerName = "Al-Noor Grand Hall",
                            serviceCategory = "Venue & Decor · Eastern Province"
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onNavigateHome = onNavigateHome,
                onNavigateServices = navigateToServicesRoot,
                onNavigateProfile = onNavigateProfile
            )
        }

        composable(route = BrideRoute.BrowseDesignersBoutiques.route) {
            BrowseDesignersBoutiquesScreen(
                onBackClick = { navController.popBackStack() },
                onViewDetailsClick = {
                    navController.navigate(
                        BrideRouteFunctions.bookingRoute(
                            providerName = "Maison Lulua Couture",
                            serviceCategory = "Designer & Boutique · Eastern Province"
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onNavigateHome = onNavigateHome,
                onNavigateServices = navigateToServicesRoot,
                onNavigateProfile = onNavigateProfile
            )
        }

        composable(route = BrideRoute.BrowseDjs.route) {
            BrowseDjsScreen(
                onBackClick = { navController.popBackStack() },
                onViewDetailsClick = {
                    navController.navigate(
                        BrideRouteFunctions.bookingRoute(
                            providerName = "DJ Layla Beats",
                            serviceCategory = "Wedding DJ · Eastern Province"
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onNavigateHome = onNavigateHome,
                onNavigateServices = navigateToServicesRoot,
                onNavigateProfile = onNavigateProfile
            )
        }

        composable(
            route = BrideRoute.Booking.route,
            arguments = listOf(
                navArgument("providerName") {
                    type = NavType.StringType
                    defaultValue = "Rose Land"
                },
                navArgument("serviceCategory") {
                    type = NavType.StringType
                    defaultValue = "Florist · Eastern Province"
                }
            )
        ) { backStackEntry ->
            val providerName = backStackEntry.arguments?.getString("providerName") ?: "Rose Land"
            val serviceCategory =
                backStackEntry.arguments?.getString("serviceCategory") ?: "Florist · Eastern Province"

            BookingScreen(
                providerName = providerName,
                serviceCategory = serviceCategory,
                onBackClick = { navController.popBackStack() },
                onNavigateHome = onNavigateHome,
                onNavigateServices = navigateToServicesRoot,
                onNavigateProfile = onNavigateProfile
            )
        }
    }
}