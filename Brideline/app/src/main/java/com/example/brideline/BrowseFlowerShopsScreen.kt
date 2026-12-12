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
fun BrowseFlowerShopsScreen(
    onBackClick: () -> Unit = {},
    onViewDetailsClick: (Int) -> Unit = {},
    onNavigateHome: () -> Unit = {},
    onNavigateServices: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val flowerFilters = listOf("All", "Bouquets", "Decor", "Centerpieces")
    val sampleFlowerShops = listOf(
        ServiceProviderItem(
            id = 201,
            name = "Rose Land",
            subtitle = "Eastern Province · Bouquets & Decor",
            rating = 4.9,
            priceText = "SAR 200",
            categoryTag = "Bouquets"
        ),
        ServiceProviderItem(
            id = 202,
            name = "Floret Boutique",
            subtitle = "Eastern Province · Wedding Flowers",
            rating = 4.8,
            priceText = "SAR 280",
            categoryTag = "Decor"
        ),
        ServiceProviderItem(
            id = 203,
            name = "The Floral Studio",
            subtitle = "Eastern Province · Floral Arrangements",
            rating = 4.7,
            priceText = "SAR 220",
            categoryTag = "Centerpieces"
        ),
        ServiceProviderItem(
            id = 204,
            name = "Petals & Leaves",
            subtitle = "Eastern Province · Bridal Florals",
            rating = 4.6,
            priceText = "SAR 240",
            categoryTag = "Bouquets"
        )
    )

    val db = remember {
        try {
            FirebaseFirestore.getInstance()
        } catch (_: Exception) {
            null
        }
    }
    var providers by remember { mutableStateOf(sampleFlowerShops) }

    LaunchedEffect(Unit) {
        if (db != null) {
            db.collection("BusinessDetails")
                .whereEqualTo("category", "Flower Shops")
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null && !snapshot.isEmpty) {
                        val firestoreList = snapshot.documents.mapIndexed { _, doc ->
                            ServiceProviderItem(
                                id = doc.id.hashCode(),
                                name = doc.getString("businessName") ?: doc.getString("name") ?: "Provider",
                                subtitle = doc.getString("subtitle") ?: "${doc.getString("city") ?: "Eastern Province"} · Flowers",
                                rating = doc.getDouble("rating") ?: 4.8,
                                priceText = doc.getString("priceText") ?: doc.getString("startingPrice") ?: "SAR 200",
                                categoryTag = doc.getString("categoryTag") ?: "Bouquets"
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
        topBarTitle = "Wedding Flowers",
        searchPlaceholder = "Search flower shops...",
        sectionTitle = "Flower Shops",
        filterOptions = flowerFilters,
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
private fun BrowseFlowerShopsScreenPreview() {
    BridelineTheme {
        BrowseFlowerShopsScreen()
    }
}
