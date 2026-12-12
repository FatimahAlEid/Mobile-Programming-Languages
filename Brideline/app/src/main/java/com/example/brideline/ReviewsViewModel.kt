package com.example.brideline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ReviewsUiState(
    val providerName: String = "",
    val isLoading: Boolean = true,
    val failed: Boolean = false,
    /** Message from the team's ErrorHandler (no internet, permission...); empty = use the default text. */
    val errorMessage: String = "",
    val reviews: List<ProviderReview> = emptyList(),
    /** True = most recent first, false = highest rated first. */
    val mostRecentFirst: Boolean = true,
) {
    val average: Double get() = if (reviews.isEmpty()) 0.0 else reviews.map { it.stars }.average()

    /** Share of reviews (0..1) that gave this many stars. */
    fun share(stars: Int): Float =
        if (reviews.isEmpty()) 0f else reviews.count { it.stars == stars }.toFloat() / reviews.size

    /** Share as a whole percentage, as shown next to each bar ("85%"). */
    fun percent(stars: Int): Int = (share(stars) * 100).roundToInt()

    val sorted: List<ProviderReview>
        get() = if (mostRecentFirst) {
            reviews.sortedByDescending { it.date?.time ?: Long.MIN_VALUE }
        } else {
            reviews.sortedWith(
                compareByDescending<ProviderReview> { it.stars }
                    .thenByDescending { it.date?.time ?: Long.MIN_VALUE }
            )
        }
}

class ReviewsViewModel(
    private val businessId: String,
    private val repository: GroomRepository = GroomRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReviewsUiState())
    val uiState: StateFlow<ReviewsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    /** Also called by the Retry button. */
    fun load() {
        _uiState.update { it.copy(isLoading = true, failed = false) }
        viewModelScope.launch {
            try {
                val name = async { repository.loadBusinessName(businessId) }
                val reviews = async { repository.loadReviews(businessId) }
                _uiState.update {
                    it.copy(isLoading = false, providerName = name.await(), reviews = reviews.await())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, failed = true, errorMessage = ErrorHandler.getMessage(e, "")) }
            }
        }
    }

    fun onSortClick() = _uiState.update { it.copy(mostRecentFirst = !it.mostRecentFirst) }

    /** The business id comes from the navigation route, so the ViewModel needs a factory. */
    class Factory(private val businessId: String) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = ReviewsViewModel(businessId) as T
    }
}
