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
            onStateChange = {
                createAccountState = it
                errorMessage = null
            },
            onCreateAccount = { submittedState ->
                focusManager.clearFocus()
                errorMessage = null

                if (submittedState.fullName.isBlank() ||
                    submittedState.email.isBlank() ||
                    submittedState.password.isBlank()
                ) {
                    errorMessage = "Please fill in all required fields."
                    return@CreateAccountScreen
                }

                coroutineScope.launch {
                    isLoading = true
                    try {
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
                                val code = submittedState.weddingCode.trim().uppercase()

                                if (code.isNotEmpty()) {
                                    val weddingQuery = db.collection("Wedding")
                                        .whereEqualTo("weddingCode", code)
                                        .get()
                                        .await()

                                    if (!weddingQuery.isEmpty) {
                                        val weddingDocId = weddingQuery.documents.first().id
                                        db.collection("Wedding").document(weddingDocId)
                                            .update("groomId", uid)
                                            .await()
                                    }
                                }

                                if (submittedState.budget.isNotBlank()) {
                                    val budgetMap = hashMapOf(
                                        "groomId" to uid,
                                        "weddingCode" to code,
                                        "totalBudget" to submittedState.budget.trim()
                                    )
                                    db.collection("Budget").document(uid)
                                        .set(budgetMap)
                                        .await()
                                }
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
                        errorMessage = e.localizedMessage ?: "Sign up failed."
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
                    errorMessage = "Please enter your email and password."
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
                        errorMessage = e.localizedMessage ?: "Invalid email or password."
                    }
                }
            },
            onForgotPasswordClick = {
                focusManager.clearFocus()
                if (loginEmail.isBlank()) {
                    errorMessage = "Please enter your email address first."
                    return@LoginScreen
                }

                coroutineScope.launch {
                    isLoading = true
                    try {
                        auth.sendPasswordResetEmail(loginEmail.trim()).await()
                        isLoading = false
                        errorMessage = "Password reset email sent to ${loginEmail.trim()}"
                    } catch (e: Exception) {
                        isLoading = false
                        errorMessage = e.localizedMessage ?: "Could not send reset email."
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