package com.example.brideline.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.brideline.ui.components.ServiceBrowseScaffold
import com.example.brideline.ui.components.ServiceProviderItem
import com.example.brideline.ui.theme.BridelineTheme
import com.google.firebase.firestore.FirebaseFirestore

@Composable
fun BrowseVenuesDecorScreen(
    onBackClick: () -> Unit = {},
    onViewDetailsClick: (Int) -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateServices: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val venueFilters = listOf("All", "Halls", "Outdoor", "Stage Decor")
    val sampleVenues = listOf(
        ServiceProviderItem(
            id = 231,
            name = "Al-Noor Grand Hall",
            subtitle = "Eastern Province · Wedding Hall & Decor",
            rating = 4.9,
            priceText = "SAR 12,000",
            categoryTag = "Halls"
        ),
        ServiceProviderItem(
            id = 232,
            name = "Velvet Stage & Styling",
            subtitle = "Eastern Province · Kusha & Stage Decor",
            rating = 4.8,
            priceText = "SAR 4,500",
            categoryTag = "Stage Decor"
        ),
        ServiceProviderItem(
            id = 233,
            name = "Gardenia Outdoor Venue",
            subtitle = "Eastern Province · Garden & Reception",
            rating = 4.7,
            priceText = "SAR 8,500",
            categoryTag = "Outdoor"
        ),
        ServiceProviderItem(
            id = 234,
            name = " Pearl Ballroom & Decor",
            subtitle = "Eastern Province · Banquet & Lighting",
            rating = 4.8,
            priceText = "SAR 10,500",
            categoryTag = "Halls"
        )
    )

    val db = remember {
        try {
            FirebaseFirestore.getInstance()
        } catch (_: Exception) {
            null
        }
    }
    var providers by remember { mutableStateOf(sampleVenues) }

    LaunchedEffect(Unit) {
        if (db != null) {
            db.collection("BusinessDetails")
                .whereEqualTo("category", "Venues & Decor")
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null && !snapshot.isEmpty) {
                        val firestoreList = snapshot.documents.mapIndexed { _, doc ->
                            ServiceProviderItem(
                                id = doc.id.hashCode(),
                                name = doc.getString("businessName") ?: doc.getString("name") ?: "Provider",
                                subtitle = doc.getString("subtitle") ?: "${doc.getString("city") ?: "Eastern Province"} · Venue",
                                rating = doc.getDouble("rating") ?: 4.9,
                                priceText = doc.getString("priceText") ?: doc.getString("startingPrice") ?: "SAR 10,000",
                                categoryTag = doc.getString("categoryTag") ?: "Halls"
                            )
                        }
                        if (firestoreList.isNotEmpty()) {
                            providers = firestoreList
                        }
                    }
                }
        }
    }

    ServiceBrowseScaffold(
        topBarTitle = "Venues & Decor",
        searchPlaceholder = "Search venues & decor...",
        sectionTitle = "Venues & Decor",
        filterOptions = venueFilters,
        providers = providers,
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
private fun BrowseVenuesDecorScreenPreview() {
    BridelineTheme {
        BrowseVenuesDecorScreen()
    }
}
