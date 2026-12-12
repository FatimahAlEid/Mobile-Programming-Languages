package com.example.brideline

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.tooling.preview.Preview
import com.example.brideline.ui.CreateAccountScreen
import com.example.brideline.ui.CreateAccountUiState
import com.example.brideline.ui.SignupRole
import com.example.brideline.ui.theme.BridelineTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

@Composable
fun AuthFlow(
    modifier: Modifier = Modifier,
    onAuthSuccess: (role: String) -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()

    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var showCreateAccount by rememberSaveable { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var loginEmail by rememberSaveable { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var createAccountState by remember { mutableStateOf(CreateAccountUiState()) }

    if (showCreateAccount) {
        CreateAccountScreen(
            modifier = modifier,
            state = createAccountState,
            isLoading = isLoading,
            errorMessage = errorMessage,
            onDismissError = { errorMessage = null },
            onStateChange = {
                createAccountState = it
                errorMessage = null
            },
            onCreateAccount = { submittedState ->
                focusManager.clearFocus()
                errorMessage = null

                // التحقق من الحقول الأساسية
                if (submittedState.fullName.isBlank() ||
                    submittedState.email.isBlank() ||
                    submittedState.password.isBlank()
                ) {
                    errorMessage = "Please fill in your full name, email address, and password."
                    return@CreateAccountScreen
                }

                // التحقق من الحقول الخاصة بكل دور
                when (submittedState.role) {
                    SignupRole.BRIDE -> {
                        if (submittedState.weddingDate.isBlank() ||
                            submittedState.partnerName.isBlank() ||
                            submittedState.weddingLocation.isBlank() ||
                            submittedState.expectedGuests.isBlank()
                        ) {
                            errorMessage = "Please fill in all wedding details to create your account."
                            return@CreateAccountScreen
                        }
                    }

                    SignupRole.GROOM -> {
                        if (submittedState.weddingCode.isBlank()) {
                            errorMessage = "Please enter your wedding code."
                            return@CreateAccountScreen
                        }
                        if (submittedState.budget.isBlank()) {
                            errorMessage = "Please enter your wedding budget."
                            return@CreateAccountScreen
                        }
                    }

                    SignupRole.SERVICE_PROVIDER -> {
                        if (submittedState.businessName.isBlank() ||
                            submittedState.businessLocation.isBlank() ||
                            submittedState.verificationNumber.isBlank() ||
                            submittedState.serviceCategory.isBlank() ||
                            submittedState.startingPrice.isBlank() ||
                            submittedState.contactNumber.isBlank()
                        ) {
                            errorMessage = "Please complete all business details to register as a service provider."
                            return@CreateAccountScreen
                        }
                    }
                }

                coroutineScope.launch {
                    isLoading = true
                    try {
                        // التحقق من وجود كود الزفاف مسبقاً للعريس قبل إنشاء الحساب في Firebase
                        var matchedWeddingDocId: String? = null
                        val groomCode = submittedState.weddingCode.trim().uppercase()

                        if (submittedState.role == SignupRole.GROOM) {
                            val weddingQuery = db.collection("Wedding")
                                .whereEqualTo("weddingCode", groomCode)
                                .get()
                                .await()

                            if (weddingQuery.isEmpty) {
                                isLoading = false
                                errorMessage = "Invalid wedding code. Please check the code with your partner and try again."
                                return@launch
                            }
                            matchedWeddingDocId = weddingQuery.documents.first().id
                        }

                        // 1. إنشاء الحساب في Firebase Authentication
                        val authResult = auth.createUserWithEmailAndPassword(
                            submittedState.email.trim(),
                            submittedState.password
                        ).await()

                        val uid = authResult.user?.uid
                            ?: throw Exception("Failed to get user ID.")

                        // 2. تحديد الدور: "bride", "groom", "provider"
                        val roleString = when (submittedState.role) {
                            SignupRole.BRIDE -> "bride"
                            SignupRole.GROOM -> "groom"
                            SignupRole.SERVICE_PROVIDER -> "provider"
                        }

                        val phoneNumber = if (submittedState.role == SignupRole.SERVICE_PROVIDER) {
                            submittedState.contactNumber.trim()
                        } else {
                            ""
                        }

                        // 3. حفظ بيانات المستخدم في مجموعة "User"
                        val userMap = hashMapOf(
                            "email" to submittedState.email.trim(),
                            "fullName" to submittedState.fullName.trim(),
                            "phone" to phoneNumber,
                            "profileImage" to "",
                            "role" to roleString
                        )
                        db.collection("User").document(uid).set(userMap).await()

                        // 4. حفظ تفاصيل الدور في المجموعات الخاصة به
                        when (submittedState.role) {
                            SignupRole.BRIDE -> {
                                val generatedWeddingCode = UUID.randomUUID().toString()
                                    .substring(0, 6)
                                    .uppercase()

                                val weddingMap = hashMapOf(
                                    "brideId" to uid,
                                    "weddingCode" to generatedWeddingCode,
                                    "weddingDate" to submittedState.weddingDate,
                                    "partnerName" to submittedState.partnerName.trim(),
                                    "weddingLocation" to submittedState.weddingLocation.trim(),
                                    "expectedGuests" to submittedState.expectedGuests
                                )
                                db.collection("Wedding").document(generatedWeddingCode)
                                    .set(weddingMap)
                                    .await()
                            }

                            SignupRole.GROOM -> {
                                if (matchedWeddingDocId != null) {
                                    db.collection("Wedding").document(matchedWeddingDocId)
                                        .update("groomId", uid)
                                        .await()
                                }

                                val budgetMap = hashMapOf(
                                    "groomId" to uid,
                                    "weddingCode" to groomCode,
                                    "totalBudget" to submittedState.budget.trim()
                                )
                                db.collection("Budget").document(uid)
                                    .set(budgetMap)
                                    .await()
                            }

                            SignupRole.SERVICE_PROVIDER -> {
                                val businessMap = hashMapOf(
                                    "providerId" to uid,
                                    "businessName" to submittedState.businessName.trim(),
                                    "businessLocation" to submittedState.businessLocation.trim(),
                                    "verificationNumber" to submittedState.verificationNumber.trim(),
                                    "serviceCategory" to submittedState.serviceCategory,
                                    "startingPrice" to submittedState.startingPrice.trim(),
                                    "contactNumber" to submittedState.contactNumber.trim()
                                )
                                db.collection("BusinessDetails").document(uid)
                                    .set(businessMap)
                                    .await()
                            }
                        }

                        isLoading = false
                        onAuthSuccess(roleString)

                    } catch (e: Exception) {
                        isLoading = false
                        errorMessage = getFriendlyAuthError(e)
                    }
                }
            },
            onBack = {
                focusManager.clearFocus()
                errorMessage = null
                showCreateAccount = false
            },
            onLoginClick = {
                focusManager.clearFocus()
                errorMessage = null
                showCreateAccount = false
            }
        )
    } else {
        LoginScreen(
            modifier = modifier,
            emailValue = loginEmail,
            passwordValue = loginPassword,
            isLoading = isLoading,
            errorMessage = errorMessage,
            onDismissError = { errorMessage = null },
            onEmailChange = {
                loginEmail = it
                errorMessage = null
            },
            onPasswordChange = {
                loginPassword = it
                errorMessage = null
            },
            onLoginClick = {
                focusManager.clearFocus()
                errorMessage = null

                if (loginEmail.isBlank() || loginPassword.isBlank()) {
                    errorMessage = "Please enter both your email address and password."
                    return@LoginScreen
                }

                coroutineScope.launch {
                    isLoading = true
                    try {
                        val authResult = auth.signInWithEmailAndPassword(
                            loginEmail.trim(),
                            loginPassword
                        ).await()

                        val uid = authResult.user?.uid
                            ?: throw Exception("User not found.")

                        val userDoc = db.collection("User").document(uid).get().await()
                        val role = userDoc.getString("role")?.trim()?.lowercase() ?: "groom"

                        isLoading = false
                        onAuthSuccess(role)

                    } catch (e: Exception) {
                        isLoading = false
                        errorMessage = getFriendlyAuthError(e)
                    }
                }
            },
            onForgotPasswordClick = {
                focusManager.clearFocus()
                if (loginEmail.isBlank()) {
                    errorMessage = "Please enter your email address so we can send you a reset link."
                    return@LoginScreen
                }

                coroutineScope.launch {
                    isLoading = true
                    try {
                        auth.sendPasswordResetEmail(loginEmail.trim()).await()
                        isLoading = false
                        errorMessage = "A password reset link has been sent to ${loginEmail.trim()}."
                    } catch (e: Exception) {
                        isLoading = false
                        errorMessage = getFriendlyAuthError(e)
                    }
                }
            },
            onCreateAccountClick = {
                focusManager.clearFocus()
                errorMessage = null
                showCreateAccount = true
            }
        )
    }
}

private fun getFriendlyAuthError(e: Exception): String {
    val msg = e.message?.lowercase() ?: ""
    return when {
        "credential is incorrect" in msg ||
                "wrong-password" in msg ||
                "invalid-credential" in msg ||
                "user-not-found" in msg ||
                "no user record" in msg ->
            "Incorrect email or password. Please check your details and try again."

        "badly formatted" in msg ||
                "invalid-email" in msg ->
            "Please enter a valid email address (e.g., name@example.com)."

        "already in use" in msg ||
                "email-already-in-use" in msg ->
            "This email address is already registered. Please log in instead."

        "weak-password" in msg ||
                "at least 6 characters" in msg ->
            "Password must be at least 6 characters long."

        "user-disabled" in msg ||
                "has been disabled" in msg ->
            "This account has been disabled. Please contact support."

        "too-many-requests" in msg ||
                "unusual activity" in msg ->
            "Too many failed attempts. Please wait a few minutes and try again."

        "network" in msg ||
                "unable to resolve host" in msg ||
                "timeout" in msg ->
            "No internet connection. Please check your network and try again."

        "permission-denied" in msg ||
                "unavailable" in msg ->
            "Unable to connect to the server right now. Please try again."

        else ->
            "Something went wrong. Please try again."
    }
}

@Preview(
    showBackground = true,
    widthDp = 390,
    heightDp = 844
)
@Composable
fun AuthFlowPreview() {
    BridelineTheme {
        AuthFlow()
    }
}