package com.example.brideline.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.brideline.ui.components.ServiceBrowseScaffold
import com.example.brideline.ui.components.ServiceProviderItem
import com.example.brideline.ui.theme.BridelineTheme

@Composable
fun BrowseHairStylistsScreen(
    onBackClick: () -> Unit = {},
    onViewDetailsClick: (Int) -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateServices: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hairFilters = listOf("All", "Bridal Updo", "Waves", "Extensions")
    val sampleHairStylists = listOf(
        ServiceProviderItem(
            id = 221,
            name = "Sara Hair Atelier",
            subtitle = "Eastern Province · Bridal Updo & Waves",
            rating = 4.9,
            priceText = "SAR 450",
            categoryTag = "Bridal Updo"
        ),
        ServiceProviderItem(
            id = 222,
            name = "Dana Coiffure",
            subtitle = "Eastern Province · Soft Waves & Styling",
            rating = 4.8,
            priceText = "SAR 380",
            categoryTag = "Waves"
        ),
        ServiceProviderItem(
            id = 223,
            name = "Maha Bridal Hair",
            subtitle = "Eastern Province · Extensions & Volume",
            rating = 4.7,
            priceText = "SAR 420",
            categoryTag = "Extensions"
        ),
        ServiceProviderItem(
            id = 224,
            name = "Joud Hair Studio",
            subtitle = "Eastern Province · Classic & Modern Hair",
            rating = 4.8,
            priceText = "SAR 400",
            categoryTag = "Bridal Updo"
        )
    )

    ServiceBrowseScaffold(
        topBarTitle = "Hair Stylists",
        searchPlaceholder = "Search hair stylists...",
        sectionTitle = "Hair Stylists",
        filterOptions = hairFilters,
        providers = sampleHairStylists,
        onBackClick = onBackClick,
        onViewDetailsClick = onViewDetailsClick,
        onNavigateHome = onNavigateHome,
        onNavigateServices = onNavigateServices,
        onNavigateProfile = onNavigateProfile,
        modifier = modifier
    )
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun BrowseHairStylistsScreenPreview() {
    BridelineTheme {
        BrowseHairStylistsScreen()
    }
}