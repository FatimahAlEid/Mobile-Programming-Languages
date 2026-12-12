package com.example.brideline.ui.screens
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Date
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.brideline.ui.components.BrideBottomNavigationBar
import com.example.brideline.ui.theme.BridelineTheme

private val RosePrimary = Color(0xFFD2647D)
private val SoftRoseTint = Color(0xFFF7E4E8)
private val CardRoseBg = Color(0xFFF5D8DF)
private val CardRoseBorder = Color(0xFFE7B8C4)
private val ScreenBg = Color(0xFFF9F5F6)
private val WhiteCard = Color(0xFFFFFFFF)
private val DarkText = Color(0xFF2B1E22)
private val MutedText = Color(0xFF6E5A60)
private val UnavailableTint = Color(0xFFEAE5E7)
private val UnavailableText = Color(0xFFA69BA0)

private enum class DayStatus {
    AVAILABLE,
    SELECTED,
    BOOKED,
    UNAVAILABLE
}

private data class MonthCalendarSpec(
    val label: String,
    val daysInMonth: Int,
    // MON = 0, TUE = 1, WED = 2, THU = 3, FRI = 4, SAT = 5, SUN = 6
    val leadingEmptySlots: Int,
    val bookedDays: Set<Int>,
    val unavailableDays: Set<Int>,
    val defaultSelectedDay: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingScreen(
    providerName: String = "Rose Land",
    serviceCategory: String = "Florist · Eastern Province",
    onBackClick: () -> Unit = {},
    onConfirmAppointment: (dateLabel: String, timeSlot: String) -> Unit = { _, _ -> },
    onNavigateHome: () -> Unit = {},
    onNavigateServices: () -> Unit = {},
    onNavigateProfile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val db = remember {
        try {
            FirebaseFirestore.getInstance()
        } catch (_: Exception) {
            null
        }
    }
    val currentUser = remember {
        try {
            FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        }
    }
    val months = remember {
        listOf(
            MonthCalendarSpec(
                label = "December 2026",
                daysInMonth = 31,
                leadingEmptySlots = 1, // Dec 1, 2026 is Tuesday (index 1 after MON)
                bookedDays = setOf(8, 17, 23),
                unavailableDays = setOf(5, 6, 12, 13, 19, 20, 26, 27),
                defaultSelectedDay = 15
            ),
            MonthCalendarSpec(
                label = "January 2027",
                daysInMonth = 31,
                leadingEmptySlots = 4, // Jan 1, 2027 is Friday (index 4 after MON)
                bookedDays = setOf(12, 19, 26),
                unavailableDays = setOf(2, 3, 9, 10, 16, 17, 23, 24, 30, 31),
                defaultSelectedDay = 14
            ),
            MonthCalendarSpec(
                label = "February 2027",
                daysInMonth = 28,
                leadingEmptySlots = 0, // Feb 1, 2027 is Monday (index 0)
                bookedDays = setOf(9, 16, 23),
                unavailableDays = setOf(6, 7, 13, 14, 20, 21, 27, 28),
                defaultSelectedDay = 11
            )
        )
    }

    val availableTimes = remember {
        listOf("4:00 PM", "5:00 PM", "6:30 PM", "8:00 PM")
    }
    val dayHeaders = remember {
        listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    }

    var monthIndex by remember { mutableIntStateOf(0) }
    val currentMonth = months[monthIndex]

    var selectedDay by remember(monthIndex) { mutableIntStateOf(currentMonth.defaultSelectedDay) }
    var selectedTime by remember { mutableStateOf("5:00 PM") }
    var isConfirmed by remember { mutableStateOf(false) }

    val shortMonth = currentMonth.label.substringBefore(" ").take(3)
    val yearText = currentMonth.label.substringAfter(" ")
    val formattedSelectedDate = "$selectedDay-$shortMonth-$yearText"

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = ScreenBg,
        topBar = {
            TopAppBar(
                title = {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Book Appointment",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DarkText
                        )
                    }
                },
                actions = {
                    Spacer(modifier = Modifier.width(48.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ScreenBg
                )
            )
        },
        bottomBar = {
            BrideBottomNavigationBar(
                selectedTabIndex = 1,
                onHomeClick = onNavigateHome,
                onServicesClick = onNavigateServices,
                onProfileClick = onNavigateProfile
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Provider summary banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardRoseBg),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = providerName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = serviceCategory,
                            fontSize = 12.sp,
                            color = MutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Select a Date header + Month arrows
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Select a Date",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkText
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentMonth.label,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MonthNavCircleButton(
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous Month",
                                onClick = {
                                    monthIndex = (monthIndex - 1 + months.size) % months.size
                                    isConfirmed = false
                                }
                            )
                            MonthNavCircleButton(
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next Month",
                                onClick = {
                                    monthIndex = (monthIndex + 1) % months.size
                                    isConfirmed = false
                                }
                            )
                        }
                    }
                }
            }

            // Calendar card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = WhiteCard),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Weekday headers
                        Row(modifier = Modifier.fillMaxWidth()) {
                            dayHeaders.forEach { dayName ->
                                Text(
                                    text = dayName,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MutedText
                                )
                            }
                        }

                        // Calendar rows
                        val totalCells = currentMonth.leadingEmptySlots + currentMonth.daysInMonth
                        val rowCount = (totalCells + 6) / 7

                        for (row in 0 until rowCount) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (col in 0 until 7) {
                                    val cellIndex = row * 7 + col
                                    val dayNumber = cellIndex - currentMonth.leadingEmptySlots + 1

                                    if (dayNumber !in 1..currentMonth.daysInMonth) {
                                        Spacer(modifier = Modifier.weight(1f).height(38.dp))
                                    } else {
                                        val status = when {
                                            dayNumber == selectedDay -> DayStatus.SELECTED
                                            dayNumber in currentMonth.unavailableDays -> DayStatus.UNAVAILABLE
                                            dayNumber in currentMonth.bookedDays -> DayStatus.BOOKED
                                            else -> DayStatus.AVAILABLE
                                        }

                                        CalendarDayCell(
                                            day = dayNumber,
                                            status = status,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                if (status != DayStatus.UNAVAILABLE) {
                                                    selectedDay = dayNumber
                                                    isConfirmed = false
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Legend row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDotItem(color = SoftRoseTint, borderColor = CardRoseBorder, label = "Available")
                    LegendDotItem(color = RosePrimary, borderColor = RosePrimary, label = "Selected")
                    LegendDotItem(color = CardRoseBg, borderColor = RosePrimary, label = "Booked")
                    LegendDotItem(color = UnavailableTint, borderColor = UnavailableTint, label = "Unavailable")
                }
            }

            // Available Times
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Available Times",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableTimes.forEach { slot ->
                            val isSelected = slot == selectedTime
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) RosePrimary else SoftRoseTint)
                                    .clickable {
                                        selectedTime = slot
                                        isConfirmed = false
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = slot,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else DarkText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Booking summary card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardRoseBg),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = providerName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )
                        Text(
                            text = "Selected Date: $formattedSelectedDate",
                            fontSize = 12.sp,
                            color = MutedText
                        )
                        Text(
                            text = "Selected Time: $selectedTime",
                            fontSize = 12.sp,
                            color = MutedText
                        )
                    }
                }
            }

            if (isConfirmed) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = SoftRoseTint),
                        border = BorderStroke(1.dp, RosePrimary)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = RosePrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Appointment confirmed for $providerName on $formattedSelectedDate at $selectedTime.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = DarkText
                            )
                        }
                    }
                }
            }

            // Confirm Appointment button
            item {
                val coroutineScope = rememberCoroutineScope()
                Button(
                    onClick = {
                        coroutineScope.launch {
                            val uid = currentUser?.uid
                            var weddingId = "preview-wedding"
                            val firestore = db
                            if (uid != null && firestore != null) {
                                try {
                                    val weddingQuery = firestore.collection("Wedding")
                                        .whereEqualTo("groomId", uid)
                                        .limit(1)
                                        .get()
                                        .await()
                                    if (!weddingQuery.isEmpty) {
                                        weddingId = weddingQuery.documents.first().id
                                    } else {
                                        val brideQuery = firestore.collection("Wedding")
                                            .whereEqualTo("brideId", uid)
                                            .limit(1)
                                            .get()
                                            .await()
                                        if (!brideQuery.isEmpty) {
                                            weddingId = brideQuery.documents.first().id
                                        }
                                    }
                                } catch (_: Exception) {
                                }
                            }

                            val bookingData = hashMapOf(
                                "weddingId" to weddingId,
                                "userId" to (uid ?: ""),
                                "providerName" to providerName,
                                "serviceCategory" to serviceCategory,
                                "date" to formattedSelectedDate,
                                "time" to selectedTime,
                                "bookingStatus" to "Confirmed",
                                "appointmentAt" to Timestamp(Date())
                            )

                            if (firestore != null) {
                                try {
                                    firestore.collection("Booking")
                                        .add(bookingData)
                                        .await()
                                } catch (_: Exception) {
                                }
                            }

                            isConfirmed = true

                            onConfirmAppointment(
                                formattedSelectedDate,
                                selectedTime
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RosePrimary,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = if (isConfirmed) "Appointment Confirmed" else "Confirm Appointment",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthNavCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(SoftRoseTint)
            .border(1.dp, CardRoseBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = RosePrimary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    status: DayStatus,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor = when (status) {
        DayStatus.SELECTED -> RosePrimary
        DayStatus.BOOKED -> CardRoseBg
        DayStatus.AVAILABLE -> SoftRoseTint.copy(alpha = 0.75f)
        DayStatus.UNAVAILABLE -> UnavailableTint.copy(alpha = 0.65f)
    }
    val textColor = when (status) {
        DayStatus.SELECTED -> Color.White
        DayStatus.BOOKED -> RosePrimary
        DayStatus.AVAILABLE -> DarkText
        DayStatus.UNAVAILABLE -> UnavailableText
    }

    Column(
        modifier = modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(enabled = status != DayStatus.UNAVAILABLE, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = day.toString(),
            fontSize = 12.sp,
            fontWeight = if (status == DayStatus.SELECTED || status == DayStatus.BOOKED) {
                FontWeight.Bold
            } else {
                FontWeight.Medium
            },
            color = textColor,
            lineHeight = 14.sp
        )
        if (status == DayStatus.BOOKED) {
            Box(
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(RosePrimary)
            )
        }
    }
}

@Composable
private fun LegendDotItem(
    color: Color,
    borderColor: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, borderColor, CircleShape)
        )
        Text(
            text = label,
            fontSize = 10.sp,
            color = MutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun BookingScreenPreview() {
    BridelineTheme {
        BookingScreen()
    }
}