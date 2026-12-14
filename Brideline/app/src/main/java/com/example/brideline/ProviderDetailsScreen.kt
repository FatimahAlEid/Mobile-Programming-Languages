package com.example.brideline

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.brideline.ui.BridelineBottomBar
import com.example.brideline.ui.BridelineNavTab
import com.example.brideline.ui.theme.BridelineTheme
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.math.BigDecimal
import java.util.Locale

private val PaleLavenderBg = Color(0xFFF3EFF4)
private val DustyRosePrimary = Color(0xFFD2647D)
private val SoftBlushTagBg = Color(0xFFFCEBF0)
private val TextDark = Color(0xFF332227)
private val TextGray = Color(0xFF756F7A)
private val StarGold = Color(0xFFFFC107)

private const val FIRESTORE_PROVIDER_BUSINESS_DOCUMENT_ID =
    "WqnmJIj0o9T63H1FA9O7QPJksC23"

private const val CLOUDINARY_PROFILE_IMAGE_URL =
    "https://res.cloudinary.com/shrbg5s6/image/upload/v1797082895/5830314986910191497.jpg"

private data class ProviderServiceOption(
    val id: String,
    val serviceName: String,
    val price: Double?
)

private data class ProviderDetailsData(
    val providerName: String,
    val location: String,
    val businessStartingPrice: String,
    val rating: Double?,
    val aboutText: String,
    val services: List<ProviderServiceOption>,
    val imageUrl: String
)

private data class ProviderDetailsLoadState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val data: ProviderDetailsData? = null
)

/**
 * Customer-facing provider details. The provider's services and their prices
 * are read from Service documents whose businessId matches the BusinessDetails
 * document ID. Selecting a service updates the displayed starting price.
 */
@Composable
fun ProviderDetailsScreen(
    providerName: String = "",
    businessDocumentId: String? = FIRESTORE_PROVIDER_BUSINESS_DOCUMENT_ID,
    onBackClick: () -> Unit = {},
    onBookNowClick: (
        serviceId: String?,
        serviceName: String?,
        startingPrice: Double?
    ) -> Unit = { _, _, _ -> },
    onMessageClick: () -> Unit = {},
    selectedBottomTab: BridelineNavTab = BridelineNavTab.Home,
    onBottomNavClick: (BridelineNavTab) -> Unit = {}
) {
    var loadState by remember(providerName, businessDocumentId) {
        mutableStateOf(ProviderDetailsLoadState())
    }
    var retry by remember(providerName, businessDocumentId) {
        mutableIntStateOf(0)
    }

    LaunchedEffect(providerName, businessDocumentId, retry) {
        loadState = ProviderDetailsLoadState(isLoading = true)

        if (businessDocumentId.isNullOrBlank() && providerName.isBlank()) {
            loadState = ProviderDetailsLoadState(
                isLoading = false,
                errorMessage = "The provider name and Firestore document ID are missing."
            )
            return@LaunchedEffect
        }

        try {
            val db = FirebaseFirestore.getInstance()

            val businessSnapshot = if (!businessDocumentId.isNullOrBlank()) {
                db.collection("BusinessDetails")
                    .document(businessDocumentId)
                    .get(Source.SERVER)
                    .await()
                    .takeIf { it.exists() }
            } else {
                db.collection("BusinessDetails")
                    .whereEqualTo("businessName", providerName.trim())
                    .limit(1)
                    .get(Source.SERVER)
                    .await()
                    .documents
                    .firstOrNull()
            }

            if (businessSnapshot == null) {
                val errorMessage = if (!businessDocumentId.isNullOrBlank()) {
                    "No BusinessDetails document exists with ID \"$businessDocumentId\"."
                } else {
                    "No BusinessDetails record matches \"$providerName\"."
                }

                loadState = ProviderDetailsLoadState(
                    isLoading = false,
                    errorMessage = errorMessage
                )
                return@LaunchedEffect
            }

            val businessId = businessSnapshot.id
            val providerId = businessSnapshot.getString("providerId")
                ?.takeIf(String::isNotBlank)
                ?: businessSnapshot.getString("ownerId")
                    ?.takeIf(String::isNotBlank)
                ?: businessId

            val userSnapshot = runCatching {
                db.collection("User")
                    .document(providerId)
                    .get(Source.SERVER)
                    .await()
                    .takeIf { it.exists() }
            }.getOrNull()

            val serviceOptions = db.collection("Service")
                .whereEqualTo("businessId", businessId)
                .get(Source.SERVER)
                .await()
                .documents
                .mapNotNull(::providerServiceFromDocument)
                .sortedBy { it.serviceName.lowercase() }
            val ratingDocuments = runCatching {
                db.collection("Rating")
                    .whereEqualTo("businessId", businessId)
                    .get(Source.SERVER)
                    .await()
                    .documents
            }.getOrDefault(emptyList())

            val stars = ratingDocuments
                .mapNotNull { (it.get("stars") as? Number)?.toDouble() }
                .filter { it in 1.0..5.0 }

            val cityOrLocation = businessSnapshot.getString("businessLocation")
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?: businessSnapshot.getString("location")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                ?: businessSnapshot.getString("city")?.trim().orEmpty()

            val region = businessSnapshot.getString("region")
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?: businessSnapshot.getString("category")?.trim().orEmpty()

            val location = listOf(cityOrLocation, region)
                .filter(String::isNotBlank)
                .distinct()
                .joinToString(" · ")
                .ifBlank { "Location not provided" }

            val averageRating = (businessSnapshot.get("averageRating") as? Number)
                ?.toDouble()
                ?.takeIf { it in 1.0..5.0 }

            val description = businessSnapshot.getString("aboutText")
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?: businessSnapshot.getString("about")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                ?: businessSnapshot.getString("description")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                ?: "No description provided."

            val imageUrl = businessSnapshot.getString("imageUrl")
                ?.trim()
                ?.takeIf(String::isNotBlank)
                ?: businessSnapshot.getString("profileImage")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                ?: userSnapshot?.getString("profileImage")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                ?: CLOUDINARY_PROFILE_IMAGE_URL

            loadState = ProviderDetailsLoadState(
                isLoading = false,
                data = ProviderDetailsData(
                    providerName = businessSnapshot.getString("businessName")
                        ?.trim()
                        ?.takeIf(String::isNotBlank)
                        ?: providerName,
                    location = location,
                    businessStartingPrice = formatBusinessStartingPrice(
                        businessSnapshot.get("startingPrice")
                    ),
                    rating = stars.takeIf { it.isNotEmpty() }?.average()
                        ?: averageRating,
                    aboutText = description,
                    services = serviceOptions,
                    imageUrl = imageUrl
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            loadState = ProviderDetailsLoadState(
                isLoading = false,
                errorMessage = exception.localizedMessage
                    ?.takeIf(String::isNotBlank)
                    ?: "Could not load this provider from Firestore."
            )
        }
    }

    val currentState = loadState
    val currentErrorMessage = currentState.errorMessage
    val currentData = currentState.data

    when {
        currentState.isLoading -> ProviderDetailsLoading(onBackClick)

        currentErrorMessage != null -> ProviderDetailsError(
            message = currentErrorMessage,
            onBackClick = onBackClick,
            onRetryClick = { retry++ }
        )

        currentData != null -> {
            ProviderDetailsContent(
                providerName = currentData.providerName,
                location = currentData.location,
                businessStartingPrice = currentData.businessStartingPrice,
                rating = currentData.rating,
                aboutText = currentData.aboutText,
                services = currentData.services,
                imageUrl = currentData.imageUrl,
                onBookNowClick = onBookNowClick,
                onMessageClick = onMessageClick,
                selectedBottomTab = selectedBottomTab,
                onBottomNavClick = onBottomNavClick
            )
        }
    }
}

@Composable
private fun ProviderDetailsLoading(onBackClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PaleLavenderBg),
        contentAlignment = Alignment.Center
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = TextDark
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = DustyRosePrimary)
            Text(
                text = "Loading provider details…",
                color = TextGray,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun ProviderDetailsError(
    message: String,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PaleLavenderBg)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        IconButton(
            onClick = onBackClick,
            modifier = Modifier.align(Alignment.TopStart)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = TextDark
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Could not load provider details",
                color = TextDark,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = message,
                color = TextGray,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
            TextButton(onClick = onRetryClick) {
                Text("Try again", color = DustyRosePrimary)
            }
        }
    }
}

@Composable
private fun ProviderDetailsContent(
    providerName: String,
    location: String,
    businessStartingPrice: String,
    rating: Double?,
    aboutText: String,
    services: List<ProviderServiceOption>,
    imageUrl: String,
    onBookNowClick: (String?, String?, Double?) -> Unit,
    onMessageClick: () -> Unit,
    selectedBottomTab: BridelineNavTab,
    onBottomNavClick: (BridelineNavTab) -> Unit
) {
    var selectedServiceId by rememberSaveable(services) {
        mutableStateOf(services.firstOrNull()?.id)
    }
    val selectedService = services.firstOrNull { it.id == selectedServiceId }

    val displayedStartingPrice = when {
        selectedService != null -> selectedService.price?.let {
            "Starting from SAR ${formatServicePrice(it)}"
        } ?: "Starting price not provided"

        services.isNotEmpty() -> "Select a service to see its starting price"
        businessStartingPrice.isNotBlank() -> businessStartingPrice
        else -> "Starting price not provided"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PaleLavenderBg)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PaleLavenderBg)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onBookNowClick(
                                    selectedService?.id,
                                    selectedService?.serviceName,
                                    selectedService?.price
                                )
                            },
                            enabled = selectedService != null,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DustyRosePrimary,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(
                                horizontal = 8.dp,
                                vertical = 0.dp
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        ) {
                            Text(
                                text = "Book Now",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = onMessageClick,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.5.dp, DustyRosePrimary),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = DustyRosePrimary
                            ),
                            contentPadding = PaddingValues(
                                horizontal = 8.dp,
                                vertical = 0.dp
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                        ) {
                            Text(
                                text = "Message",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    BridelineBottomBar(
                        selectedTab = selectedBottomTab,
                        onTabSelected = onBottomNavClick
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, DustyRosePrimary.copy(alpha = 0.22f)),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .background(SoftBlushTagBg),
                        contentAlignment = Alignment.Center
                    ) {
                        if (imageUrl.isBlank()) {
                            ProviderImagePlaceholder()
                        } else {
                            AsyncImage(
                                model = imageUrl,
                                contentDescription = "$providerName image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = DustyRosePrimary
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = providerName,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Rating",
                                    tint = StarGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = rating?.let {
                                        String.format(Locale.US, "%.1f", it)
                                    } ?: "—",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = "Location",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = location,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }

                        Text(
                            text = displayedStartingPrice,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "About",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Text(
                            text = aboutText,
                            fontSize = 12.sp,
                            color = TextGray,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "Services",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )

                    if (services.isEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.White
                            )
                        ) {
                            Text(
                                text = "No services listed for this provider.",
                                color = TextGray,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Select a service to see its starting price.",
                            color = TextGray,
                            fontSize = 12.sp
                        )

                        services.forEach { service ->
                            ProviderServiceChoiceCard(
                                service = service,
                                isSelected = service.id == selectedService?.id,
                                onClick = { selectedServiceId = service.id }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderServiceChoiceCard(
    service: ProviderServiceOption,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = if (isSelected) {
            BorderStroke(1.dp, DustyRosePrimary)
        } else {
            null
        },
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) SoftBlushTagBg else Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelected) 1.dp else 2.dp
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = service.serviceName,
                    color = TextDark,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = service.price?.let {
                        "Starting from SAR ${formatServicePrice(it)}"
                    } ?: "Starting price not provided",
                    color = DustyRosePrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            RadioButton(
                selected = isSelected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = DustyRosePrimary,
                    unselectedColor = TextGray
                )
            )
        }
    }
}

@Composable
private fun ProviderImagePlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftBlushTagBg),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(42.dp)) {
            val iconColor = TextGray
            val lineWidth = 1.8.dp.toPx()

            drawRoundRect(
                color = iconColor,
                topLeft = Offset(lineWidth, lineWidth),
                size = Size(
                    size.width - lineWidth * 2,
                    size.height - lineWidth * 2
                ),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = Stroke(width = lineWidth)
            )

            drawCircle(
                color = iconColor,
                radius = 2.5.dp.toPx(),
                center = Offset(size.width * 0.68f, size.height * 0.34f)
            )

            drawLine(
                color = iconColor,
                start = Offset(size.width * 0.18f, size.height * 0.78f),
                end = Offset(size.width * 0.43f, size.height * 0.52f),
                strokeWidth = lineWidth
            )

            drawLine(
                color = iconColor,
                start = Offset(size.width * 0.43f, size.height * 0.52f),
                end = Offset(size.width * 0.58f, size.height * 0.66f),
                strokeWidth = lineWidth
            )

            drawLine(
                color = iconColor,
                start = Offset(size.width * 0.58f, size.height * 0.66f),
                end = Offset(size.width * 0.76f, size.height * 0.48f),
                strokeWidth = lineWidth
            )
        }
    }
}

private fun providerServiceFromDocument(
    document: DocumentSnapshot
): ProviderServiceOption? {
    val serviceName = document.getString("serviceName")
        ?.trim()
        .orEmpty()

    if (serviceName.isBlank()) return null

    val price = when (val rawPrice = document.get("price")) {
        is Number -> rawPrice.toDouble()
        is String -> rawPrice.removePrefix("SAR").trim().toDoubleOrNull()
        else -> null
    }

    return ProviderServiceOption(
        id = document.id,
        serviceName = serviceName,
        price = price?.takeIf { it.isFinite() && it >= 0.0 }
    )
}

private fun formatBusinessStartingPrice(rawPrice: Any?): String {
    return when (rawPrice) {
        is Number -> "Starting from SAR ${formatServicePrice(rawPrice.toDouble())}"
        is String -> {
            val value = rawPrice.trim()
            when {
                value.isBlank() -> ""
                value.startsWith("Starting", ignoreCase = true) -> value
                value.contains("SAR", ignoreCase = true) -> "Starting from $value"
                else -> "Starting from SAR $value"
            }
        }
        else -> ""
    }
}

private fun formatServicePrice(price: Double): String =
    BigDecimal.valueOf(price).stripTrailingZeros().toPlainString()

@Preview(
    showBackground = true,
    name = "Firebase Provider Test",
    widthDp = 402,
    heightDp = 850
)
@Composable
fun ProviderDetailsFirebasePreview() {
    if (LocalInspectionMode.current) {
        BridelineTheme {
            Text("Run on device to test Firebase")
        }
        return
    }

    BridelineTheme {
        ProviderDetailsScreen(
            providerName = "",
            businessDocumentId = FIRESTORE_PROVIDER_BUSINESS_DOCUMENT_ID,
            onBackClick = {},
            onBookNowClick = { _, _, _ -> },
            onMessageClick = {},
            selectedBottomTab = BridelineNavTab.Home,
            onBottomNavClick = {}
        )
    }
}