package com.example.brideline.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.brideline.ui.components.ServiceBrowseScaffold
import com.example.brideline.ui.components.ServiceProviderItem
import com.example.brideline.ui.theme.BridelineTheme

@Composable
fun BrowseMakeupArtistsScreen(
    onBackClick: () -> Unit = {},
    onViewDetailsClick: (Int) -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateServices: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val makeupFilters = listOf("All", "Bridal", "Soft Glam", "Evening")
    val sampleMakeupArtists = listOf(
        ServiceProviderItem(
            id = 211,
            name = "Noura Glam Studio",
            subtitle = "Eastern Province · Bridal Makeup",
            rating = 4.9,
            priceText = "SAR 650",
            categoryTag = "Bridal"
        ),
        ServiceProviderItem(
            id = 212,
            name = "Layan Beauty Art",
            subtitle = "Eastern Province · Soft Glam & Bridal",
            rating = 4.8,
            priceText = "SAR 550",
            categoryTag = "Soft Glam"
        ),
        ServiceProviderItem(
            id = 213,
            name = "Rana Makeup Lounge",
            subtitle = "Eastern Province · Wedding & Evening",
            rating = 4.7,
            priceText = "SAR 500",
            categoryTag = "Evening"
        ),
        ServiceProviderItem(
            id = 214,
            name = "Hala Bridal Touch",
            subtitle = "Eastern Province · Full Bridal Look",
            rating = 4.9,
            priceText = "SAR 700",
            categoryTag = "Bridal"
        )
    )

    ServiceBrowseScaffold(
        topBarTitle = "Makeup Artists",
        searchPlaceholder = "Search makeup artists...",
        sectionTitle = "Makeup Artists",
        filterOptions = makeupFilters,
        providers = sampleMakeupArtists,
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
private fun BrowseMakeupArtistsScreenPreview() {
    BridelineTheme {
        BrowseMakeupArtistsScreen()
    }
}