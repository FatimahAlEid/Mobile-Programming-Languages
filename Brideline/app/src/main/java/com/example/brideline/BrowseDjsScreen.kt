package com.example.brideline.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.brideline.ui.components.ServiceBrowseScaffold
import com.example.brideline.ui.components.ServiceProviderItem
import com.example.brideline.ui.theme.BridelineTheme

@Composable
fun BrowseDjsScreen(
    onBackClick: () -> Unit = {},
    onViewDetailsClick: (Int) -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateServices: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val djFilters = listOf("All", "Wedding DJ", "Zaffa", "Sound & Lighting")
    val sampleDjs = listOf(
        ServiceProviderItem(
            id = 251,
            name = "DJ Layla Beats",
            subtitle = "Eastern Province · Bridal & Wedding DJ",
            rating = 4.9,
            priceText = "SAR 2,200",
            categoryTag = "Wedding DJ"
        ),
        ServiceProviderItem(
            id = 252,
            name = "Zaffa & Rhythm Studio",
            subtitle = "Eastern Province · Entrance Zaffa & DJ",
            rating = 4.8,
            priceText = "SAR 2,800",
            categoryTag = "Zaffa"
        ),
        ServiceProviderItem(
            id = 253,
            name = "Pulse Sound & DJ",
            subtitle = "Eastern Province · DJ & Audio Setup",
            rating = 4.7,
            priceText = "SAR 1,900",
            categoryTag = "Sound & Lighting"
        ),
        ServiceProviderItem(
            id = 254,
            name = "Nadia Wedding DJ",
            subtitle = "Eastern Province · Arabic & Modern Mix",
            rating = 4.8,
            priceText = "SAR 2,400",
            categoryTag = "Wedding DJ"
        )
    )

    ServiceBrowseScaffold(
        topBarTitle = "Wedding DJs",
        searchPlaceholder = "Search DJs...",
        sectionTitle = "DJs & Entertainment",
        filterOptions = djFilters,
        providers = sampleDjs,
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
private fun BrowseDjsScreenPreview() {
    BridelineTheme {
        BrowseDjsScreen()
    }
}