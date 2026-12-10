package com.example.brideline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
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

    private val isPreviewMode = appointmentId in setOf("1", "2", "3") && auth.currentUser == null

    private val _uiState = MutableStateFlow(
        ChatUiState(
            currentUserId = auth.currentUser?.uid ?: if (isPreviewMode) "preview-user" else null,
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
                currentUserId = user?.uid ?: if (isPreviewMode) "preview-user" else null,
                currentUserPhotoUrl = user?.photoUrl?.toString()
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
        val now = System.currentTimeMillis()
        val provider = when (appointmentId) {
            "2" -> "Bloom Events"
            "3" -> "Pearl Hall"
            else -> "Rose Studio"
        }
        _uiState.value = ChatUiState(
            providerName = provider,
            currentUserId = "preview-user",
            isLoading = false,
            messages = listOf(
                ChatMessage(
                    id = "m1",
                    senderId = "provider",
                    text = "Hello! How can we help with your wedding booking?",
                    timestamp = now - 600_000L
                ),
                ChatMessage(
                    id = "m2",
                    senderId = "preview-user",
                    text = "Hi! Just confirming our appointment details.",
                    timestamp = now - 300_000L
                )
            )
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

        _uiState.update { it.copy(isLoading = true, bookingError = null, chatError = null) }

        bookingListener = db.collection("Booking")
            .document(appointmentId)
            .addSnapshotListener { document, failure ->
                if (failure != null) {
                    _uiState.update {
                        it.copy(
                            bookingError = failure.localizedMessage
                                ?: "Could not load provider."
                        )
                    }
                    return@addSnapshotListener
                }

                viewModelScope.launch {
                    try {
                        var name = document?.getString("providerName").orEmpty().trim()
                        var imageUrl = document?.getString("providerImageUrl")
                            ?: document?.getString("profileImageUrl")
                            ?: document?.getString("imageUrl")

                        val businessId = document?.getString("businessId").orEmpty().trim()
                        if (businessId.isNotBlank() && (name.isBlank() || imageUrl.isNullOrBlank())) {
                            val businessDoc = db.collection("BusinessDetails")
                                .document(businessId)
                                .get()
                                .await()
                            if (businessDoc.exists()) {
                                if (name.isBlank()) {
                                    name = businessDoc.getString("businessName").orEmpty().trim()
                                }
                                if (imageUrl.isNullOrBlank()) {
                                    imageUrl = businessDoc.getString("imageUrl")
                                        ?: businessDoc.getString("profileImageUrl")
                                }
                            }
                        }

                        _uiState.update {
                            it.copy(
                                bookingError = null,
                                providerName = name.ifBlank { "Service Provider" },
                                providerImageUrl = imageUrl
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                    }
                }
            }

        messagesListener = db.collection("chats")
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
            val newMsg = ChatMessage(
                id = "preview_${System.currentTimeMillis()}",
                senderId = "preview-user",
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
            ?: error("Please sign in to send messages.")

        require(appointmentId.isNotBlank()) { "Appointment not found." }

        val messageData = mapOf(
            "senderId" to senderId,
            "text" to text,
            "timestamp" to System.currentTimeMillis(),
            "type" to (attachment?.type ?: "text"),
            "attachmentUrl" to attachment?.url,
            "attachmentName" to attachment?.name
        )

        db.collection("chats")
            .document(appointmentId)
            .collection("messages")
            .add(messageData)
            .await()
    }

    override fun onCleared() {
        auth.removeAuthStateListener(authListener)
        bookingListener?.remove()
        messagesListener?.remove()
        super.onCleared()
    }
}