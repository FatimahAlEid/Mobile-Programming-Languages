package com.example.brideline.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.brideline.ui.components.ServiceBrowseScaffold
import com.example.brideline.ui.components.ServiceProviderItem
import com.example.brideline.ui.theme.BridelineTheme

@Composable
fun BrowseDesignersBoutiquesScreen(
    onBackClick: () -> Unit = {},
    onViewDetailsClick: (Int) -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateServices: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val designerFilters = listOf("All", "Wedding Gowns", "Couture", "Evening Wear")
    val sampleDesigners = listOf(
        ServiceProviderItem(
            id = 241,
            name = "Maison Lulua Couture",
            subtitle = "Eastern Province · Bridal Gowns & Tailoring",
            rating = 4.9,
            priceText = "SAR 4,200",
            categoryTag = "Wedding Gowns"
        ),
        ServiceProviderItem(
            id = 242,
            name = "Atelier Samar",
            subtitle = "Eastern Province · Custom Bridal Couture",
            rating = 4.8,
            priceText = "SAR 3,800",
            categoryTag = "Couture"
        ),
        ServiceProviderItem(
            id = 243,
            name = "Silk & Lace Boutique",
            subtitle = "Eastern Province · Bridal & Evening Dresses",
            rating = 4.7,
            priceText = "SAR 2,600",
            categoryTag = "Evening Wear"
        ),
        ServiceProviderItem(
            id = 244,
            name = "Dalia Bridal Atelier",
            subtitle = "Eastern Province · Modern Wedding Gowns",
            rating = 4.8,
            priceText = "SAR 4,500",
            categoryTag = "Wedding Gowns"
        )
    )

    ServiceBrowseScaffold(
        topBarTitle = "Designers & Boutiques",
        searchPlaceholder = "Search designers & boutiques...",
        sectionTitle = "Designers & Boutiques",
        filterOptions = designerFilters,
        providers = sampleDesigners,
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
private fun BrowseDesignersBoutiquesScreenPreview() {
    BridelineTheme {
        BrowseDesignersBoutiquesScreen()
    }
}