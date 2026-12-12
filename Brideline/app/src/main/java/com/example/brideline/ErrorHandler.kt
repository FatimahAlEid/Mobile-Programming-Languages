package com.example.brideline

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import java.net.UnknownHostException
import java.net.SocketTimeoutException

object ErrorHandler {
    fun getMessage(
        error: Throwable,
        fallback: String = "Something went wrong. Please try again."
    ): String {
        val causes = generateSequence(error) { it.cause }.take(12).toList()
        if (causes.any {
                it is UnknownHostException || it is FirebaseNetworkException ||
                        it.message.orEmpty().contains("Unable to resolve host", ignoreCase = true)
            }) {
            return "No internet connection. Please check your connection and try again."
        }
        if (causes.any { it is SocketTimeoutException }) {
            return "Request timed out. Please try again."
        }
        val firestore = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        when (firestore?.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                return "Unable to connect to the server. Please try again."
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                return "Request timed out. Please try again."
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                return "You do not have permission to perform this action."
            FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                return "Please sign in again and try again."
            FirebaseFirestoreException.Code.NOT_FOUND ->
                return "The requested information could not be found."
            else -> Unit
        }
        if (causes.any { it is FirebaseAuthWeakPasswordException })
            return "Please choose a stronger password."
        if (causes.any { it is FirebaseAuthUserCollisionException })
            return "This account already exists. Please log in instead."
        if (causes.any { it is FirebaseAuthInvalidCredentialsException || it is FirebaseAuthInvalidUserException })
            return "Please check your login details and try again."

        // Preserve known, user-facing validation messages from the budget repository.
        val validationMessages = setOf(
            "Invalid total budget", "Invalid budget amount", "Budget exceeded",
            "Wedding not found", "Invalid payment details",
            "Select a PDF, JPG or PNG receipt", "Payment proof must be 900 KB or smaller",
            "Unable to read selected file", "Receipt is empty",
            "Payment already paid or unavailable", "Amount must match the installment",
            "Payment exceeds booking price", "Payment not found",
            "Old receipt unavailable. A Firestore receipt is required.",
            "Receipt not found for this booking", "Invalid receipt size", "Unsupported receipt type"
        )
        return causes.firstNotNullOfOrNull { it.message?.takeIf { message -> message in validationMessages } }
            ?: fallback
    }
}