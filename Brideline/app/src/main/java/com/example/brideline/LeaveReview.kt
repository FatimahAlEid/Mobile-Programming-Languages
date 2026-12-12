package com.example.brideline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.brideline.ui.BridelineServicesBottomBar
import com.example.brideline.ui.ServicesNavTab

private val ReviewRose = Color(0xFFD2647D)
private val ReviewBlush = Color(0xFFEDBEC8)
private val ReviewInk = Color(0xFF45353A)
private val ReviewMuted = Color(0xFF756D72)
private val ReviewBackground = Color(0xFFECEDF3)
private val ReviewFont = FontFamily(
    Font(R.font.archivo_semibold, FontWeight.SemiBold)
)

@Composable
fun LeaveReviewScreen(
    weddingId: String,
    appointmentId: String,
    providerName: String,
    onBack: () -> Unit,
    onReviewSubmitted: () -> Unit,
    onHome: () -> Unit = {},
    onServices: () -> Unit = {},
    onProfile: () -> Unit = {},
    modifier: Modifier = Modifier,
    isPreview: Boolean = LocalInspectionMode.current,
    viewModel: LeaveReviewViewModel = remember(weddingId, appointmentId, providerName, isPreview) {
        LeaveReviewViewModel(
            weddingId = weddingId,
            appointmentId = appointmentId,
            initialProviderName = providerName,
            isPreview = isPreview
        )
    }
) {
    val uiState by viewModel.uiState.collectAsState()
    var rating by rememberSaveable(appointmentId) { mutableIntStateOf(0) }
    var reviewText by rememberSaveable(appointmentId) { mutableStateOf("") }
    var submittedSuccess by rememberSaveable(appointmentId) { mutableStateOf(false) }

    val displayedDate = uiState.completedDateText.ifBlank { "05 Oct 2026" }

    Column(
        modifier
            .fillMaxSize()
            .background(ReviewBackground)
            .safeDrawingPadding()
            .imePadding()
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = ReviewInk)
            }
            ReviewText("Leave a Review", 22, Modifier.align(Alignment.Center))
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = ReviewBlush)
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ReviewText(
                            text = uiState.displayProvider,
                            size = 20,
                            modifier = Modifier.weight(1f)
                        )
                        if (uiState.category.isNotBlank()) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = uiState.category,
                                color = ReviewInk,
                                fontSize = 14.sp
                            )
                        }
                    }

                    if (uiState.region.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = uiState.region,
                            color = ReviewMuted,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Appointment completed: $displayedDate",
                        color = ReviewMuted,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            ReviewText("How was your experience?", 18)
            Spacer(Modifier.height(8.dp))
            Text("Tap a star to rate your experience.", color = ReviewMuted, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    (1..5).forEach { star ->
                        IconButton(
                            enabled = !uiState.isSubmitting,
                            onClick = {
                                rating = star
                                submittedSuccess = false
                                viewModel.clearNotices()
                            }
                        ) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Outlined.Star
                                else Icons.Outlined.StarOutline,
                                contentDescription = if (star == 1) "1 star" else "$star stars",
                                tint = ReviewRose,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            ReviewText("Write your review", 18)
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = reviewText,
                onValueChange = {
                    reviewText = it
                    submittedSuccess = false
                    viewModel.clearNotices()
                },
                enabled = !uiState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                placeholder = {
                    Text("Share your experience with this provider...", color = ReviewMuted)
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ReviewRose,
                    unfocusedBorderColor = ReviewBlush,
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    cursorColor = ReviewRose
                )
            )

            Spacer(Modifier.height(8.dp))
            Text("Your review helps other couples.", color = ReviewMuted, fontSize = 12.sp)

            uiState.error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = ReviewRose, fontSize = 14.sp)
            }

            if (submittedSuccess || uiState.previewSubmittedNotice) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Your review has been submitted successfully.",
                    color = Color(0xFF406747),
                    fontFamily = ReviewFont,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
            }

            Spacer(Modifier.height(24.dp))

            Button(
                enabled = !uiState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ReviewRose),
                onClick = {
                    viewModel.submitReview(
                        rating = rating,
                        reviewText = reviewText,
                        onReviewSubmitted = {
                            rating = 0
                            reviewText = ""
                            submittedSuccess = true
                        }
                    )
                }
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    ReviewText("Submit Review", 15, color = Color.White)
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        BridelineServicesBottomBar(
            selectedTab = ServicesNavTab.Services,
            onTabSelected = { tab ->
                when (tab) {
                    ServicesNavTab.Home -> onHome()
                    ServicesNavTab.Services -> onServices()
                    ServicesNavTab.Profile -> onProfile()
                }
            }
        )
    }
}

@Composable
private fun ReviewText(
    text: String,
    size: Int,
    modifier: Modifier = Modifier,
    color: Color = ReviewInk
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontFamily = ReviewFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = size.sp
    )
}

@Preview(
    name = "Leave a Review",
    showBackground = true,
    widthDp = 402,
    heightDp = 874
)
@Composable
private fun LeaveReviewScreenPreview() {
    MaterialTheme {
        LeaveReviewScreen(
            weddingId = "preview-wedding",
            appointmentId = "preview-appointment",
            providerName = "Rose Land",
            onBack = {},
            onReviewSubmitted = {}
        )
    }
}