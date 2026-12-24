package com.example.ui.screens

import android.util.Patterns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EduElectricBlue
import com.example.ui.theme.EduLavenderAccent
import com.example.ui.theme.InkBlue
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

fun isValidEmail(input: String): Boolean =
    input.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(input).matches()

fun isValidPhone(input: String): Boolean {
    val digits = input.filter { it.isDigit() }
    return digits.length in 10..15
}

fun isValidEmailOrPhone(input: String): Boolean =
    isValidEmail(input) || isValidPhone(input)

@Composable
fun SignupFormCard(
    darkTheme: Boolean,
    reducedMotion: Boolean,
    isGoogleLoading: Boolean,
    isGoogleSuccess: Boolean,
    googleError: String?,
    onGoogleSignUp: () -> Unit,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }
    var acceptedTerms by remember { mutableStateOf(false) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var confirmError by remember { mutableStateOf<String?>(null) }
    var termsError by remember { mutableStateOf<String?>(null) }
    var providerNotice by remember { mutableStateOf<String?>(null) }

    val primaryTextColor = if (darkTheme) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (darkTheme) Color(0xFFAAB4D0) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = if (darkTheme) EduLavenderAccent else InkBlue

    val submitSignup: () -> Unit = {
        focusManager.clearFocus()
        val nErr = if (fullName.trim().length < 2) "Enter your full name" else null
        val eErr = if (!isValidEmail(email.trim())) "Enter a valid email address" else null
        val phErr = if (phone.trim().isNotEmpty() && !isValidPhone(phone.trim())) {
            "Enter a valid 10-digit mobile number"
        } else null
        val pErr = if (password.length < 6) "Password must be at least 6 characters" else null
        val cErr = if (confirmPassword != password) "Passwords do not match" else null
        val tErr = if (!acceptedTerms) "Accept the Terms & Conditions to continue" else null

        nameError = nErr
        emailError = eErr
        phoneError = phErr
        passwordError = pErr
        confirmError = cErr
        termsError = tErr

        if (nErr == null && eErr == null && phErr == null && pErr == null && cErr == null && tErr == null) {
            providerNotice = "Email/Password account creation isn't enabled on this Firebase project yet. " +
                "Enable Email/Password in Firebase Console (Authentication → Sign-in method), or use Google Sign-Up below."
        } else {
            providerNotice = null
        }
    }

    PremiumGlassCard(darkTheme = darkTheme, modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            TextButton(
                onClick = onBackToLogin,
                modifier = Modifier.testTag("signup_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to sign in",
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Back",
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor
                )
            }
        }

        Text(
            text = "Create Account",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = primaryTextColor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Start your EduGenius AI learning journey.",
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor
        )

        Spacer(modifier = Modifier.height(18.dp))

        AnimatedVisibility(
            visible = googleError != null || providerNotice != null,
            enter = fadeIn() + expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(modifier = Modifier.padding(bottom = 14.dp)) {
                AuthNoticeBanner(
                    message = googleError ?: providerNotice.orEmpty(),
                    isError = googleError != null,
                    darkTheme = darkTheme
                )
            }
        }

        PremiumAuthTextField(
            value = fullName,
            onValueChange = { fullName = it; nameError = null; providerNotice = null },
            label = "Full Name",
            leadingIcon = Icons.Rounded.Person,
            darkTheme = darkTheme,
            errorText = nameError,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            testTag = "signup_name_input"
        )

        Spacer(modifier = Modifier.height(12.dp))

        PremiumAuthTextField(
            value = email,
            onValueChange = { email = it; emailError = null; providerNotice = null },
            label = "Email Address",
            leadingIcon = Icons.Rounded.Email,
            darkTheme = darkTheme,
            errorText = emailError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            testTag = "signup_email_input"
        )

        Spacer(modifier = Modifier.height(12.dp))

        PremiumAuthTextField(
            value = phone,
            onValueChange = {
                phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(15)
                phoneError = null
                providerNotice = null
            },
            label = "Mobile Number",
            leadingIcon = Icons.Rounded.PhoneAndroid,
            darkTheme = darkTheme,
            errorText = phoneError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next
            ),
            testTag = "signup_phone_input"
        )

        Spacer(modifier = Modifier.height(12.dp))

        PremiumAuthTextField(
            value = password,
            onValueChange = { password = it; passwordError = null; providerNotice = null },
            label = "Password",
            leadingIcon = Icons.Rounded.Lock,
            darkTheme = darkTheme,
            isPassword = true,
            passwordVisible = showPassword,
            onTogglePasswordVisibility = { showPassword = !showPassword },
            errorText = passwordError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            ),
            testTag = "signup_password_input"
        )

        Spacer(modifier = Modifier.height(12.dp))

        PremiumAuthTextField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it; confirmError = null; providerNotice = null },
            label = "Confirm Password",
            leadingIcon = Icons.Rounded.Lock,
            darkTheme = darkTheme,
            isPassword = true,
            passwordVisible = showConfirmPassword,
            onTogglePasswordVisibility = { showConfirmPassword = !showConfirmPassword },
            errorText = confirmError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submitSignup() }),
            testTag = "signup_confirm_password_input"
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { acceptedTerms = !acceptedTerms; termsError = null }
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = acceptedTerms,
                onCheckedChange = { acceptedTerms = it; termsError = null },
                colors = CheckboxDefaults.colors(
                    checkedColor = if (darkTheme) EduElectricBlue else InkBlue,
                    uncheckedColor = secondaryTextColor
                ),
                modifier = Modifier.testTag("signup_terms_checkbox")
            )
            Text(
                text = "I agree to the Terms & Conditions and Privacy Policy",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
        }
        AnimatedVisibility(visible = termsError != null) {
            Text(
                text = termsError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        PremiumGradientButton(
            text = "Create Account",
            isLoading = false,
            reducedMotion = reducedMotion,
            darkTheme = darkTheme,
            onClick = submitSignup,
            testTag = "signup_submit_button"
        )

        Spacer(modifier = Modifier.height(14.dp))
        OrDivider(darkTheme = darkTheme)
        Spacer(modifier = Modifier.height(14.dp))

        GoogleAuthButton(
            text = "Sign Up with Google",
            isLoading = isGoogleLoading,
            isSuccess = isGoogleSuccess,
            darkTheme = darkTheme,
            onClick = onGoogleSignUp,
            testTag = "google_sign_up_button"
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Already have an account?",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
            TextButton(
                onClick = onBackToLogin,
                modifier = Modifier.testTag("signup_to_login_button")
            ) {
                Text(
                    text = "Sign In",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
fun ForgotPasswordCard(
    darkTheme: Boolean,
    reducedMotion: Boolean,
    onBackToLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var identifier by remember { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }
    var isSending by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var statusIsSuccess by remember { mutableStateOf(false) }

    val primaryTextColor = if (darkTheme) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (darkTheme) Color(0xFFAAB4D0) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = if (darkTheme) EduLavenderAccent else InkBlue

    val submitReset: () -> Unit = {
        focusManager.clearFocus()
        val trimmed = identifier.trim()
        statusMessage = null
        statusIsError = false
        statusIsSuccess = false

        when {
            trimmed.isEmpty() -> {
                inputError = "Enter your email address or mobile number"
            }
            isValidPhone(trimmed) && !isValidEmail(trimmed) -> {
                inputError = null
                statusIsError = false
                statusMessage = "SMS OTP recovery isn't enabled yet. Enable Phone Auth and SMS billing in your Firebase Console, or enter your registered email address."
            }
            !isValidEmail(trimmed) -> {
                inputError = "Enter a valid email address"
            }
            else -> {
                inputError = null
                isSending = true
                scope.launch {
                    try {
                        Firebase.auth.sendPasswordResetEmail(trimmed).await()
                        statusIsSuccess = true
                        statusIsError = false
                        statusMessage = "If an account exists for $trimmed, a password reset link has been sent to your inbox."
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        statusIsError = true
                        statusMessage = e.localizedMessage
                            ?: "Could not send reset email. Ensure Email/Password auth is enabled in Firebase Console."
                    } finally {
                        isSending = false
                    }
                }
            }
        }
    }

    PremiumGlassCard(darkTheme = darkTheme, modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            TextButton(
                onClick = onBackToLogin,
                modifier = Modifier.testTag("forgot_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to sign in",
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Back",
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor
                )
            }
        }

        Text(
            text = "Reset Password",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = primaryTextColor
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Enter your registered email address or mobile number to recover access.",
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor
        )

        Spacer(modifier = Modifier.height(20.dp))

        AnimatedVisibility(
            visible = statusMessage != null,
            enter = fadeIn() + expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(modifier = Modifier.padding(bottom = 14.dp)) {
                AuthNoticeBanner(
                    message = statusMessage.orEmpty(),
                    isError = statusIsError,
                    isSuccess = statusIsSuccess,
                    darkTheme = darkTheme
                )
            }
        }

        PremiumAuthTextField(
            value = identifier,
            onValueChange = { identifier = it; inputError = null; statusMessage = null },
            label = "Email Address or Mobile Number",
            leadingIcon = Icons.Rounded.Email,
            darkTheme = darkTheme,
            errorText = inputError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submitReset() }),
            testTag = "forgot_identifier_input"
        )

        Spacer(modifier = Modifier.height(20.dp))

        PremiumGradientButton(
            text = "Send Reset Link",
            isLoading = isSending,
            isSuccess = statusIsSuccess,
            successText = "Link Sent",
            reducedMotion = reducedMotion,
            darkTheme = darkTheme,
            onClick = submitReset,
            testTag = "forgot_submit_button"
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Remembered your password?",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
            TextButton(
                onClick = onBackToLogin,
                modifier = Modifier.testTag("forgot_to_login_button")
            ) {
                Text(
                    text = "Sign In",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }
    }
}
