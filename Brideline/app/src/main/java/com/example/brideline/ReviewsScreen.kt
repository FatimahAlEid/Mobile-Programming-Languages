package com.example.brideline

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.brideline.ui.BridelineServicesBottomBar
import com.example.brideline.ui.ServicesNavTab
import java.util.Calendar
import java.util.Date

/*
 * Brideline — Reviews (Figma frame "Reviews")
 * ReviewsRoute owns the state through ReviewsViewModel; ReviewsScreen only draws it.
 * Data: BusinessDetails.businessName and the Rating documents of that business.
 */

@Composable
fun ReviewsRoute(
    businessId: String,
    onBackClick: () -> Unit,
    onTabSelected: (ServicesNavTab) -> Unit,
    viewModel: ReviewsViewModel = viewModel(key = "reviews_$businessId", factory = ReviewsViewModel.Factory(businessId)),
) {
    val state by viewModel.uiState.collectAsState()
    ReviewsScreen(
        state = state,
        onBackClick = onBackClick,
        onRetryClick = viewModel::load,
        onSortClick = viewModel::onSortClick,
        onTabSelected = onTabSelected,
    )
}

@Composable
fun ReviewsScreen(
    state: ReviewsUiState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onSortClick: () -> Unit,
    onTabSelected: (ServicesNavTab) -> Unit,
) {
    GroomTheme {
        Scaffold(
            containerColor = GroomCanvas,
            topBar = { GroomTopBar(stringResource(R.string.reviews_title), onBackClick) },
            // The team's Home / Services / Profile bar, as in the Figma frame.
            bottomBar = { BridelineServicesBottomBar(selectedTab = ServicesNavTab.Services, onTabSelected = onTabSelected) },
        ) { innerPadding ->
            val contentModifier = Modifier.padding(innerPadding)
            when {
                state.isLoading -> GroomLoading(contentModifier)
                state.failed -> GroomErrorState(
                    state.errorMessage.ifBlank { stringResource(R.string.reviews_error_failed) },
                    onRetryClick,
                    contentModifier,
                )
                else -> ReviewsList(state, onSortClick, contentModifier)
            }
        }
    }
}

@Composable
private fun ReviewsList(state: ReviewsUiState, onSortClick: () -> Unit, modifier: Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { RatingSummaryCard(state) }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.reviews_customer_reviews),
                    style = TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 20.sp, color = GroomPlum),
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                SortControl(
                    stringResource(if (state.mostRecentFirst) R.string.reviews_sort_recent else R.string.reviews_sort_highest),
                    onSortClick,
                )
            }
        }
        if (state.reviews.isEmpty()) {
            item {
                Text(
                    stringResource(R.string.reviews_empty),
                    Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    color = GroomGrey, textAlign = TextAlign.Center,
                )
            }
        } else {
            items(state.sorted, key = { it.id }) { ReviewCard(it) }
        }
    }
}

@Composable
private fun RatingSummaryCard(state: ReviewsUiState) {
    val summaryColor = Color(0xFFEDBEC8)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(summaryColor)
            .border(1.dp, summaryColor, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            val bigText = TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, fontSize = 23.sp, lineHeight = 28.sp, color = GroomPlum)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(state.providerName, style = bigText, modifier = Modifier.weight(1f).semantics { heading() })
                if (state.reviews.isNotEmpty()) {
                    Text(stringResource(R.string.reviews_average, state.average), style = bigText)
                }
            }
            Text(
                pluralStringResource(R.plurals.reviews_based_on, state.reviews.size, state.reviews.size),
                style = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, color = GroomGrey),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            for (stars in 5 downTo 1) {
                BreakdownRow(stars, state.share(stars), state.percent(stars))
            }
        }
    }
}

@Composable
private fun BreakdownRow(stars: Int, share: Float, percent: Int) {
    val description = stringResource(R.string.reviews_breakdown_description, stars, percent)
    Row(
        Modifier.fillMaxWidth().height(16.dp).clearAndSetSemantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.reviews_star_label, stars), style = TextStyle(fontSize = 12.sp, color = GroomPlum), modifier = Modifier.width(28.dp))
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(14.dp)).background(GroomChipBg)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(share).clip(RoundedCornerShape(14.dp)).background(GroomRose))
        }
        Text(
            stringResource(R.string.reviews_percent, percent),
            style = TextStyle(fontSize = 12.sp, color = GroomPlum, textAlign = TextAlign.End),
            modifier = Modifier.width(36.dp),
        )
    }
}

@Composable
private fun ReviewCard(review: ProviderReview) {
    val starsDescription = stringResource(R.string.reviews_stars_description, review.stars)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 116.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                review.reviewerName.ifBlank { stringResource(R.string.reviews_reviewer_fallback) },
                style = TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp, color = GroomPlum),
                modifier = Modifier.weight(1f),
            )
            Text(
                "★".repeat(review.stars) + "☆".repeat(5 - review.stars),
                style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = GroomRose),
                modifier = Modifier.semantics { contentDescription = starsDescription },
            )
        }
        if (review.text.isNotBlank()) {
            Text(
                stringResource(R.string.reviews_quote, review.text),
                style = TextStyle(fontSize = 14.sp, lineHeight = 22.sp, color = GroomGrey),
            )
        }
        review.date?.let {
            Text(groomDatePadded(it), style = TextStyle(fontSize = 13.sp, lineHeight = 16.sp, color = GroomGrey))
        }
    }
}

// ---------------- Previews (sample data only, never used by the app) ----------------
private fun previewDate(y: Int, m: Int, d: Int): Date = Calendar.getInstance().apply { set(y, m - 1, d, 18, 0, 0) }.time

private val previewState = ReviewsUiState(
    providerName = "Rose Land",
    isLoading = false,
    reviews = listOf(
        ProviderReview("r1", "Sara A.", 5, "Beautiful flowers and excellent service.", previewDate(2026, 9, 15)),
        ProviderReview("r2", "Noura M.", 5, "The arrangements were elegant and exactly what I wanted.", previewDate(2026, 9, 2)),
        ProviderReview("r3", "Layan H.", 4, "Lovely flowers and good communication.", previewDate(2026, 8, 20)),
    ),
)

@Composable
private fun ReviewsPreview(state: ReviewsUiState) {
    ReviewsScreen(state, onBackClick = {}, onRetryClick = {}, onSortClick = {}, onTabSelected = {})
}

@Preview(showBackground = true, name = "Reviews", widthDp = 402, heightDp = 874)
@Composable
private fun ReviewsScreenPreview() = ReviewsPreview(previewState)

@Preview(showBackground = true, name = "Reviews – none yet", widthDp = 402, heightDp = 874)
@Composable
private fun ReviewsEmptyPreview() = ReviewsPreview(previewState.copy(reviews = emptyList()))
