package com.example.brideline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class AppointmentRow(
    val id: String,
    val provider: String,
    val category: String,
    val time: Long,
    val status: String,
    val imageUrl: String
)

data class BookedAppointmentsUiState(
    val rows: List<AppointmentRow> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null
)

class BookedAppointmentsViewModel(
    private val weddingId: String,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : ViewModel() {

    private val _uiState = MutableStateFlow(BookedAppointmentsUiState())
    val uiState: StateFlow<BookedAppointmentsUiState> = _uiState.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    init {
        loadAppointments()
    }

    fun loadAppointments() {
        listenerRegistration?.remove()

        if (weddingId.isBlank()) {
            _uiState.value = BookedAppointmentsUiState(
                isLoading = false,
                error = "Your wedding could not be identified."
            )
            return
        }

        if (weddingId == "preview-wedding") {
            val now = System.currentTimeMillis()
            val day = 86_400_000L
            _uiState.value = BookedAppointmentsUiState(
                rows = listOf(
                    AppointmentRow("1", "Rose Studio", "Photography", now + day, "Confirmed", ""),
                    AppointmentRow("2", "Bloom Events", "Flowers", now + 2 * day, "Pending", ""),
                    AppointmentRow("3", "Pearl Hall", "Venue", now - day, "Completed", "")
                ),
                isLoading = false,
                error = null
            )
            return
        }

        _uiState.update { it.copy(isLoading = true, error = null) }

        listenerRegistration = db.collection("Booking")
            .whereEqualTo("weddingId", weddingId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, failure ->
                if (failure != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = failure.localizedMessage ?: "Could not load appointments."
                        )
                    }
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    viewModelScope.launch {
                        try {
                            val bookings = snapshot.documents.map { doc ->
                                val date = requireNotNull(
                                    doc.getTimestamp("appointmentAt")
                                        ?: doc.getTimestamp("scheduledDate")
                                ) {
                                    "Booking ${doc.id} is missing appointmentAt."
                                }

                                val businessId = doc.getString("businessId").orEmpty().trim()
                                var providerName = doc.getString("providerName").orEmpty().trim()
                                var categoryName = doc.getString("category").orEmpty().trim()
                                var imageUrl = doc.getString("imageUrl").orEmpty().trim()

                                if (businessId.isNotBlank() && (providerName.isBlank() || categoryName.isBlank())) {
                                    val businessDoc = db.collection("BusinessDetails")
                                        .document(businessId)
                                        .get()
                                        .await()
                                    if (businessDoc.exists()) {
                                        if (providerName.isBlank()) {
                                            providerName = businessDoc.getString("businessName").orEmpty().trim()
                                        }
                                        if (categoryName.isBlank()) {
                                            categoryName = businessDoc.getString("category").orEmpty().trim()
                                        }
                                        if (imageUrl.isBlank()) {
                                            imageUrl = businessDoc.getString("imageUrl").orEmpty().trim()
                                        }
                                    }
                                }

                                val rawStatus = doc.getString("bookingStatus")
                                    .orEmpty()
                                    .ifBlank { doc.getString("status").orEmpty() }

                                AppointmentRow(
                                    id = doc.id,
                                    provider = providerName.ifBlank { "Service Provider" },
                                    category = categoryName,
                                    time = date.toDate().time,
                                    status = rawStatus,
                                    imageUrl = imageUrl
                                )
                            }

                            _uiState.update {
                                it.copy(
                                    rows = bookings,
                                    error = null,
                                    isLoading = bookings.isEmpty() && snapshot.metadata.isFromCache
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (cause: Exception) {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    error = cause.localizedMessage ?: "Check the booking fields."
                                )
                            }
                        }
                    }
                }
            }
    }

    override fun onCleared() {
        listenerRegistration?.remove()
        super.onCleared()
    }
}