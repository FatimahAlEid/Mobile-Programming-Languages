package com.example.brideline

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Brideline — data layer for Groom Home, Payment History and Reviews (read only).
 *
 * It reads the same Firestore collections the rest of the team writes to:
 *   User/{uid}                fullName
 *   Wedding/{weddingId}       groomId, brideId, weddingDate, totalBudget
 *   Budget/{groomUid}         totalBudget (saved at groom sign-up)
 *   Booking                   weddingId, businessId, serviceId, providerName?, category?, bookingStatus / status
 *   BusinessDetails/{id}      businessName, category
 *   Service/{id}              serviceName
 *   Payment                   bookingId, title, amount, status, paidAt, dueDate, createdAt
 *   Rating                    businessId, stars, review, reviewDate, reviewerId
 */

/** Payment.status: "paid" or "verified", "pending", or "unpaid" / "upcoming". */
enum class PaymentStatus { PAID, PENDING, UNPAID }

/** One payment joined with its booking and the provider of that booking. */
data class WeddingPayment(
    val id: String,
    val businessId: String,
    val providerName: String,
    val category: String,
    val title: String,
    val amount: Double,
    val status: PaymentStatus,
    /** The booking of this payment was cancelled (Booking.bookingStatus). */
    val bookingCancelled: Boolean,
    val dueDate: Date?,
    val paidDate: Date?,
    /** Service.serviceName of the booking (Team03_M3A_Database: Payment History). */
    val serviceName: String = "",
) {
    /** Date shown in Payment History: when it was paid, otherwise when it is due. */
    val displayDate: Date? get() = paidDate ?: dueDate
}

data class ProviderReview(
    val id: String,
    val reviewerName: String,
    val stars: Int,
    val text: String,
    val date: Date?,
)

/** Thrown when the signed-in groom is not linked to a wedding yet. */
class WeddingNotLinkedException : Exception()

class GroomRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(),
) {

    /** The wedding whose groomId is this user. */
    suspend fun findWeddingId(groomUid: String): String {
        val result = db.collection("Wedding")
            .whereEqualTo("groomId", groomUid)
            .limit(1)
            .get()
            .await()
        return result.documents.firstOrNull()?.id ?: throw WeddingNotLinkedException()
    }

    suspend fun loadFirstName(uid: String): String =
        db.collection("User").document(uid).get().await()
            .getString("fullName").orEmpty().trim().substringBefore(' ')

    /**
     * Same rule as BudgetRepository.observeTotalBudget: Wedding.totalBudget first
     * (saved by the budget editor), otherwise the total saved at groom sign-up.
     */
    suspend fun loadTotalBudget(weddingId: String, groomUid: String): Double {
        val wedding = db.collection("Wedding").document(weddingId).get().await()
        wedding.get("totalBudget").asAmountOrNull()?.let { return it }

        // Same check as BudgetRepository: the signup budget must belong to this wedding.
        val weddingCode = wedding.getString("weddingCode").orEmpty()
        if (weddingCode.isBlank()) return 0.0
        val budget = db.collection("Budget").document(groomUid).get().await()
        if (!budget.exists() ||
            budget.getString("groomId") != groomUid ||
            budget.getString("weddingCode") != weddingCode
        ) {
            return 0.0
        }
        return budget.get("totalBudget").asAmountOrNull() ?: 0.0
    }

    suspend fun loadWeddingDate(weddingId: String): Date? =
        db.collection("Wedding").document(weddingId).get().await()
            .get("weddingDate").asDate()

    /** Every payment of every booking in this wedding. */
    suspend fun loadPayments(weddingId: String): List<WeddingPayment> {
        val bookings = db.collection("Booking")
            .whereEqualTo("weddingId", weddingId)
            .get()
            .await()
            .documents
            .associateBy { it.id }
        if (bookings.isEmpty()) return emptyList()

        val businesses = loadBusinesses(bookings.values.mapNotNull { it.getString("businessId") })
        val serviceNames = loadServiceNames(bookings.values.toList())

        val payments = mutableListOf<WeddingPayment>()
        // Firestore allows at most 30 values in one whereIn query.
        for (bookingIds in bookings.keys.chunked(30)) {
            val docs = db.collection("Payment")
                .whereIn("bookingId", bookingIds)
                .get()
                .await()
                .documents
            for (doc in docs) {
                val booking = bookings[doc.getString("bookingId")] ?: continue
                val business = businesses[booking.getString("businessId").orEmpty()]
                payments += doc.toPayment(booking, business, serviceNames[booking.id].orEmpty())
            }
        }
        return payments
    }

    suspend fun loadBusinessName(businessId: String): String =
        db.collection("BusinessDetails").document(businessId).get().await()
            .getString("businessName").orEmpty().trim()

    /** Ratings of one provider, with each reviewer's short name ("Sara A."). */
    suspend fun loadReviews(businessId: String): List<ProviderReview> {
        val docs = db.collection("Rating")
            .whereEqualTo("businessId", businessId)
            .get()
            .await()
            .documents
        if (docs.isEmpty()) return emptyList()

        val names = loadUserNames(docs.mapNotNull { it.getString("reviewerId") })

        return docs.map { doc ->
            ProviderReview(
                id = doc.id,
                reviewerName = shortName(names[doc.getString("reviewerId")].orEmpty()),
                stars = (doc.get("stars") as? Number)?.toInt()?.coerceIn(0, 5) ?: 0,
                text = doc.getString("review").orEmpty().trim(),
                date = doc.get("reviewDate").asDate(),
            )
        }.filter { it.stars > 0 }
    }

    /** businessId -> BusinessDetails document */
    private suspend fun loadBusinesses(ids: List<String>): Map<String, DocumentSnapshot> {
        val result = mutableMapOf<String, DocumentSnapshot>()
        for (chunk in ids.filter { it.isNotBlank() }.distinct().chunked(30)) {
            db.collection("BusinessDetails").whereIn(FieldPath.documentId(), chunk).get().await()
                .documents.forEach { result[it.id] = it }
        }
        return result
    }

    /**
     * bookingId -> service name, read the same way as AppointmentDetailsViewModel:
     * Booking.serviceName or Booking.service first, otherwise Service/{serviceId}.serviceName.
     */
    private suspend fun loadServiceNames(bookings: List<DocumentSnapshot>): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val needLookup = mutableMapOf<String, String>() // bookingId -> serviceId
        for (booking in bookings) {
            val name = (booking.get("serviceName") as? String).orEmpty().trim()
                .ifBlank { (booking.get("service") as? String).orEmpty().trim() }
            if (name.isNotBlank()) {
                result[booking.id] = name
            } else {
                val serviceId = (booking.get("serviceId") as? String).orEmpty().trim()
                if (serviceId.isNotBlank()) needLookup[booking.id] = serviceId
            }
        }
        val names = mutableMapOf<String, String>() // serviceId -> serviceName
        for (chunk in needLookup.values.distinct().chunked(30)) {
            db.collection("Service").whereIn(FieldPath.documentId(), chunk).get().await()
                .documents.forEach { names[it.id] = (it.get("serviceName") as? String).orEmpty().trim() }
        }
        needLookup.forEach { (bookingId, serviceId) -> names[serviceId]?.let { result[bookingId] = it } }
        return result
    }

    /** uid -> fullName */
    private suspend fun loadUserNames(uids: Collection<String>): Map<String, String> {
        val result = mutableMapOf<String, String>()
        for (chunk in uids.filter { it.isNotBlank() }.distinct().chunked(30)) {
            db.collection("User").whereIn(FieldPath.documentId(), chunk).get().await()
                .documents.forEach { doc -> result[doc.id] = doc.getString("fullName").orEmpty() }
        }
        return result
    }

    private fun DocumentSnapshot.toPayment(
        booking: DocumentSnapshot,
        business: DocumentSnapshot?,
        serviceName: String,
    ): WeddingPayment {
        val bookingStatus = booking.getString("bookingStatus").orEmpty()
            .ifBlank { booking.getString("status").orEmpty() }
        return WeddingPayment(
            id = id,
            businessId = booking.getString("businessId").orEmpty(),
            // BusinessDetails first, then the copy on the booking (same order as BookedAppointmentsViewModel).
            providerName = (business?.get("businessName") as? String).orEmpty().trim()
                .ifBlank { (booking.get("providerName") as? String).orEmpty().trim() },
            category = (business?.get("category") as? String).orEmpty().trim()
                .ifBlank { (booking.get("category") as? String).orEmpty().trim() },
            title = getString("title").orEmpty().trim(),
            amount = get("amount").asAmountOrNull() ?: 0.0,
            // Payment.paymentStatus first, then Payment.status (same order as AppointmentDetailsViewModel).
            status = parseStatus(
                (get("paymentStatus") as? String).orEmpty().trim()
                    .ifBlank { (get("status") as? String).orEmpty() }
            ),
            bookingCancelled = isCancelled(bookingStatus),
            dueDate = get("dueDate").asDate(),
            paidDate = get("paidAt").asDate(),
            serviceName = serviceName,
        )
    }

    companion object {
        fun parseStatus(raw: String?): PaymentStatus = when (raw.orEmpty().trim().lowercase(Locale.ROOT)) {
            "paid", "verified" -> PaymentStatus.PAID
            "pending" -> PaymentStatus.PENDING
            else -> PaymentStatus.UNPAID
        }

        fun isCancelled(raw: String?): Boolean =
            raw.orEmpty().trim().lowercase(Locale.ROOT) in setOf("cancelled", "canceled")

        /** "Sara Ahmed Ali" -> "Sara A."; an empty name stays empty so the screen can show a fallback. */
        fun shortName(fullName: String): String {
            val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            return when (parts.size) {
                0 -> ""
                1 -> parts[0]
                else -> "${parts[0]} ${parts[1].first().uppercaseChar()}."
            }
        }
    }
}

/** Amounts may be stored as numbers or as text ("15000" or "15,000"). */
private fun Any?.asAmountOrNull(): Double? = when (this) {
    is Number -> this.toDouble()
    is String -> this.replace(",", "").trim().toDoubleOrNull()
    else -> null
}?.takeIf { it.isFinite() && it >= 0.0 }

/** Dates may be stored as a Timestamp, a Date, millis, or "dd/MM/yyyy" text. */
private fun Any?.asDate(): Date? = when (this) {
    is Timestamp -> this.toDate()
    is Date -> this
    is Long -> Date(this)
    is String -> runCatching {
        SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH).apply { isLenient = false }.parse(this.trim())
    }.getOrNull()
    else -> null
}
