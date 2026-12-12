package com.example.brideline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LeaveReviewUiState(
    val displayProvider: String = "Service Provider",
    val category: String = "",
    val region: String = "",
    val completedDateText: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val previewSubmittedNotice: Boolean = false
)

class LeaveReviewViewModel(
    private val weddingId: String,
    private val appointmentId: String,
    initialProviderName: String,
    isPreview: Boolean = false,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val isPreviewMode = isPreview || weddingId == "preview-wedding"

    private val previewCategory = when {
        initialProviderName.contains("Pearl", ignoreCase = true) -> "Venue"
        initialProviderName.contains("Bloom", ignoreCase = true) -> "Flowers"
        initialProviderName.contains("Rose", ignoreCase = true) -> "Photography"
        else -> "Florist"
    }

    private val previewDate = when {
        initialProviderName.contains("Pearl", ignoreCase = true) -> "20 Nov 2026"
        initialProviderName.contains("Bloom", ignoreCase = true) -> "23 Nov 2026"
        else -> "22 Nov 2026"
    }

    private val _uiState = MutableStateFlow(
        LeaveReviewUiState(
            displayProvider = initialProviderName.ifBlank { "Service Provider" },
            category = if (isPreviewMode) previewCategory else "",
            region = if (isPreviewMode) "Eastern Province" else "",
            completedDateText = if (isPreviewMode) previewDate else ""
        )
    )
    val uiState: StateFlow<LeaveReviewUiState> = _uiState.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    init {
        observeAppointment()
    }

    private fun observeAppointment() {
        if (isPreviewMode || appointmentId.isBlank()) return

        listenerRegistration = db.collection("Booking")
            .document(appointmentId)
            .addSnapshotListener { doc, _ ->
                if (doc != null && doc.exists()) {
                    viewModelScope.launch {
                        try {
                            var fetchedProvider = doc.getString("providerName").orEmpty().trim()
                            var fetchedCategory = doc.getString("category").orEmpty().trim()
                            var fetchedRegion = doc.getString("region").orEmpty().trim()

                            val businessId = doc.getString("businessId").orEmpty().trim()
                            if (businessId.isNotBlank() && (fetchedProvider.isBlank() || fetchedCategory.isBlank())) {
                                val businessDoc = db.collection("BusinessDetails")
                                    .document(businessId)
                                    .get()
                                    .await()
                                if (businessDoc.exists()) {
                                    if (fetchedProvider.isBlank()) {
                                        fetchedProvider = businessDoc.getString("businessName").orEmpty().trim()
                                    }
                                    if (fetchedCategory.isBlank()) {
                                        fetchedCategory = businessDoc.getString("category").orEmpty().trim()
                                    }
                                    if (fetchedRegion.isBlank()) {
                                        fetchedRegion = businessDoc.getString("region").orEmpty().trim()
                                    }
                                }
                            }

                            val fetchedDate = doc.extractFormattedDate(
                                "appointmentAt",
                                "scheduledDate",
                                "completedDate",
                                "date",
                                "appointmentDate",
                                "createdAt"
                            )

                            _uiState.update { state ->
                                state.copy(
                                    displayProvider = fetchedProvider.ifBlank { state.displayProvider },
                                    category = fetchedCategory,
                                    region = fetchedRegion,
                                    completedDateText = fetchedDate
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                }
            }
    }

    fun clearNotices() {
        _uiState.update { it.copy(error = null, previewSubmittedNotice = false) }
    }

    fun submitReview(
        rating: Int,
        reviewText: String,
        onReviewSubmitted: () -> Unit
    ) {
        if (_uiState.value.isSubmitting) return

        if (rating == 0) {
            _uiState.update { it.copy(error = "Please select a rating.") }
            return
        }

        val comment = reviewText.trim()
        _uiState.update { it.copy(error = null) }

        if (isPreviewMode) {
            _uiState.update { it.copy(previewSubmittedNotice = true) }
            onReviewSubmitted()
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            try {
                val bookingRef = db.collection("Booking").document(appointmentId)
                val ratingRef = db.collection("Rating").document(appointmentId)

                val existingRating = db.collection("Rating")
                    .whereEqualTo("bookingId", appointmentId)
                    .limit(1)
                    .get()
                    .await()
                check(existingRating.isEmpty) {
                    "This appointment already has a review."
                }

                db.runTransaction { transaction ->
                    val booking = transaction.get(bookingRef)
                    check(booking.exists() && booking.getString("weddingId") == weddingId) {
                        "Appointment not found for this wedding."
                    }

                    val status = booking.getString("bookingStatus")
                        .orEmpty()
                        .ifBlank { booking.getString("status").orEmpty() }
                        .trim()

                    check(status.equals("completed", ignoreCase = true)) {
                        "You can review a completed appointment."
                    }

                    val existingDoc = transaction.get(ratingRef)
                    check(!existingDoc.exists() && booking.getBoolean("reviewed") != true) {
                        "This appointment already has a review."
                    }

                    val reviewerId = auth.currentUser?.uid
                        ?: booking.getString("brideId").orEmpty()

                    val ratingData = mapOf(
                        "bookingId" to appointmentId,
                        "businessId" to booking.getString("businessId").orEmpty(),
                        "review" to comment,
                        "reviewDate" to FieldValue.serverTimestamp(),
                        "reviewerId" to reviewerId,
                        "stars" to rating
                    )

                    transaction.set(ratingRef, ratingData)
                    transaction.update(bookingRef, "reviewed", true)
                    Unit
                }.await()

                onReviewSubmitted()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(error = e.localizedMessage ?: "Could not submit your review.")
                }
            } finally {
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    override fun onCleared() {
        listenerRegistration?.remove()
        super.onCleared()
    }

    private fun DocumentSnapshot.extractFormattedDate(vararg fieldNames: String): String {
        val formatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        for (field in fieldNames) {
            val raw = get(field) ?: continue
            when (raw) {
                is Timestamp -> return formatter.format(raw.toDate())
                is Date -> return formatter.format(raw)
                is Long -> return formatter.format(Date(raw))
                is String -> if (raw.isNotBlank()) return raw.trim()
            }
        }
        return ""
    }
}