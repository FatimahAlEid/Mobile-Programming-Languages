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

    val db = remember {
        try {
            FirebaseFirestore.getInstance()
        } catch (_: Exception) {
            null
        }
    }
    var providers by remember { mutableStateOf(sampleMakeupArtists) }

    LaunchedEffect(Unit) {
        if (db != null) {
            db.collection("BusinessDetails")
                .whereEqualTo("category", "Makeup Artists")
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null && !snapshot.isEmpty) {
                        val firestoreList = snapshot.documents.mapIndexed { _, doc ->
                            ServiceProviderItem(
                                id = doc.id.hashCode(),
                                name = doc.getString("businessName") ?: doc.getString("name") ?: "Provider",
                                subtitle = doc.getString("subtitle") ?: "${doc.getString("city") ?: "Eastern Province"} · Makeup",
                                rating = doc.getDouble("rating") ?: 4.9,
                                priceText = doc.getString("priceText") ?: doc.getString("startingPrice") ?: "SAR 600",
                                categoryTag = doc.getString("categoryTag") ?: "Bridal"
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
        topBarTitle = "Makeup Artists",
        searchPlaceholder = "Search makeup artists...",
        sectionTitle = "Makeup Artists",
        filterOptions = makeupFilters,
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
private fun BrowseMakeupArtistsScreenPreview() {
    BridelineTheme {
        BrowseMakeupArtistsScreen()
    }
}
