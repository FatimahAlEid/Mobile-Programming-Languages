package com.example.brideline.navigation

import android.net.Uri

sealed class BrideRoute(val route: String) {
    data object ServiceCategories : BrideRoute("service_categories")
    data object BrowseFlowerShops : BrideRoute("browse_flower_shops")
    data object BrowseMakeupArtists : BrideRoute("browse_makeup_artists")
    data object BrowseHairStylists : BrideRoute("browse_hair_stylists")
    data object BrowseVenuesDecor : BrideRoute("browse_venues_decor")
    data object BrowseDesignersBoutiques : BrideRoute("browse_designers_boutiques")
    data object BrowseDjs : BrideRoute("browse_djs")

    data object Booking : BrideRoute(
        "booking?providerName={providerName}&serviceCategory={serviceCategory}"
    ) {
        fun createRoute(
            providerName: String = "Rose Land",
            serviceCategory: String = "Florist · Eastern Province"
        ): String {
            val encodedName = Uri.encode(providerName)
            val encodedCategory = Uri.encode(serviceCategory)
            return "booking?providerName=$encodedName&serviceCategory=$encodedCategory"
        }
    }
}

object BrideRouteFunctions {
    fun serviceCategoriesRoute(): String = BrideRoute.ServiceCategories.route
    fun browseFlowerShopsRoute(): String = BrideRoute.BrowseFlowerShops.route
    fun browseMakeupArtistsRoute(): String = BrideRoute.BrowseMakeupArtists.route
    fun browseHairStylistsRoute(): String = BrideRoute.BrowseHairStylists.route
    fun browseVenuesDecorRoute(): String = BrideRoute.BrowseVenuesDecor.route
    fun browseDesignersBoutiquesRoute(): String = BrideRoute.BrowseDesignersBoutiques.route
    fun browseDjsRoute(): String = BrideRoute.BrowseDjs.route
    fun bookingRoute(
        providerName: String = "Rose Land",
        serviceCategory: String = "Florist · Eastern Province"
    ): String = BrideRoute.Booking.createRoute(
        providerName = providerName,
        serviceCategory = serviceCategory
    )
}