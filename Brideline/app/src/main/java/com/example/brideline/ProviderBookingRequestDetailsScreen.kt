package com.example.brideline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.brideline.ui.BridelineBottomBar
import com.example.brideline.ui.BridelineNavTab
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RequestDetailsBackground = Color(0xFFF6F6F8)
private val RequestDetailsRose = Color(0xFFD2647D)
private val RequestDetailsBlush = Color(0xFFF7D6DF)
private val RequestDetailsInk = Color(0xFF332227)
private val RequestDetailsMuted = Color(0xFF8C8A93)

private data class ProviderBookingRequestDetails(
    val customerName: String,
    val customerEmail: String,
    val customerPhone: String,
    val serviceName: String,
    val category: String,
    val appointmentDate: String,
    val appointmentTime: String,
    val location: String,
    val region: String,
    val priceLabel: String,
    val notes: String,
    val status: String
)

/** Loads and displays a booking request owned by the signed-in provider. */
@Composable
fun ProviderBookingRequestDetailsScreen(
    providerId: String,
    bookingId: String,
    fallbackRequest: PendingRequest,
    onBack: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onBottomNavClick: (BridelineNavTab) -> Unit = {}
) {
    val db = remember { FirebaseFirestore.getInstance() }
    var details by remember(bookingId) {
        mutableStateOf<ProviderBookingRequestDetails?>(null)
    }
    var isLoading by remember(bookingId) { mutableStateOf(true) }
    var loadError by remember(bookingId) { mutableStateOf<String?>(null) }
    var retry by rememberSaveable(bookingId) { mutableIntStateOf(0) }

    LaunchedEffect(providerId, bookingId, retry) {
        isLoading = true
        loadError = null
        details = null

        try {
            val signedInUid = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
            check(providerId.isNotBlank() && providerId == signedInUid) {
                "Sign in with your provider account to review this request."
            }

            val profile = db.collection("User")
                .document(providerId)
                .get()
                .await()
            check(profile.getString("role").equals("provider", ignoreCase = true)) {
                "Only provider accounts can review booking requests."
            }

            val booking = db.collection("Booking")
                .document(bookingId)
                .get()
                .await()
            check(booking.exists() && booking.getString("businessId") == providerId) {
                "This request was not found for your provider account."
            }

            val brideId = booking.getString("brideId").orEmpty()
            val bride = if (brideId.isBlank()) {
                null
            } else {
                runCatching {
                    db.collection("User").document(brideId).get().await()
                }.getOrNull()
            }

            val serviceId = booking.getString("serviceId").orEmpty()
            val service = if (serviceId.isBlank()) {
                null
            } else {
                runCatching {
                    db.collection("Service").document(serviceId).get().await()
                }.getOrNull()
            }

            val timestamp = booking.getTimestamp("appointmentAt")
                ?: booking.getTimestamp("scheduledDate")
            val dateText = timestamp?.toDate()?.let {
                formatRequestDate(it, "EEEE, d MMMM yyyy")
            } ?: booking.firstText("appointmentDate", "date", "scheduledDate")
                .ifBlank { fallbackRequest.appointmentDateString }
            val timeText = timestamp?.toDate()?.let {
                formatRequestDate(it, "h:mm a")
            } ?: booking.firstText("appointmentTime", "time")

            val exactPrice = booking.get("price") ?: booking.get("amount")
            val startingPrice = service?.get("price")
            val priceLabel = when {
                exactPrice != null -> formatRequestPrice(exactPrice)
                    ?.let { "SAR $it" } ?: "Not provided"
                startingPrice != null -> formatRequestPrice(startingPrice)
                    ?.let { "Starting from SAR $it" } ?: "Not provided"
                else -> "Not provided"
            }

            val status = booking.getString("bookingStatus")
                ?.takeIf(String::isNotBlank)
                ?: booking.getString("status")
                ?: "Pending"
            val cleanedStatus = status.trim().ifBlank { "Pending" }

            details = ProviderBookingRequestDetails(
                customerName = bride?.getString("fullName")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?: booking.firstText("brideName", "customerName")
                        .ifBlank { fallbackRequest.customerName },
                customerEmail = bride?.getString("email")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?: booking.firstText("brideEmail", "customerEmail"),
                customerPhone = bride?.getString("phone")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?: booking.firstText("bridePhone", "customerPhone"),
                serviceName = service?.getString("serviceName")
                    ?.trim()
                    ?.takeIf(String::isNotBlank)
                    ?: booking.firstText("serviceName", "service", "category")
                        .ifBlank { fallbackRequest.serviceName },
                category = booking.firstText("category")
                    .ifBlank { service?.getString("category").orEmpty() },
                appointmentDate = dateText.ifBlank { "Not provided" },
                appointmentTime = timeText.ifBlank { "Not provided" },
                location = booking.firstText("location", "venue", "address")
                    .ifBlank { "Not provided" },
                region = booking.firstText("region", "city", "weddingLocation"),
                priceLabel = priceLabel,
                notes = booking.firstText(
                    "specialRequests",
                    "requestNotes",
                    "notes",
                    "message"
                ),
                status = cleanedStatus.replaceFirstChar { it.uppercaseChar() }
            )
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            loadError = cause.localizedMessage ?: "Could not load this request."
        } finally {
            isLoading = false
        }
    }

    val requestDetails = details
    val isPending = requestDetails?.status.equals("Pending", ignoreCase = true)

    Scaffold(
        containerColor = RequestDetailsBackground,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
            ) {
                if (requestDetails != null && isPending) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDecline,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = RequestDetailsRose
                            ),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Text("Decline", fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = onAccept,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RequestDetailsRose,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            Text("Accept request", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                BridelineBottomBar(
                    selectedTab = BridelineNavTab.Home,
                    onTabSelected = onBottomNavClick
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = RequestDetailsInk
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Booking Request",
                        color = RequestDetailsInk,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Review the bride’s appointment details",
                        color = RequestDetailsMuted,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = RequestDetailsRose)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Loading request…", color = RequestDetailsMuted)
                    }
                }

                requestDetails == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = loadError ?: "Request details are unavailable.",
                            color = RequestDetailsInk,
                            textAlign = TextAlign.Center
                        )
                        TextButton(onClick = { retry++ }) {
                            Text("Try again", color = RequestDetailsRose)
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatusCard(requestDetails.status)

                        RequestDetailsCard(title = "Bride") {
                            RequestDetailRow("Name", requestDetails.customerName)
                            if (requestDetails.customerEmail.isNotBlank()) {
                                RequestDetailRow("Email", requestDetails.customerEmail)
                            }
                            if (requestDetails.customerPhone.isNotBlank()) {
                                RequestDetailRow("Phone", requestDetails.customerPhone)
                            }
                        }

                        RequestDetailsCard(title = "Appointment") {
                            RequestDetailRow("Service", requestDetails.serviceName)
                            if (requestDetails.category.isNotBlank()) {
                                RequestDetailRow("Category", requestDetails.category)
                            }
                            RequestDetailRow("Date", requestDetails.appointmentDate)
                            RequestDetailRow("Time", requestDetails.appointmentTime)
                            RequestDetailRow("Price", requestDetails.priceLabel)
                            RequestDetailRow("Location", requestDetails.location)
                            if (requestDetails.region.isNotBlank()) {
                                RequestDetailRow("Area", requestDetails.region)
                            }
                        }

                        if (requestDetails.notes.isNotBlank()) {
                            RequestDetailsCard(title = "Bride’s notes") {
                                Text(
                                    text = requestDetails.notes,
                                    color = RequestDetailsInk,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(status: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = RequestDetailsBlush)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "REQUEST STATUS",
                color = RequestDetailsMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = status,
                color = RequestDetailsInk,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun RequestDetailsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                color = RequestDetailsInk,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

@Composable
private fun RequestDetailRow(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            color = RequestDetailsMuted,
            fontSize = 12.sp
        )
        Text(
            text = value.ifBlank { "Not provided" },
            color = RequestDetailsInk,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

private fun DocumentSnapshot.firstText(vararg keys: String): String =
    keys.firstNotNullOfOrNull { key ->
        get(key)?.toString()?.trim()?.takeIf(String::isNotBlank)
    }.orEmpty()

private fun formatRequestDate(date: Date, pattern: String): String =
    SimpleDateFormat(pattern, Locale.ENGLISH).format(date)

private fun formatRequestPrice(rawPrice: Any): String? {
    val text = when (rawPrice) {
        is Number -> BigDecimal.valueOf(rawPrice.toDouble())
            .stripTrailingZeros()
            .toPlainString()
        is String -> rawPrice.trim().removePrefix("SAR").trim()
        else -> return null
    }

    return text.toBigDecimalOrNull()
        ?.stripTrailingZeros()
        ?.toPlainString()
}