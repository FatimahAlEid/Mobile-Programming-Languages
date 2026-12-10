package com.example.brideline

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Blob
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.core.content.FileProvider
import java.io.File
import java.io.ByteArrayOutputStream
import com.google.firebase.firestore.ListenerRegistration
import java.math.BigDecimal
import java.util.Locale

data class UnpaidPaymentUi(val id: String, val title: String, val amount: Double)

class BudgetRepository {
    private val db = FirebaseFirestore.getInstance()

    fun observeTotalBudget(
        weddingId: String,
        onResult: (Double) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration {
        var signupBudgetListener: ListenerRegistration? = null
        var active = true

        fun amountOf(value: Any?): Double? {
            val amount = when (value) {
                is Number -> value.toDouble()
                is String -> value.trim().toDoubleOrNull()
                else -> null
            }
            return amount?.takeIf { it.isFinite() && it >= 0.0 }
        }

        val weddingListener = db.collection("Wedding")
            .document(weddingId)
            .addSnapshotListener { snapshot, error ->
                if (!active) return@addSnapshotListener
                signupBudgetListener?.remove()
                signupBudgetListener = null
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    onError(IllegalStateException("Wedding not found"))
                    return@addSnapshotListener
                }

                // Prefer the current total saved by the budget editor.
                val savedTotal = amountOf(snapshot.get("totalBudget"))
                if (savedTotal != null) {
                    onResult(savedTotal)
                    return@addSnapshotListener
                }

                // Existing groom signup stores its initial total under Budget/{groomId}.
                val groomId = snapshot.getString("groomId").orEmpty()
                val weddingCode = snapshot.getString("weddingCode").orEmpty()
                if (groomId.isBlank() || weddingCode.isBlank()) {
                    onResult(0.0)
                    return@addSnapshotListener
                }
                signupBudgetListener = db.collection("Budget").document(groomId)
                    .addSnapshotListener signup@{ budget, budgetError ->
                        if (!active) return@signup
                        if (budgetError != null) {
                            onError(budgetError)
                            return@signup
                        }
                        if (budget == null || !budget.exists() ||
                            budget.getString("groomId") != groomId ||
                            budget.getString("weddingCode") != weddingCode
                        ) {
                            onResult(0.0)
                            return@signup
                        }
                        onResult(amountOf(budget.get("totalBudget")) ?: 0.0)
                    }
            }
        return ListenerRegistration {
            active = false
            weddingListener.remove()
            signupBudgetListener?.remove()
        }
    }

    fun observeCategories(
        weddingId: String,
        onResult: (List<BudgetCategoryUi>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection("Budget")
        .whereEqualTo("weddingId", weddingId)
        .addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            onResult(snapshot?.documents?.map { document ->
                BudgetCategoryUi(
                    id = document.id,
                    category = document.getString("category") ?: "",
                    allocatedAmount = document.getDouble("allocatedAmount") ?: 0.0,
                    spentAmount = document.getDouble("spentAmount") ?: 0.0
                )
            } ?: emptyList())
        }

    fun calculateTotalSpent(categories: List<BudgetCategoryUi>): Double =
        categories.sumOf { it.spentAmount }

    fun calculateRemaining(totalBudget: Double, spentAmount: Double): Double =
        totalBudget - spentAmount

    fun calculateUsedPercentage(totalBudget: Double, spentAmount: Double): Double =
        if (totalBudget > 0.0) spentAmount / totalBudget * 100 else 0.0

    fun updateTotalBudget(
        weddingId: String,
        totalBudget: Double,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (!totalBudget.isFinite() || totalBudget < 0.0) {
            onError(IllegalArgumentException("Invalid total budget"))
            return
        }
        db.collection("Wedding").document(weddingId)
            .update("totalBudget", totalBudget)
            .addOnSuccessListener { onSuccess() }
            .addOnFailureListener { onError(it) }
    }

    fun saveBudget(
        weddingId: String,
        totalBudget: Double,
        categories: List<BudgetCategoryUi>,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (!totalBudget.isFinite() || totalBudget < 0.0 ||
            categories.any { !it.allocatedAmount.isFinite() || it.allocatedAmount < 0.0 }
        ) {
            onError(IllegalArgumentException("Invalid budget amount"))
            return
        }
        val totalAllocated = categories.fold(BigDecimal.ZERO) { sum, category ->
            sum + BigDecimal.valueOf(category.allocatedAmount)
        }
        if (totalAllocated > BigDecimal.valueOf(totalBudget)) {
            onError(IllegalArgumentException("Budget exceeded"))
            return
        }

        val weddingRef = db.collection("Wedding").document(weddingId)
        // Discover existing IDs, including any that do not follow the demo naming pattern.
        db.collection("Budget").whereEqualTo("weddingId", weddingId).get()
            .addOnSuccessListener { snapshot ->
                val existing = snapshot.documents.groupBy {
                    it.getString("category")?.trim()?.lowercase(Locale.ROOT).orEmpty()
                }
                if (existing.values.any { it.size > 1 }) {
                    onError(IllegalStateException("Duplicate budget categories"))
                    return@addOnSuccessListener
                }
                val entries = categories.map { category ->
                    val nameKey = category.category.trim().lowercase(Locale.ROOT)
                    val key = nameKey.replace(Regex("\\s+"), "_")
                    val ref = existing[nameKey]?.firstOrNull()?.reference
                        ?: db.collection("Budget").document("${weddingId}_${key}")
                    category to ref
                }
                db.runTransaction { transaction ->
                    val wedding = transaction.get(weddingRef)
                    check(wedding.exists()) { "Wedding not found" }
                    val current = entries.map { (_, ref) -> transaction.get(ref) }
                    // All reads precede writes; spentAmount is preserved for existing records.
                    transaction.update(weddingRef, "totalBudget", totalBudget)
                    entries.forEachIndexed { index, (category, ref) ->
                        val doc = current[index]
                        if (doc.exists()) {
                            check(doc.getString("weddingId") == weddingId) { "Budget belongs to another wedding" }
                            check(doc.getString("category")?.trim()?.equals(category.category.trim(), ignoreCase = true) == true) { "Budget category mismatch" }
                            transaction.update(ref, "allocatedAmount", category.allocatedAmount)
                        } else {
                            transaction.set(ref, mapOf(
                                "weddingId" to weddingId,
                                "category" to category.category,
                                "allocatedAmount" to category.allocatedAmount,
                                "spentAmount" to 0.0
                            ))
                        }
                    }
                    Unit
                }.addOnSuccessListener { onSuccess() }
                    .addOnFailureListener { onError(it) }
            }
            .addOnFailureListener { onError(it) }
    }

    fun observeBookingPayments(
        bookingId: String,
        onResult: (Double) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = db.collection("Payment")
        .whereEqualTo("bookingId", bookingId)
        .addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            onResult(snapshot?.documents?.filter {
                it.getString("status") == "paid"
            }?.sumOf { it.getDouble("amount") ?: 0.0 } ?: 0.0)
        }
    // Category Details: read wedding bookings, linked businesses and payments.
    fun bookingsForWedding(weddingId: String): Query =
        db.collection("Booking").whereEqualTo("weddingId", weddingId)

    fun businessDocument(businessId: String): DocumentReference =
        db.collection("BusinessDetails").document(businessId)

    fun paymentsForBooking(bookingId: String): Query =
        db.collection("Payment").whereEqualTo("bookingId", bookingId)

    // Receipts are stored separately from Payment documents.
    fun resolvePaymentProof(
        context: Context,
        bookingId: String,
        paymentId: String,
        proof: String,
        onResult: (String) -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (proof.startsWith("https://", ignoreCase = true)) {
            onResult(proof)
            return
        }
        if (proof != "firestore:$paymentId") {
            onError(IllegalStateException("Old receipt unavailable. A Firestore receipt is required."))
            return
        }
        db.collection("PaymentProof").document(paymentId).get()
            .addOnSuccessListener { doc ->
                try {
                    check(doc.exists() && doc.getString("bookingId") == bookingId) {
                        "Receipt not found for this booking"
                    }
                    val bytes = doc.getBlob("fileBytes")?.toBytes() ?: error("Receipt is empty")
                    check(bytes.isNotEmpty() && bytes.size <= MAX_PROOF_BYTES) { "Invalid receipt size" }
                    val extension = when (doc.getString("mimeType")) {
                        "application/pdf" -> ".pdf"
                        "image/jpeg" -> ".jpg"
                        "image/png" -> ".png"
                        else -> error("Unsupported receipt type")
                    }
                    val folder = File(context.cacheDir, "payment_proofs")
                    folder.mkdirs()
                    val file = File.createTempFile("receipt_", extension, folder)
                    file.writeBytes(bytes)
                    val uri = FileProvider.getUriForFile(
                        context, "${context.packageName}.budgetproofs", file
                    )
                    onResult(uri.toString())
                } catch (error: Exception) {
                    onError(error)
                }
            }
            .addOnFailureListener { onError(it) }
    }

    private companion object {
        const val MAX_PROOF_BYTES = 900 * 1024
    }

    fun observeUnpaidPayments(
        bookingId: String,
        onResult: (List<UnpaidPaymentUi>) -> Unit,
        onError: (Exception) -> Unit
    ): ListenerRegistration = paymentsForBooking(bookingId)
        .addSnapshotListener { snapshot, error ->
            if (error != null) {
                onError(error)
                return@addSnapshotListener
            }
            onResult(snapshot?.documents.orEmpty().mapNotNull { doc ->
                val status = doc.getString("status")?.trim()?.lowercase(Locale.ROOT)
                val amount = doc.getDouble("amount") ?: return@mapNotNull null
                if (status !in setOf("unpaid", "pending", "upcoming") ||
                    !amount.isFinite() || amount <= 0.0) return@mapNotNull null
                UnpaidPaymentUi(doc.id, doc.getString("title")?.takeIf { it.isNotBlank() }
                    ?: "Payment - SAR $amount", amount)
            })
        }

    fun savePayment(
        context: Context,
        bookingId: String,
        paymentId: String,
        amount: Double,
        method: String,
        proof: android.net.Uri,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        if (!amount.isFinite() || amount <= 0 || method !in setOf("Apple Pay", "Bank Transfer", "Cash")) {
            onError(IllegalArgumentException("Invalid payment details"))
            return
        }
        // Read the chosen file off the UI thread, with a strict size limit.
        val appContext = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        Thread {
            try {
                val resolver = appContext.contentResolver
                val mime = resolver.getType(proof).orEmpty()
                require(mime in setOf("application/pdf", "image/jpeg", "image/png")) {
                    "Select a PDF, JPG or PNG receipt"
                }
                val bytes = resolver.openInputStream(proof)?.use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        require(output.size() + count <= MAX_PROOF_BYTES) {
                            "Payment proof must be 900 KB or smaller"
                        }
                        output.write(buffer, 0, count)
                    }
                    output.toByteArray()
                } ?: error("Unable to read selected file")
                require(bytes.isNotEmpty()) { "Receipt is empty" }
                val blob = Blob.fromBytes(bytes)
                main.post {
                    savePaymentRecord(bookingId, paymentId, amount, method, blob, mime, onSuccess, onError)
                }
            } catch (error: Exception) {
                main.post { onError(error) }
            }
        }.start()
    }

    private fun savePaymentRecord(
        bookingId: String,
        paymentId: String,
        amount: Double,
        method: String,
        blob: Blob,
        mime: String,
        onSuccess: () -> Unit,
        onError: (Exception) -> Unit
    ) {
        val bookingRef = db.collection("Booking").document(bookingId)
        val paymentRef = db.collection("Payment").document(paymentId)
        bookingRef.get().addOnSuccessListener { booking ->
            val weddingId = booking.getString("weddingId").orEmpty()
            val businessId = booking.getString("businessId").orEmpty()
            if (!booking.exists() || weddingId.isBlank() || businessId.isBlank()) {
                onError(IllegalStateException("Booking details missing"))
                return@addOnSuccessListener
            }
            businessDocument(businessId).get().addOnSuccessListener business@{ business ->
                val category = business.getString("category").orEmpty().trim()
                if (category.isBlank()) {
                    onError(IllegalStateException("Business category missing"))
                    return@business
                }
                db.collection("Budget").whereEqualTo("weddingId", weddingId).get()
                    .addOnSuccessListener budget@{ budgets ->
                        val matches = budgets.documents.filter {
                            it.getString("category")?.trim()?.equals(category, ignoreCase = true) == true
                        }
                        if (matches.size != 1) {
                            onError(IllegalStateException("Expected one budget for $category"))
                            return@budget
                        }
                        val budgetRef = matches.single().reference
                        paymentsForBooking(bookingId).get().addOnSuccessListener payments@{ payments ->
                            val refs = payments.documents.map { it.reference }
                            if (refs.none { it.id == paymentId }) {
                                onError(IllegalStateException("Payment not found"))
                                return@payments
                            }
                            val proofRef = db.collection("PaymentProof").document(paymentId)
                            db.runTransaction { tx ->
                                val currentBooking = tx.get(bookingRef)
                                val currentBusiness = tx.get(businessDocument(businessId))
                                val budget = tx.get(budgetRef)
                                val installments = refs.map { tx.get(it) }
                                val payment = installments.first { it.id == paymentId }
                                check(currentBooking.exists() && currentBooking.getString("weddingId") == weddingId && currentBooking.getString("businessId") == businessId) { "Booking changed" }
                                check(currentBusiness.getString("category")?.trim()?.equals(category, true) == true) { "Business category changed" }
                                check(budget.exists() && budget.getString("weddingId") == weddingId && budget.getString("category")?.trim()?.equals(category, true) == true) { "Budget changed" }
                                check(payment.exists() && payment.getString("bookingId") == bookingId) { "Payment mismatch" }
                                check(payment.getString("status")?.trim()?.lowercase(Locale.ROOT) in setOf("unpaid", "pending", "upcoming")) { "Payment already paid or unavailable" }
                                val expected = payment.getDouble("amount") ?: error("Missing amount")
                                check(BigDecimal.valueOf(expected).compareTo(BigDecimal.valueOf(amount)) == 0) { "Amount must match the installment" }
                                val paidTotal = installments.filter { it.id != paymentId && it.exists() && it.getString("bookingId") == bookingId && it.getString("status")?.trim()?.equals("paid", true) == true }.fold(BigDecimal.valueOf(amount)) { sum, doc ->
                                    sum + BigDecimal.valueOf(doc.getDouble("amount") ?: 0.0)
                                }
                                val price = currentBooking.getDouble("price") ?: error("Missing booking price")
                                check(paidTotal <= BigDecimal.valueOf(price)) { "Payment exceeds booking price" }
                                val methodValue = when (method) { "Apple Pay" -> "applePay"; "Bank Transfer" -> "bankTransfer"; else -> "cash" }
                                tx.update(paymentRef, mapOf(
                                    "status" to "paid",
                                    "paidAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                                    "paymentMethod" to methodValue,
                                    "paymentProof" to "firestore:$paymentId"
                                ))
                                tx.set(proofRef, mapOf(
                                    "bookingId" to bookingId,
                                    "paymentId" to paymentId,
                                    "weddingId" to weddingId,
                                    "mimeType" to mime,
                                    "fileBytes" to blob,
                                    "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                                ))
                                tx.update(budgetRef, "spentAmount", com.google.firebase.firestore.FieldValue.increment(amount))
                                tx.update(bookingRef, "paymentStatus", if (paidTotal.compareTo(BigDecimal.valueOf(price)) == 0) "paid" else "partially paid")
                                true
                            }.addOnSuccessListener { onSuccess() }
                                .addOnFailureListener { onError(it) }
                        }.addOnFailureListener { onError(it) }
                    }.addOnFailureListener { onError(it) }
            }.addOnFailureListener { onError(it) }
        }.addOnFailureListener { onError(it) }
    }
}