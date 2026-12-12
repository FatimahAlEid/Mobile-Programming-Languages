package com.example.brideline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class ChatMessage(
    val id: String = "",
    val senderId: String = "",
    val text: String = "",
    val timestamp: Long? = null,
    val type: String = "text",
    val attachmentUrl: String? = null,
    val attachmentName: String? = null
)

data class PendingAttachment(
    val type: String,
    val name: String,
    val url: String?
)

data class ChatUiState(
    val providerName: String = "Service Provider",
    val chatSubtitle: String = "Chat with service provider",
    val providerImageUrl: String? = null,
    val currentUserPhotoUrl: String? = null,
    val currentUserId: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = true,
    val bookingError: String? = null,
    val chatError: String? = null
) {
    val error: String?
        get() = chatError ?: bookingError
}

class ChatViewModel(
    private val appointmentId: String,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val isPreviewMode =
        appointmentId in setOf("1", "2", "3", "preview-appointment")
    private var fallbackBrideId: String? = null

    private val _uiState = MutableStateFlow(
        ChatUiState(
            currentUserId = auth.currentUser?.uid
                ?: if (isPreviewMode) "preview-user" else null,
            currentUserPhotoUrl = auth.currentUser?.photoUrl?.toString()
        )
    )
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var bookingListener: ListenerRegistration? = null
    private var messagesListener: ListenerRegistration? = null

    private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _uiState.update {
            it.copy(
                currentUserId = user?.uid
                    ?: fallbackBrideId
                    ?: if (isPreviewMode) "preview-user" else null,
                currentUserPhotoUrl = user?.photoUrl?.toString()
                    ?: it.currentUserPhotoUrl
            )
        }
        startListeners()
    }

    init {
        if (isPreviewMode) {
            loadPreviewChat()
        } else {
            auth.addAuthStateListener(authListener)
            startListeners()
        }
    }

    private fun loadPreviewChat() {
        val provider = when (appointmentId) {
            "2" -> "Bloom Events"
            "3" -> "Pearl Hall"
            else -> "Rose Studio"
        }
        _uiState.value = ChatUiState(
            providerName = provider,
            chatSubtitle = "Chat with service provider",
            currentUserId = auth.currentUser?.uid ?: "preview-user",
            currentUserPhotoUrl = auth.currentUser?.photoUrl?.toString(),
            isLoading = false,
            messages = emptyList()
        )
    }

    private fun startListeners() {
        bookingListener?.remove()
        messagesListener?.remove()

        if (isPreviewMode) return

        if (appointmentId.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    chatError = "Appointment not found."
                )
            }
            return
        }

        _uiState.update {
            it.copy(isLoading = true, bookingError = null, chatError = null)
        }

        bookingListener = db.collection("Booking")
            .document(appointmentId)
            .addSnapshotListener { document, failure ->
                if (failure != null) {
                    _uiState.update {
                        it.copy(
                            bookingError = failure.localizedMessage
                                ?: "Could not load conversation details."
                        )
                    }
                    return@addSnapshotListener
                }

                viewModelScope.launch {
                    try {
                        val businessId =
                            document?.getString("businessId").orEmpty().trim()
                        val brideId =
                            document?.getString("brideId").orEmpty().trim()

                        if (brideId.isNotBlank()) {
                            fallbackBrideId = brideId
                        }

                        val currentUid = auth.currentUser?.uid ?: brideId
                        var userRole = ""
                        var myPhotoUrl = auth.currentUser?.photoUrl?.toString()

                        if (currentUid.isNotBlank()) {
                            val currentUserDoc = db.collection("User")
                                .document(currentUid)
                                .get()
                                .await()

                            if (currentUserDoc.exists()) {
                                userRole =
                                    currentUserDoc.getString("role").orEmpty().trim()
                                val dbPhoto =
                                    currentUserDoc.getString("profileImage")
                                        .orEmpty()
                                        .trim()

                                if (dbPhoto.isNotBlank()) {
                                    myPhotoUrl = dbPhoto
                                }
                            }
                        }

                        var businessOwnerId = ""
                        var providerName =
                            document?.getString("providerName").orEmpty().trim()
                        var providerImage =
                            document?.getString("providerImageUrl")
                                ?: document?.getString("profileImageUrl")
                                ?: document?.getString("imageUrl")

                        if (businessId.isNotBlank()) {
                            val businessDoc = db.collection("BusinessDetails")
                                .document(businessId)
                                .get()
                                .await()

                            if (businessDoc.exists()) {
                                businessOwnerId =
                                    businessDoc.getString("ownerId")
                                        ?: businessDoc.getString("providerId")
                                                ?: businessDoc.getString("userId")
                                                ?: businessId

                                if (providerName.isBlank()) {
                                    providerName = businessDoc
                                        .getString("businessName")
                                        .orEmpty()
                                        .trim()
                                }

                                if (providerImage.isNullOrBlank()) {
                                    providerImage =
                                        businessDoc.getString("imageUrl")
                                            ?: businessDoc.getString("profileImageUrl")
                                }
                            }
                        }

                        val isProviderUser =
                            userRole.equals("provider", ignoreCase = true) ||
                                    (
                                            currentUid.isNotBlank() &&
                                                    (
                                                            currentUid == businessId ||
                                                                    currentUid == businessOwnerId
                                                            )
                                            )

                        if (isProviderUser) {
                            var clientName = ""
                            var clientImage: String? = null

                            if (brideId.isNotBlank()) {
                                val clientDoc = db.collection("User")
                                    .document(brideId)
                                    .get()
                                    .await()

                                if (clientDoc.exists()) {
                                    clientName = clientDoc
                                        .getString("fullName")
                                        .orEmpty()
                                        .trim()
                                    clientImage = clientDoc
                                        .getString("profileImage")
                                        ?.takeIf { it.isNotBlank() }
                                }
                            }

                            _uiState.update {
                                it.copy(
                                    bookingError = null,
                                    currentUserId = currentUid.ifBlank {
                                        it.currentUserId
                                    },
                                    providerName = clientName.ifBlank { "Client" },
                                    chatSubtitle = "Chat with client",
                                    providerImageUrl = clientImage,
                                    currentUserPhotoUrl = myPhotoUrl
                                )
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    bookingError = null,
                                    currentUserId = currentUid.ifBlank {
                                        it.currentUserId
                                    },
                                    providerName = providerName.ifBlank {
                                        "Service Provider"
                                    },
                                    chatSubtitle = "Chat with service provider",
                                    providerImageUrl = providerImage,
                                    currentUserPhotoUrl = myPhotoUrl
                                )
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            }

        messagesListener = db.collection("Chat")
            .document(appointmentId)
            .collection("messages")
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, failure ->
                if (failure != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            chatError = failure.localizedMessage
                                ?: "Could not load messages."
                        )
                    }
                } else {
                    val loadedMessages = snapshot?.documents.orEmpty().map { doc ->
                        val time = when (val value = doc.get("timestamp")) {
                            is Number -> value.toLong()
                            is Timestamp -> value.toDate().time
                            else -> null
                        }

                        ChatMessage(
                            id = doc.id,
                            senderId = doc.getString("senderId").orEmpty(),
                            text = doc.getString("text").orEmpty(),
                            timestamp = time,
                            type = doc.getString("type") ?: "text",
                            attachmentUrl = doc.getString("attachmentUrl"),
                            attachmentName = doc.getString("attachmentName")
                        )
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            chatError = null,
                            messages = loadedMessages
                        )
                    }
                }
            }
    }

    suspend fun sendMessage(text: String, attachment: PendingAttachment?) {
        if (isPreviewMode) {
            val senderId = auth.currentUser?.uid ?: "preview-user"
            val newMsg = ChatMessage(
                id = "preview_${System.currentTimeMillis()}",
                senderId = senderId,
                text = text,
                timestamp = System.currentTimeMillis(),
                type = attachment?.type ?: "text",
                attachmentUrl = attachment?.url,
                attachmentName = attachment?.name
            )
            _uiState.update { it.copy(messages = it.messages + newMsg) }
            return
        }

        val senderId = auth.currentUser?.uid
            ?: fallbackBrideId
            ?: _uiState.value.currentUserId
            ?: "PRm2ZLLjvYozcPL2VQCt"

        require(appointmentId.isNotBlank()) { "Appointment not found." }

        val brideIdForSummary = fallbackBrideId
            ?: db.collection("Booking")
                .document(appointmentId)
                .get()
                .await()
                .getString("brideId")
                ?.takeIf { it.isNotBlank() }
            ?: senderId

        val now = System.currentTimeMillis()
        val chatSummary = mapOf(
            "appointmentId" to appointmentId,
            "brideId" to brideIdForSummary,
            "lastMessage" to (text.ifBlank {
                attachment?.name ?: "Attachment"
            }),
            "updatedAt" to now
        )

        val messageData = mapOf(
            "senderId" to senderId,
            "text" to text,
            "timestamp" to now,
            "type" to (attachment?.type ?: "text"),
            "attachmentUrl" to attachment?.url,
            "attachmentName" to attachment?.name
        )

        val chatDocRef = db.collection("Chat").document(appointmentId)
        chatDocRef.set(chatSummary, SetOptions.merge()).await()
        chatDocRef.collection("messages").add(messageData).await()
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        bookingListener?.remove()
        messagesListener?.remove()
        super.onCleared()
    }
}