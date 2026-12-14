package com.example.brideline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.brideline.ui.BridelineBottomBar
import com.example.brideline.ui.BridelineNavTab
import com.example.brideline.ui.theme.BridelineTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Data model for pending customer booking requests.
 */
data class PendingRequest(
    val id: String = "",
    val customerInitials: String,
    val customerName: String,
    val serviceName: String,
    val appointmentDateString: String
)

/**
 * Data model for upcoming provider appointments.
 */
data class UpcomingAppointment(
    val id: String = "",
    val monthShort: String,
    val dayOfMonth: String,
    val titleOrCustomerService: String,
    val dateTimeString: String
)

/**
 * Quick access item destinations.
 */
enum class QuickAccessType {
    SERVICES,
    CALENDAR,
    MESSAGES
}

private data class ProviderDashboardBooking(
    val id: String,
    val customerName: String,
    val serviceName: String,
    val appointmentAt: Date,
    val status: String
)

/**
 * Firestore-connected entry point for the provider dashboard.
 *
 * The provider's Firebase Authentication UID is also the businessId used by
 * the app when creating BusinessDetails and Service documents.
 */
@Composable
fun ProviderDashboardFirestoreScreen(
    providerId: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(),
    roleLabel: String = "Bride Line · Provider",
    onQuickAccessClick: (QuickAccessType) -> Unit = {},
    onViewAllRequestsClick: () -> Unit = {},
    onReviewRequestClick: (PendingRequest) -> Unit = {},
    onAcceptRequestClick: (PendingRequest) -> Unit = {},
    onDeclineRequestClick: (PendingRequest) -> Unit = {},
    onAppointmentClick: (UpcomingAppointment) -> Unit = {},
    onBottomNavClick: (String) -> Unit = {}
) {
    val db = remember { FirebaseFirestore.getInstance() }
    val coroutineScope = rememberCoroutineScope()

    var providerName by remember(providerId) { mutableStateOf("Provider") }
    var bookings by remember(providerId) {
        mutableStateOf(emptyList<ProviderDashboardBooking>())
    }
    var isLoading by remember(providerId) { mutableStateOf(true) }
    var loadError by remember(providerId) { mutableStateOf<String?>(null) }
    var actionError by remember(providerId) { mutableStateOf<String?>(null) }
    var retry by remember(providerId) {
        androidx.compose.runtime.mutableIntStateOf(0)
    }

    DisposableEffect(providerId, retry) {
        isLoading = true
        loadError = null

        var profileListener: ListenerRegistration? = null
        var bookingsListener: ListenerRegistration? = null

        if (providerId.isBlank()) {
            isLoading = false
            loadError = "Sign in with a provider account to load this dashboard."
        } else {
            val latestSnapshot = AtomicInteger(0)

            profileListener = db.collection("User")
                .document(providerId)
                .addSnapshotListener { snapshot, failure ->
                    if (failure != null) {
                        if (providerName == "Provider") {
                            loadError = failure.localizedMessage
                                ?: "Could not load the provider profile."
                        }
                    } else {
                        providerName = snapshot?.getString("fullName")
                            ?.trim()
                            ?.takeIf(String::isNotEmpty)
                            ?: "Provider"
                    }
                }

            bookingsListener = db.collection("Booking")
                .whereEqualTo("businessId", providerId)
                .addSnapshotListener { snapshot, failure ->
                    if (failure != null) {
                        isLoading = false
                        loadError = failure.localizedMessage
                            ?: "Could not load provider bookings."
                    } else if (snapshot != null) {
                        val generation = latestSnapshot.incrementAndGet()
                        val documents = snapshot.documents

                        if (documents.isEmpty()) {
                            bookings = emptyList()
                            isLoading = false
                            loadError = null
                        } else {
                            coroutineScope.launch {
                                runCatching {
                                    loadProviderDashboardBookings(db, documents)
                                }.onSuccess { loadedBookings ->
                                    if (generation == latestSnapshot.get()) {
                                        bookings = loadedBookings
                                        isLoading = false
                                        loadError = null
                                    }
                                }.onFailure { cause ->
                                    if (generation == latestSnapshot.get()) {
                                        isLoading = false
                                        loadError = cause.localizedMessage
                                            ?: "Could not read provider bookings."
                                    }
                                }
                            }
                        }
                    }
                }
        }

        onDispose {
            profileListener?.remove()
            bookingsListener?.remove()
        }
    }

    val now = Date()
    val todayStart = Calendar.getInstance().apply {
        time = now
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val tomorrowStart = (todayStart.clone() as Calendar).apply {
        add(Calendar.DAY_OF_MONTH, 1)
    }
    val confirmedBookings = bookings.filter {
        it.status.isConfirmedBookingStatus()
    }
    val todayBookingCount = confirmedBookings.count {
        !it.appointmentAt.before(todayStart.time) &&
                it.appointmentAt.before(tomorrowStart.time)
    }

    val pendingRequests = bookings
        .filter { it.status.trim().equals("pending", ignoreCase = true) }
        .sortedBy { it.appointmentAt }
        .map { booking ->
            PendingRequest(
                id = booking.id,
                customerInitials = booking.customerName.toInitials(),
                customerName = booking.customerName,
                serviceName = booking.serviceName,
                appointmentDateString = formatDashboardDate(
                    booking.appointmentAt,
                    "EEE - d MMM yyyy, h:mm a"
                )
            )
        }

    val upcomingAppointments = confirmedBookings
        .filter { !it.appointmentAt.before(now) }
        .sortedBy { it.appointmentAt }
        .map { booking ->
            UpcomingAppointment(
                id = booking.id,
                monthShort = formatDashboardDate(
                    booking.appointmentAt,
                    "MMM"
                ).uppercase(Locale.ENGLISH),
                dayOfMonth = formatDashboardDate(
                    booking.appointmentAt,
                    "d"
                ),
                titleOrCustomerService =
                    "${booking.serviceName} · ${booking.customerName}",
                dateTimeString = formatDashboardDate(
                    booking.appointmentAt,
                    "EEEE - h:mm a"
                )
            )
        }

    ProviderDashboardScreen(
        providerId = providerId,
        providerName = providerName,
        todayBookingCount = todayBookingCount,
        todayDateString = formatDashboardDate(now, "EEEE, d MMMM yyyy"),
        pendingRequests = pendingRequests,
        upcomingAppointments = upcomingAppointments,
        roleLabel = roleLabel,
        isLoading = isLoading,
        loadError = loadError,
        actionError = actionError,
        onRetryLoad = { retry++ },
        onQuickAccessClick = onQuickAccessClick,
        onViewAllRequestsClick = onViewAllRequestsClick,
        onReviewRequestClick = onReviewRequestClick,
        onAcceptRequestClick = { request ->
            coroutineScope.launch {
                try {
                    db.collection("Booking")
                        .document(request.id)
                        .update("bookingStatus", "confirmed")
                        .await()
                    actionError = null
                    onAcceptRequestClick(request)
                } catch (cause: Exception) {
                    actionError = cause.localizedMessage
                        ?: "Could not accept this request."
                }
            }
        },
        onDeclineRequestClick = { request ->
            coroutineScope.launch {
                try {
                    db.collection("Booking")
                        .document(request.id)
                        .update("bookingStatus", "declined")
                        .await()
                    actionError = null
                    onDeclineRequestClick(request)
                } catch (cause: Exception) {
                    actionError = cause.localizedMessage
                        ?: "Could not decline this request."
                }
            }
        },
        onAppointmentClick = onAppointmentClick,
        onBottomNavClick = onBottomNavClick
    )
}

private suspend fun loadProviderDashboardBookings(
    db: FirebaseFirestore,
    documents: List<DocumentSnapshot>
): List<ProviderDashboardBooking> = supervisorScope {
    val todayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time

    val relevantDocuments = documents.mapNotNull { document ->
        val status = document.getString("bookingStatus")
            ?: document.getString("status").orEmpty()
        val appointmentAt = document.getTimestamp("appointmentAt")?.toDate()
            ?: document.getTimestamp("scheduledDate")?.toDate()

        if (
            appointmentAt != null &&
            (
                    status.trim().equals("pending", ignoreCase = true) ||
                            (
                                    status.isConfirmedBookingStatus() &&
                                            !appointmentAt.before(todayStart)
                                    )
                    )
        ) {
            Triple(document, appointmentAt, status)
        } else {
            null
        }
    }

    relevantDocuments.map { (document, appointmentAt, status) ->
        async {
            val brideId = document.getString("brideId").orEmpty()
            val serviceId = document.getString("serviceId").orEmpty()

            val customerNameTask = async {
                if (brideId.isBlank()) {
                    ""
                } else {
                    runCatching {
                        db.collection("User")
                            .document(brideId)
                            .get()
                            .await()
                            .getString("fullName")
                            .orEmpty()
                    }.getOrDefault("")
                }
            }

            val serviceNameTask = async {
                if (serviceId.isBlank()) {
                    ""
                } else {
                    runCatching {
                        db.collection("Service")
                            .document(serviceId)
                            .get()
                            .await()
                            .getString("serviceName")
                            .orEmpty()
                    }.getOrDefault("")
                }
            }

            val customerName = customerNameTask.await()
                .ifBlank { document.getString("brideName").orEmpty() }
                .ifBlank { "Customer" }

            val serviceName = serviceNameTask.await()
                .ifBlank { document.getString("serviceName").orEmpty() }
                .ifBlank { document.getString("category").orEmpty() }
                .ifBlank { "Service" }

            ProviderDashboardBooking(
                id = document.id,
                customerName = customerName,
                serviceName = serviceName,
                appointmentAt = appointmentAt,
                status = status
            )
        }
    }.awaitAll()
}

private fun String.isConfirmedBookingStatus(): Boolean =
    trim().lowercase(Locale.ROOT) in setOf("confirmed", "accepted", "approved")

private fun String.toInitials(): String = trim()
    .split(Regex("\\s+"))
    .filter(String::isNotBlank)
    .take(2)
    .joinToString("") { part ->
        part.first().uppercaseChar().toString()
    }
    .ifBlank { "?" }

private fun formatDashboardDate(date: Date, pattern: String): String =
    SimpleDateFormat(pattern, Locale.ENGLISH).format(date)

private val RosePrimary = Color(0xFFD2647D)
private val RoseSoftBg = Color(0xFFF7D6DF)
private val ScreenBackground = Color(0xFFF6F6F8)
private val TextDark = Color(0xFF332227)
private val TextGray = Color(0xFF8C8A93)
private val ButtonGreyBg = Color(0xFFE5E0E2)

@Composable
fun ProviderDashboardScreen(
    providerId: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(),
    providerName: String,
    todayBookingCount: Int = 0,
    todayDateString: String = "",
    pendingRequests: List<PendingRequest> = emptyList(),
    upcomingAppointments: List<UpcomingAppointment> = emptyList(),
    roleLabel: String = "Bride Line · Provider",
    isLoading: Boolean = false,
    loadError: String? = null,
    actionError: String? = null,
    onRetryLoad: () -> Unit = {},
    onQuickAccessClick: (QuickAccessType) -> Unit = {},
    onViewAllRequestsClick: () -> Unit = {},
    onReviewRequestClick: (PendingRequest) -> Unit = {},
    onAcceptRequestClick: (PendingRequest) -> Unit = {},
    onDeclineRequestClick: (PendingRequest) -> Unit = {},
    onAppointmentClick: (UpcomingAppointment) -> Unit = {},
    onBottomNavClick: (String) -> Unit = {}
) {
    var showCalendarScreen by rememberSaveable { mutableStateOf(false) }
    var showMessagesScreen by rememberSaveable { mutableStateOf(false) }
    var showServicesScreen by rememberSaveable { mutableStateOf(false) }
    var selectedRequestId by rememberSaveable {
        mutableStateOf<String?>(null)
    }
    val selectedRequest = pendingRequests.firstOrNull {
        it.id == selectedRequestId
    }
    var selectedConversation by remember {
        mutableStateOf<ProviderMessageConversation?>(null)
    }

    when {
        selectedConversation != null -> {
            val conversation = selectedConversation!!
            ChatScreen(
                appointmentId = conversation.bookingId,
                onBack = { selectedConversation = null },
                onHome = {
                    selectedConversation = null
                    showMessagesScreen = false
                },
                onServices = {
                    selectedConversation = null
                    showMessagesScreen = false
                    showCalendarScreen = true
                },
                onProfile = {
                    selectedConversation = null
                    showMessagesScreen = false
                    onBottomNavClick(BridelineNavTab.Profile.name)
                },
                providerMode = true
            )
        }

        selectedRequest != null -> {
            val request = selectedRequest!!
            ProviderBookingRequestDetailsScreen(
                providerId = providerId,
                bookingId = request.id,
                fallbackRequest = request,
                onBack = { selectedRequestId = null },
                onAccept = {
                    selectedRequestId = null
                    onAcceptRequestClick(request)
                },
                onDecline = {
                    selectedRequestId = null
                    onDeclineRequestClick(request)
                },
                onBottomNavClick = { tab ->
                    selectedRequestId = null
                    when (tab) {
                        BridelineNavTab.Home -> Unit
                        BridelineNavTab.Calendar -> showCalendarScreen = true
                        BridelineNavTab.Profile ->
                            onBottomNavClick(tab.name)
                    }
                }
            )
        }

        showMessagesScreen -> {
            ProviderMessagesInboxScreen(
                providerId = providerId,
                onBack = { showMessagesScreen = false },
                onOpenConversation = { selectedConversation = it },
                onBottomNavClick = { tab ->
                    when (tab) {
                        BridelineNavTab.Home -> showMessagesScreen = false
                        BridelineNavTab.Calendar -> {
                            showMessagesScreen = false
                            showCalendarScreen = true
                        }
                        BridelineNavTab.Profile -> {
                            showMessagesScreen = false
                            onBottomNavClick(tab.name)
                        }
                    }
                }
            )
        }

        showServicesScreen -> {
            ProviderServicesScreen(
                providerId = providerId,
                onBack = { showServicesScreen = false },
                onBottomNavClick = { tab ->
                    when (tab) {
                        BridelineNavTab.Home -> showServicesScreen = false
                        BridelineNavTab.Calendar -> {
                            showServicesScreen = false
                            showCalendarScreen = true
                        }
                        BridelineNavTab.Profile -> {
                            showServicesScreen = false
                            onBottomNavClick(tab.name)
                        }
                    }
                }
            )
        }

        showCalendarScreen -> {
            ProviderBookingsCalendarScreen(
                providerId = providerId,
                onBottomNavClick = { tab ->
                    when (tab) {
                        BridelineNavTab.Home -> showCalendarScreen = false
                        BridelineNavTab.Calendar -> Unit
                        else -> onBottomNavClick(tab.name)
                    }
                }
            )
        }

        else -> {
            Scaffold(
                containerColor = ScreenBackground,
                bottomBar = {
                    BridelineBottomBar(
                        selectedTab = BridelineNavTab.Home,
                        onTabSelected = { tab ->
                            if (tab == BridelineNavTab.Calendar) {
                                showCalendarScreen = true
                            } else {
                                onBottomNavClick(tab.name)
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Header
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = roleLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = RosePrimary
                        )
                        Text(
                            text = "Provider Dashboard",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextDark
                        )
                        Text(
                            text = "Welcome back, $providerName",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = RosePrimary
                        )
                    }

                    if (isLoading) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = RosePrimary,
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "  Loading dashboard…",
                                fontSize = 13.sp,
                                color = TextGray
                            )
                        }
                    }

                    if (loadError != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(loadError, color = TextDark, fontSize = 13.sp)
                            TextButton(onClick = onRetryLoad) {
                                Text("Retry", color = RosePrimary)
                            }
                        }
                    }

                    if (actionError != null) {
                        Text(
                            text = actionError,
                            color = RosePrimary,
                            fontSize = 13.sp
                        )
                    }

                    TodaysOverviewCard(
                        bookingCount = todayBookingCount,
                        dateString = todayDateString
                    )

                    QuickAccessSection(
                        onQuickAccessClick = { destination ->
                            when (destination) {
                                QuickAccessType.CALENDAR ->
                                    showCalendarScreen = true

                                QuickAccessType.MESSAGES ->
                                    showMessagesScreen = true

                                QuickAccessType.SERVICES ->
                                    showServicesScreen = true
                            }
                        }
                    )

                    PendingRequestsSection(
                        requests = pendingRequests,
                        showEmptyState = !isLoading && loadError == null,
                        onViewAllClick = onViewAllRequestsClick,
                        onReviewClick = { request ->
                            selectedRequestId = request.id
                            onReviewRequestClick(request)
                        },
                        onAcceptClick = onAcceptRequestClick,
                        onDeclineClick = onDeclineRequestClick
                    )

                    UpcomingAppointmentsSection(
                        appointments = upcomingAppointments,
                        showEmptyState = !isLoading && loadError == null,
                        onAppointmentClick = onAppointmentClick
                    )
                }
            }
        }
    }
}

@Composable
private fun TodaysOverviewCard(
    bookingCount: Int,
    dateString: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = RosePrimary),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Today’s Overview",
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.9f)
            )
            Text(
                text = "$bookingCount Bookings Today",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = dateString,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun QuickAccessSection(
    onQuickAccessClick: (QuickAccessType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Quick Access",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickAccessCard(
                modifier = Modifier.weight(1f),
                title = "Services",
                icon = Icons.Outlined.Assignment,
                onClick = { onQuickAccessClick(QuickAccessType.SERVICES) }
            )
            QuickAccessCard(
                modifier = Modifier.weight(1f),
                title = "Calendar",
                icon = Icons.Outlined.CalendarMonth,
                onClick = { onQuickAccessClick(QuickAccessType.CALENDAR) }
            )
            QuickAccessCard(
                modifier = Modifier.weight(1f),
                title = "Messages",
                icon = Icons.Outlined.Email,
                onClick = { onQuickAccessClick(QuickAccessType.MESSAGES) }
            )
        }
    }
}

@Composable
private fun QuickAccessCard(
    modifier: Modifier = Modifier,
    title: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = RoseSoftBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = TextDark,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextDark
            )
        }
    }
}

@Composable
private fun PendingRequestsSection(
    requests: List<PendingRequest>,
    showEmptyState: Boolean,
    onViewAllClick: () -> Unit,
    onReviewClick: (PendingRequest) -> Unit,
    onAcceptClick: (PendingRequest) -> Unit,
    onDeclineClick: (PendingRequest) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pending Requests",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextDark
            )
            Text(
                text = "View all",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = RosePrimary,
                modifier = Modifier.clickable(onClick = onViewAllClick)
            )
        }

        if (requests.isEmpty()) {
            if (showEmptyState) {
                Text(
                    text = "No pending requests.",
                    fontSize = 13.sp,
                    color = TextGray
                )
            }
        } else {
            requests.forEach { request ->
                PendingRequestCard(
                    request = request,
                    onReviewClick = { onReviewClick(request) },
                    onAcceptClick = { onAcceptClick(request) },
                    onDeclineClick = { onDeclineClick(request) }
                )
            }
        }
    }
}

@Composable
private fun PendingRequestCard(
    request: PendingRequest,
    onReviewClick: () -> Unit,
    onAcceptClick: () -> Unit,
    onDeclineClick: () -> Unit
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(RoseSoftBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = request.customerInitials,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                }

                Column {
                    Text(
                        text = request.customerName,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextDark
                    )
                    Text(
                        text = request.serviceName,
                        fontSize = 13.sp,
                        color = TextGray
                    )
                }
            }

            Text(
                text = request.appointmentDateString,
                fontSize = 13.sp,
                color = TextGray
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onReviewClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ButtonGreyBg,
                        contentColor = TextDark
                    ),
                    contentPadding = PaddingValues(
                        horizontal = 8.dp,
                        vertical = 10.dp
                    ),
                    modifier = Modifier.weight(1.3f)
                ) {
                    Text(
                        text = "Review Request",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Button(
                    onClick = onAcceptClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RosePrimary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Accept",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = onDeclineClick,
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        RosePrimary
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = RosePrimary
                    ),
                    contentPadding = PaddingValues(
                        horizontal = 8.dp,
                        vertical = 10.dp
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Decline",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingAppointmentsSection(
    appointments: List<UpcomingAppointment>,
    showEmptyState: Boolean,
    onAppointmentClick: (UpcomingAppointment) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Upcoming Appointments",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextDark
        )

        if (appointments.isEmpty()) {
            if (showEmptyState) {
                Text(
                    text = "No upcoming appointments.",
                    fontSize = 13.sp,
                    color = TextGray
                )
            }
        } else {
            appointments.forEach { appointment ->
                UpcomingAppointmentCard(
                    appointment = appointment,
                    onClick = { onAppointmentClick(appointment) }
                )
            }
        }
    }
}

@Composable
private fun UpcomingAppointmentCard(
    appointment: UpcomingAppointment,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = RoseSoftBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = appointment.monthShort,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = RosePrimary
                    )
                    Text(
                        text = appointment.dayOfMonth,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = RosePrimary
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = appointment.titleOrCustomerService,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextDark
                )
                Text(
                    text = appointment.dateTimeString,
                    fontSize = 12.sp,
                    color = TextDark.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Provider Dashboard Preview")
@Composable
fun ProviderDashboardScreenPreview() {
    val samplePendingRequests = listOf(
        PendingRequest(
            id = "1",
            customerInitials = "ZA",
            customerName = "Zainab Al Abbas",
            serviceName = "Bridal Makeup",
            appointmentDateString = "Wed - 11 Mar 2027"
        )
    )

    val sampleUpcomingAppointments = listOf(
        UpcomingAppointment(
            id = "1",
            monthShort = "NOV",
            dayOfMonth = "11",
            titleOrCustomerService = "Juman Bridal Makeup",
            dateTimeString = "Wednesday - 05:00 PM"
        )
    )

    BridelineTheme {
        ProviderDashboardScreen(
            providerName = "Wejdan",
            todayBookingCount = 3,
            todayDateString = "Friday, 2 October 2026",
            pendingRequests = samplePendingRequests,
            upcomingAppointments = sampleUpcomingAppointments,
            roleLabel = "Bride Line · Provider"
        )
    }
}