package com.example.brideline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The three chips in the Figma frame: All, Completed, Canceled. */
enum class PaymentFilter { ALL, COMPLETED, CANCELED }

data class PaymentHistoryUiState(
    val isLoading: Boolean = true,
    val error: GroomLoadError? = null,
    /** Message from the team's ErrorHandler (no internet, permission...); empty = use the default text. */
    val errorMessage: String = "",
    val payments: List<WeddingPayment> = emptyList(),
    val query: String = "",
    val filter: PaymentFilter = PaymentFilter.ALL,
    val newestFirst: Boolean = true,
    /** The "Filter & sort" sheet opened from the filter icon in the search bar. */
    val showFilterSheet: Boolean = false,
) {
    /** Payments after the search, the chip filter and the sort. Undated payments go last. */
    val shown: List<WeddingPayment>
        get() {
            val q = query.trim()
            val matching = payments
                .filter { matchesFilter(it, filter) }
                .filter {
                    q.isEmpty() ||
                        it.providerName.contains(q, ignoreCase = true) ||
                        it.title.contains(q, ignoreCase = true) ||
                        it.category.contains(q, ignoreCase = true) ||
                        it.serviceName.contains(q, ignoreCase = true)
                }
            val (dated, undated) = matching.partition { it.displayDate != null }
            val sorted = if (newestFirst) dated.sortedByDescending { it.displayDate }
            else dated.sortedBy { it.displayDate }
            return sorted + undated
        }

    companion object {
        /** Completed = paid; Canceled = the payment's booking was cancelled. */
        fun matchesFilter(payment: WeddingPayment, filter: PaymentFilter): Boolean = when (filter) {
            PaymentFilter.ALL -> true
            PaymentFilter.COMPLETED -> payment.status == PaymentStatus.PAID
            PaymentFilter.CANCELED -> payment.bookingCancelled
        }
    }
}

class PaymentHistoryViewModel(
    private val repository: GroomRepository = GroomRepository(),
    private val currentUid: () -> String? = { FirebaseAuth.getInstance().currentUser?.uid },
) : ViewModel() {

    private val _uiState = MutableStateFlow(PaymentHistoryUiState())
    val uiState: StateFlow<PaymentHistoryUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** Also called by the Retry button. Keeps the search, filter and sort. */
    fun load() {
        val uid = currentUid()
        if (uid == null) {
            _uiState.update { it.copy(isLoading = false, error = GroomLoadError.NOT_SIGNED_IN) }
            return
        }
        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            try {
                val weddingId = repository.findWeddingId(uid)
                val payments = repository.loadPayments(weddingId)
                _uiState.update { it.copy(isLoading = false, payments = payments) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: WeddingNotLinkedException) {
                _uiState.update { it.copy(isLoading = false, error = GroomLoadError.NOT_LINKED) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, error = GroomLoadError.FAILED, errorMessage = ErrorHandler.getMessage(e, ""))
                }
            }
        }
    }

    fun onQueryChange(query: String) = _uiState.update { it.copy(query = query) }

    fun onFilterChange(filter: PaymentFilter) = _uiState.update { it.copy(filter = filter) }

    fun onSortClick() = _uiState.update { it.copy(newestFirst = !it.newestFirst) }

    fun onSortChange(newestFirst: Boolean) = _uiState.update { it.copy(newestFirst = newestFirst) }

    fun onFilterIconClick() = _uiState.update { it.copy(showFilterSheet = true) }

    fun onFilterSheetDismiss() = _uiState.update { it.copy(showFilterSheet = false) }
}
