package com.example.brideline

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.brideline.ui.BridelineBottomBar
import com.example.brideline.ui.BridelineNavTab
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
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

private val ProviderInboxBackground = Color(0xFFF6F6F8)
private val ProviderInboxPink = Color(0xFFF7D6DF)
private val ProviderInboxRose = Color(0xFFD2647D)
private val ProviderInboxInk = Color(0xFF332227)
private val ProviderInboxMuted = Color(0xFF8C8A93)

data class ProviderMessageConversation(
    val bookingId: String,
    val brideName: String,
    val brideImageUrl: String?,
    val serviceName: String,
    val latestMessage: String,
    val latestMessageAt: Long?,
    val latestSenderId: String
)

private data class ProviderConversationDetails(
    val bookingId: String,
    val brideName: String,
    val brideImageUrl: String?,
    val serviceName: String
)

@Composable
fun ProviderMessagesInboxScreen(
    providerId: String = FirebaseAuth.getInstance().currentUser?.uid.orEmpty(),
    onBack: () -> Unit,
    onOpenConversation: (ProviderMessageConversation) -> Unit,
    onBottomNavClick: (BridelineNavTab) -> Unit = {}
) {
    val db = remember { FirebaseFirestore.getInstance() }
    val coroutineScope = rememberCoroutineScope()

    var conversations by remember(providerId) {
        mutableStateOf(emptyList<ProviderMessageConversation>())
    }
    var isLoading by remember(providerId) { mutableStateOf(true) }
    var loadError by remember(providerId) { mutableStateOf<String?>(null) }
    var retry by rememberSaveable(providerId) { mutableIntStateOf(0) }

    DisposableEffect(db, providerId, retry) {
        isLoading = true
        loadError = null

        val messageListeners = mutableMapOf<String, ListenerRegistration>()
        val detailsByBookingId = mutableMapOf<String, ProviderConversationDetails>()
        val latestBookingSnapshot = AtomicInteger(0)
        var bookingsListener: ListenerRegistration? = null

        if (providerId.isBlank()) {
            isLoading = false
            loadError = "Sign in with a provider account to see your messages."
        } else {
            bookingsListener = db.collection("Booking")
                .whereEqualTo("businessId", providerId)
                .addSnapshotListener { snapshot, failure ->
                    if (failure != null) {
                        isLoading = false
                        loadError = failure.localizedMessage
                            ?: "Could not load your conversations."
                    } else if (snapshot != null) {
                        val generation = latestBookingSnapshot.incrementAndGet()
                        val bookingDocuments = snapshot.documents
                        val currentBookingIds = bookingDocuments.map { it.id }.toSet()

                        messageListeners.keys
                            .filterNot(currentBookingIds::contains)
                            .toList()
                            .forEach { bookingId ->
                                messageListeners.remove(bookingId)?.remove()
                                detailsByBookingId.remove(bookingId)
                            }

                        if (bookingDocuments.isEmpty()) {
                            messageListeners.values.forEach { it.remove() }
                            messageListeners.clear()
                            detailsByBookingId.clear()
                            conversations = emptyList()
                            isLoading = false
                            loadError = null
                        } else {
                            coroutineScope.launch {
                                try {
                                    val details = supervisorScope {
                                        bookingDocuments.map { document ->
                                            async {
                                                loadConversationDetails(db, document)
                                            }
                                        }.awaitAll()
                                    }

                                    if (generation != latestBookingSnapshot.get()) {
                                        return@launch
                                    }

                                    detailsByBookingId.clear()
                                    detailsByBookingId.putAll(
                                        details.associateBy { it.bookingId }
                                    )
                                    conversations = conversations.filter {
                                        it.bookingId in currentBookingIds
                                    }

                                    details.forEach { conversationDetails ->
                                        val bookingId = conversationDetails.bookingId

                                        if (bookingId !in messageListeners) {
                                            val listener = db.collection("Chat")
                                                .document(bookingId)
                                                .collection("messages")
                                                .orderBy(
                                                    "timestamp",
                                                    Query.Direction.DESCENDING
                                                )
                                                .limit(1)
                                                .addSnapshotListener {
                                                        messages,
                                                        messageFailure ->
                                                    if (messageFailure != null) {
                                                        loadError =
                                                            messageFailure.localizedMessage
                                                                ?: "Could not load a conversation."
                                                        isLoading = false
                                                    } else {
                                                        loadError = null
                                                        isLoading = false

                                                        val latestMessage =
                                                            messages?.documents?.firstOrNull()

                                                        if (latestMessage == null) {
                                                            conversations =
                                                                conversations.filterNot {
                                                                    it.bookingId == bookingId
                                                                }
                                                        } else {
                                                            val currentDetails =
                                                                detailsByBookingId[bookingId]
                                                                    ?: conversationDetails

                                                            val time = when (
                                                                val value =
                                                                    latestMessage.get("timestamp")
                                                            ) {
                                                                is Number -> value.toLong()
                                                                is Timestamp ->
                                                                    value.toDate().time

                                                                else -> null
                                                            }

                                                            val messageType =
                                                                latestMessage.getString("type")
                                                                    .orEmpty()
                                                            val messageText =
                                                                latestMessage.getString("text")
                                                                    .orEmpty()
                                                            val attachmentName =
                                                                latestMessage.getString(
                                                                    "attachmentName"
                                                                )

                                                            val preview = when {
                                                                messageText.isNotBlank() ->
                                                                    messageText

                                                                messageType == "image" ->
                                                                    "Photo"

                                                                messageType == "file" ->
                                                                    attachmentName
                                                                        ?.takeIf(String::isNotBlank)
                                                                        ?: "File"

                                                                messageType == "location" ->
                                                                    "Location"

                                                                else -> "Message"
                                                            }

                                                            val conversation =
                                                                ProviderMessageConversation(
                                                                    bookingId = bookingId,
                                                                    brideName =
                                                                        currentDetails.brideName,
                                                                    brideImageUrl =
                                                                        currentDetails.brideImageUrl,
                                                                    serviceName =
                                                                        currentDetails.serviceName,
                                                                    latestMessage = preview,
                                                                    latestMessageAt = time,
                                                                    latestSenderId =
                                                                        latestMessage
                                                                            .getString("senderId")
                                                                            .orEmpty()
                                                                )

                                                            conversations = (
                                                                    conversations.filterNot {
                                                                        it.bookingId == bookingId
                                                                    } + conversation
                                                                    ).sortedByDescending {
                                                                    it.latestMessageAt ?: 0L
                                                                }
                                                        }
                                                    }
                                                }

                                            messageListeners[bookingId] = listener
                                        }
                                    }

                                    isLoading = false
                                    loadError = null
                                } catch (cause: CancellationException) {
                                    throw cause
                                } catch (cause: Exception) {
                                    if (generation == latestBookingSnapshot.get()) {
                                        isLoading = false
                                        loadError = cause.localizedMessage
                                            ?: "Could not load your conversations."
                                    }
                                }
                            }
                        }
                    }
                }
        }

        onDispose {
            bookingsListener?.remove()
            messageListeners.values.forEach { it.remove() }
            messageListeners.clear()
        }
    }

    Scaffold(
        containerColor = ProviderInboxBackground,
        bottomBar = {
            BridelineBottomBar(
                selectedTab = BridelineNavTab.Home,
                onTabSelected = onBottomNavClick
            )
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
                        tint = ProviderInboxInk
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Messages",
                        color = ProviderInboxInk,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Conversations with brides",
                        color = ProviderInboxMuted,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(Modifier.size(12.dp))

            when {
                isLoading && conversations.isEmpty() -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = ProviderInboxRose)
                }

                loadError != null && conversations.isEmpty() -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = loadError.orEmpty(),
                        color = ProviderInboxMuted,
                        fontSize = 14.sp
                    )
                    TextButton(onClick = { retry++ }) {
                        Text("Retry", color = ProviderInboxRose)
                    }
                }

                conversations.isEmpty() -> Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No messages yet. When a bride sends you a message, her conversation will appear here.",
                        modifier = Modifier.padding(horizontal = 24.dp),
                        color = ProviderInboxMuted,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }

                else -> LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(conversations, key = { it.bookingId }) { conversation ->
                        ProviderConversationCard(
                            conversation = conversation,
                            providerId = providerId,
                            onClick = { onOpenConversation(conversation) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderConversationCard(
    conversation: ProviderMessageConversation,
    providerId: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(ProviderInboxPink),
                contentAlignment = Alignment.Center
            ) {
                if (!conversation.brideImageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = conversation.brideImageUrl,
                        contentDescription = conversation.brideName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Text(
                        text = conversation.brideName.providerInitials(),
                        color = ProviderInboxRose,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = conversation.brideName,
                        modifier = Modifier.weight(1f),
                        color = ProviderInboxInk,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatProviderInboxTime(conversation.latestMessageAt),
                        color = ProviderInboxMuted,
                        fontSize = 11.sp
                    )
                }

                Text(
                    text = conversation.serviceName,
                    color = ProviderInboxRose,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = if (conversation.latestSenderId == providerId) {
                        "You: ${conversation.latestMessage}"
                    } else {
                        conversation.latestMessage
                    },
                    color = ProviderInboxMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "Open conversation",
                tint = ProviderInboxRose
            )
        }
    }
}

private suspend fun loadConversationDetails(
    db: FirebaseFirestore,
    booking: DocumentSnapshot
): ProviderConversationDetails {
    val brideId = booking.getString("brideId")
        ?: booking.getString("customerId")
        ?: booking.getString("userId").orEmpty()
    val serviceId = booking.getString("serviceId").orEmpty()

    val brideDocument = try {
        if (brideId.isBlank()) {
            null
        } else {
            db.collection("User")
                .document(brideId)
                .get()
                .await()
        }
    } catch (cause: CancellationException) {
        throw cause
    } catch (_: Exception) {
        null
    }

    val serviceDocument = try {
        if (serviceId.isBlank()) {
            null
        } else {
            db.collection("Service")
                .document(serviceId)
                .get()
                .await()
        }
    } catch (cause: CancellationException) {
        throw cause
    } catch (_: Exception) {
        null
    }

    val brideName = brideDocument?.getString("fullName")
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?: booking.getString("brideName")
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        ?: booking.getString("customerName")
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        ?: "Bride"

    val brideImageUrl = brideDocument?.getString("profileImage")
        ?: brideDocument?.getString("profileImageUrl")
        ?: booking.getString("brideImageUrl")

    val serviceName = serviceDocument?.getString("serviceName")
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?: booking.getString("serviceName")
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        ?: booking.getString("category")
            ?.trim()
            ?.takeIf(String::isNotEmpty)
        ?: "Service"

    return ProviderConversationDetails(
        bookingId = booking.id,
        brideName = brideName,
        brideImageUrl = brideImageUrl,
        serviceName = serviceName
    )
}

private fun String.providerInitials(): String = trim()
    .split(Regex("\\s+"))
    .filter(String::isNotBlank)
    .take(2)
    .joinToString("") { it.first().uppercaseChar().toString() }
    .ifBlank { "B" }

private fun formatProviderInboxTime(timestamp: Long?): String {
    if (timestamp == null) return ""

    val messageCalendar = Calendar.getInstance().apply {
        timeInMillis = timestamp
    }
    val today = Calendar.getInstance()
    val isToday =
        messageCalendar.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                messageCalendar.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)

    return if (isToday) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
    } else {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
    }
}
