package com.example.brideline

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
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
import java.util.Calendar
import java.util.Date

/*
 * Brideline — Payment History (Figma frame "Groom -Payment History")
 * PaymentHistoryRoute owns the state through PaymentHistoryViewModel; PaymentHistoryScreen only draws it.
 * Data: payments of every booking in the groom's wedding, with the provider name and category.
 * Tapping a payment card opens the Reviews of that provider.
 */

@Composable
fun PaymentHistoryRoute(
    onBackClick: () -> Unit,
    onPaymentClick: (businessId: String) -> Unit,
    onTabSelected: (BridelineTab) -> Unit,
    viewModel: PaymentHistoryViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    PaymentHistoryScreen(
        state = state,
        onBackClick = onBackClick,
        onRetryClick = viewModel::load,
        onQueryChange = viewModel::onQueryChange,
        onFilterChange = viewModel::onFilterChange,
        onSortClick = viewModel::onSortClick,
        onPaymentClick = onPaymentClick,
        onTabSelected = onTabSelected,
        onFilterIconClick = viewModel::onFilterIconClick,
        onFilterSheetDismiss = viewModel::onFilterSheetDismiss,
        onSortChange = viewModel::onSortChange,
    )
}

@Composable
fun PaymentHistoryScreen(
    state: PaymentHistoryUiState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onQueryChange: (String) -> Unit,
    onFilterChange: (PaymentFilter) -> Unit,
    onSortClick: () -> Unit,
    onPaymentClick: (businessId: String) -> Unit,
    onTabSelected: (BridelineTab) -> Unit,
    onFilterIconClick: () -> Unit = {},
    onFilterSheetDismiss: () -> Unit = {},
    onSortChange: (newestFirst: Boolean) -> Unit = {},
) {
    GroomTheme {
        Scaffold(
            containerColor = GroomCanvas,
            topBar = { GroomTopBar(stringResource(R.string.history_title), onBackClick) },
            // The team's groom bottom bar; the Figma frame highlights no tab here.
            bottomBar = { BridelineBottomBar(selectedTab = BridelineTab.Home, onTabSelected = onTabSelected) },
        ) { innerPadding ->
            val contentModifier = Modifier.padding(innerPadding)
            when {
                state.isLoading -> GroomLoading(contentModifier)
                state.error != null -> GroomErrorState(GroomErrorMessage(state.error, state.errorMessage), onRetryClick, contentModifier)
                else -> PaymentHistoryList(state, onQueryChange, onFilterChange, onSortClick, onPaymentClick, onFilterIconClick, contentModifier)
            }
        }
        if (state.showFilterSheet) {
            FilterSortSheet(
                filter = state.filter,
                newestFirst = state.newestFirst,
                onFilterChange = onFilterChange,
                onSortChange = onSortChange,
                onDismiss = onFilterSheetDismiss,
            )
        }
    }
}

@Composable
private fun PaymentHistoryList(
    state: PaymentHistoryUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (PaymentFilter) -> Unit,
    onSortClick: () -> Unit,
    onPaymentClick: (String) -> Unit,
    onFilterIconClick: () -> Unit,
    modifier: Modifier,
) {
    val shown = state.shown
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { SearchField(state.query, onQueryChange, onFilterIconClick) }
        item {
            Text(
                stringResource(R.string.history_filter_label),
                style = TextStyle(color = GroomPlum, fontSize = 13.sp, lineHeight = 17.sp),
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentFilter.entries.forEach { filter ->
                    FilterChip(stringResource(filter.labelRes()), state.filter == filter) { onFilterChange(filter) }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.history_title),
                    style = TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp, color = GroomPlum),
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
                SortControl(
                    stringResource(if (state.newestFirst) R.string.history_sort_newest else R.string.history_sort_oldest),
                    onSortClick,
                )
            }
        }
        if (shown.isEmpty()) {
            item {
                Text(
                    stringResource(if (state.payments.isEmpty()) R.string.history_empty else R.string.history_no_match),
                    Modifier.fillMaxWidth().padding(vertical = 32.dp),
                    color = GroomGrey, textAlign = TextAlign.Center,
                )
            }
        } else {
            items(shown, key = { it.id }) { payment -> PaymentCard(payment, onPaymentClick) }
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onFilterIconClick: () -> Unit) {
    val hint = stringResource(R.string.history_search_hint)
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(GroomPinkCard, RoundedCornerShape(12.dp))
            .border(1.dp, GroomChipBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(painterResource(R.drawable.ic_groom_search), contentDescription = null, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(hint, style = TextStyle(color = GroomPlum, fontSize = 14.sp), modifier = Modifier.clearAndSetSemantics { })
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = GroomPlum, fontSize = 14.sp),
                cursorBrush = SolidColor(GroomRose),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
        // Filter button from the design: opens the "Filter & sort" sheet.
        Image(
            painter = painterResource(R.drawable.ic_groom_filter),
            contentDescription = stringResource(R.string.history_filter_open),
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClick = onFilterIconClick),
        )
    }
}

/** Bottom sheet opened by the filter icon: status and sort, the same choices as the chips and sort control. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterSortSheet(
    filter: PaymentFilter,
    newestFirst: Boolean,
    onFilterChange: (PaymentFilter) -> Unit,
    onSortChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = GroomCanvas) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val headingStyle = TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, color = GroomPlum)
            Text(
                stringResource(R.string.history_filter_sheet_title),
                style = headingStyle.copy(fontSize = 21.sp),
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.history_filter_label), style = headingStyle.copy(fontSize = 16.sp))
            Column(Modifier.selectableGroup()) {
                PaymentFilter.entries.forEach { option ->
                    SheetOption(stringResource(option.labelRes()), selected = filter == option) { onFilterChange(option) }
                }
            }
            Text(stringResource(R.string.history_sort_label), style = headingStyle.copy(fontSize = 16.sp))
            Column(Modifier.selectableGroup()) {
                SheetOption(stringResource(R.string.history_sort_newest_option), selected = newestFirst) { onSortChange(true) }
                SheetOption(stringResource(R.string.history_sort_oldest_option), selected = !newestFirst) { onSortChange(false) }
            }
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GroomRose),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text(stringResource(R.string.history_filter_done), fontFamily = GroomFont, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SheetOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = GroomRose, unselectedColor = GroomChipText),
        )
        Text(label, style = TextStyle(fontSize = 16.sp, color = GroomPlum), modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) GroomRose else GroomChipBg)
            .border(1.dp, if (selected) GroomRose else GroomChipBorder, RoundedCornerShape(20.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = if (selected) {
                TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = Color.White)
            } else {
                TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, color = GroomChipText)
            },
        )
    }
}

@Composable
internal fun SortControl(label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = TextStyle(color = GroomGrey, fontSize = 11.sp))
        Image(painterResource(R.drawable.ic_groom_chevron_down), contentDescription = null, modifier = Modifier.size(12.dp))
    }
}

@Composable
private fun PaymentCard(payment: WeddingPayment, onPaymentClick: (String) -> Unit) {
    // Figma: the provider (or payment title) on top, the service underneath.
    val heading = payment.providerName.ifBlank { payment.title }.ifBlank { stringResource(R.string.history_provider_fallback) }
    val subtitle = payment.serviceName.ifBlank { payment.category }.ifBlank { payment.title }
    val badge = payment.badge()
    val canOpenReviews = payment.businessId.isNotBlank()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color.White),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .then(
                if (canOpenReviews) {
                    Modifier.clickable(
                        onClickLabel = stringResource(R.string.history_open_reviews),
                        role = Role.Button,
                    ) { onPaymentClick(payment.businessId) }
                } else Modifier
            ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        heading,
                        style = TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 20.sp, color = GroomPlum),
                    )
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = GroomPlum))
                    }
                }
                StatusBadge(badge)
            }
            val date = payment.displayDate
            InfoRow(
                R.drawable.ic_groom_calendar,
                if (date == null) stringResource(R.string.history_no_date) else stringResource(R.string.history_date, groomDatePadded(date)),
            )
            InfoRow(R.drawable.ic_groom_credit_card, stringResource(R.string.history_amount, groomAmount(payment.amount)))
        }
    }
}

/** Badge colours from the Figma frame (Paid, Unpaid) and the style guide's warning colour (Pending). */
private data class Badge(val labelRes: Int, val text: Color, val background: Color, @DrawableRes val dot: Int?)

private fun WeddingPayment.badge(): Badge = when {
    bookingCancelled -> Badge(R.string.history_status_canceled, Color(0xFF8F3448), Color(0xFFF8E2E7), R.drawable.ic_groom_dot_unpaid)
    status == PaymentStatus.PAID -> Badge(R.string.history_status_paid, Color(0xFF4A7056), Color(0xFFEAF3EC), R.drawable.ic_groom_dot_paid)
    status == PaymentStatus.PENDING -> Badge(R.string.history_status_pending, Color(0xFF8A6A2F), Color(0xFFF7EFE0), null)
    else -> Badge(R.string.history_status_unpaid, Color(0xFF8F3448), Color(0xFFF3C1CB), R.drawable.ic_groom_dot_unpaid)
}

@Composable
private fun StatusBadge(badge: Badge) {
    Row(
        Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(badge.background)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (badge.dot != null) {
            Image(painterResource(badge.dot), contentDescription = null, modifier = Modifier.size(4.dp))
        } else {
            Box(Modifier.size(4.dp).clip(CircleShape).background(badge.text))
        }
        Text(stringResource(badge.labelRes), style = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, color = badge.text))
    }
}

@Composable
private fun InfoRow(@DrawableRes icon: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).background(GroomPinkCard),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(14.dp))
        }
        Text(text, style = TextStyle(fontFamily = GroomFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = GroomPlum))
    }
}

private fun PaymentFilter.labelRes(): Int = when (this) {
    PaymentFilter.ALL -> R.string.history_filter_all
    PaymentFilter.COMPLETED -> R.string.history_filter_completed
    PaymentFilter.CANCELED -> R.string.history_filter_canceled
}

// ---------------- Previews (sample data only, never used by the app) ----------------
private fun previewDate(y: Int, m: Int, d: Int): Date = Calendar.getInstance().apply { set(y, m - 1, d, 18, 0, 0) }.time

private val previewPayments = listOf(
    WeddingPayment("p1", "b1", "Venue Deposit", "Wedding Venue", "", 13000.0, PaymentStatus.PAID, false, null, previewDate(2026, 10, 5)),
    WeddingPayment("p2", "b2", "Lulu Al-Otaibi", "Makeup Artist", "", 300.0, PaymentStatus.PAID, false, null, previewDate(2026, 9, 20)),
    WeddingPayment("p3", "b3", "Rose Land", "Bridal Flowers", "", 200.0, PaymentStatus.UNPAID, false, previewDate(2026, 9, 15), null),
)

@Composable
private fun PaymentHistoryPreview(state: PaymentHistoryUiState) {
    PaymentHistoryScreen(
        state, onBackClick = {}, onRetryClick = {}, onQueryChange = {}, onFilterChange = {},
        onSortClick = {}, onPaymentClick = {}, onTabSelected = {},
    )
}

@Preview(showBackground = true, name = "Payment History", widthDp = 402, heightDp = 874)
@Composable
private fun PaymentHistoryScreenPreview() = PaymentHistoryPreview(PaymentHistoryUiState(isLoading = false, payments = previewPayments))

@Preview(showBackground = true, name = "Payment History – empty", widthDp = 402, heightDp = 874)
@Composable
private fun PaymentHistoryEmptyPreview() = PaymentHistoryPreview(PaymentHistoryUiState(isLoading = false))
