package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.ui.theme.AppPreferences
import com.example.ui.theme.EduElectricBlue
import com.example.ui.theme.EduLavenderAccent
import com.example.ui.theme.InkBlue
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AuthDestination {
    LOGIN,
    SIGNUP,
    FORGOT_PASSWORD
}

@Composable
fun AuthScreen(
    darkTheme: Boolean,
    themeMode: ThemeMode,
    onToggleTheme: () -> Unit,
    onAuthSuccess: () -> Unit,
    initialRememberMe: Boolean = false,
    initialRememberedIdentifier: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val appPrefs = remember(context) { AppPreferences(context) }

    // Default to the requested Deep Navy + Royal Purple aesthetic unless user explicitly selects Light Mode
    val authDark = themeMode != ThemeMode.LIGHT

    var destination by remember { mutableStateOf(AuthDestination.LOGIN) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var isGoogleSuccess by remember { mutableStateOf(false) }
    var googleError by remember { mutableStateOf<String?>(null) }

    // Staggered cinematic entrance
    var revealOrb by remember { mutableStateOf(reducedMotion) }
    var revealBrand by remember { mutableStateOf(reducedMotion) }
    var revealCard by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { },
            scope = scope
        )
        if (!reducedMotion) {
            revealOrb = true
            delay(160)
            revealBrand = true
            delay(150)
            revealCard = true
        }
    }

    BackHandler(enabled = destination != AuthDestination.LOGIN) {
        googleError = null
        destination = AuthDestination.LOGIN
    }

    val orbAlpha by animateFloatAsState(
        targetValue = if (revealOrb) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 500),
        label = "orbAlpha"
    )
    val orbScale by animateFloatAsState(
        targetValue = if (revealOrb) 1f else 0.80f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "orbScale"
    )

    val handleGoogleAuth: () -> Unit = {
        isGoogleLoading = true
        googleError = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isGoogleLoading = false
                isGoogleSuccess = true
                scope.launch {
                    delay(if (reducedMotion) 120L else 620L)
                    onAuthSuccess()
                }
            },
            onAuthError = { msg ->
                isGoogleLoading = false
                isGoogleSuccess = false
                googleError = msg
            },
            scope = scope,
            onAuthCancelled = {
                isGoogleLoading = false
            }
        )
    }

    val navigateTo: (AuthDestination) -> Unit = { target ->
        googleError = null
        destination = target
    }

    Box(modifier = Modifier.fillMaxSize()) {
        PremiumAuthBackground(
            darkTheme = authDark,
            reducedMotion = reducedMotion
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
        ) {
            val isWide = maxWidth >= 600.dp

            // Subtle top-right theme toggle (only unobtrusive control outside auth card)
            Surface(
                shape = CircleShape,
                color = if (authDark) Color(0xFF101638).copy(alpha = 0.65f) else Color.White.copy(alpha = 0.78f),
                border = BorderStroke(
                    1.dp,
                    if (authDark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 14.dp)
            ) {
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("auth_theme_toggle")
                ) {
                    Icon(
                        imageVector = if (authDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = if (authDark) "Switch to Light Mode" else "Switch to Dark Mode",
                        tint = if (authDark) EduLavenderAccent else InkBlue
                    )
                }
            }

            if (isWide) {
                // Tablet / Web / Desktop Cinematic Split Layout (NO feature cards or illustrations)
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 44.dp, vertical = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(40.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AuthBrandingHero(
                            darkTheme = authDark,
                            reducedMotion = reducedMotion,
                            orbSize = 186.dp,
                            orbAlpha = orbAlpha,
                            orbScale = orbScale,
                            revealBrand = revealBrand
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = revealCard,
                            enter = fadeIn(tween(if (reducedMotion) 0 else 420)) +
                                slideInVertically(
                                    animationSpec = if (reducedMotion) tween(0) else spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy
                                    ),
                                    initialOffsetY = { 34 }
                                )
                        ) {
                            AuthDestinationHost(
                                destination = destination,
                                darkTheme = authDark,
                                reducedMotion = reducedMotion,
                                initialRememberMe = initialRememberMe,
                                initialRememberedIdentifier = initialRememberedIdentifier,
                                isGoogleLoading = isGoogleLoading,
                                isGoogleSuccess = isGoogleSuccess,
                                googleError = googleError,
                                onGoogleClick = handleGoogleAuth,
                                onSaveRememberMe = { enabled, id ->
                                    scope.launch { appPrefs.saveRememberMe(enabled, id) }
                                },
                                onNavigate = navigateTo,
                                modifier = Modifier.widthIn(max = 440.dp)
                            )
                        }
                    }
                }
            } else {
                // Mobile Full-Screen Vertical Composition
                val showFullHero = destination == AuthDestination.LOGIN
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .widthIn(max = 460.dp)
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 22.dp)
                        .padding(top = if (showFullHero) 28.dp else 44.dp, bottom = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (showFullHero) Arrangement.Center else Arrangement.Top
                ) {
                    AuthBrandingHero(
                        darkTheme = authDark,
                        reducedMotion = reducedMotion,
                        orbSize = if (showFullHero) 126.dp else 72.dp,
                        orbAlpha = orbAlpha,
                        orbScale = orbScale,
                        revealBrand = revealBrand,
                        compact = !showFullHero
                    )

                    Spacer(modifier = Modifier.height(if (showFullHero) 26.dp else 18.dp))

                    AnimatedVisibility(
                        visible = revealCard,
                        enter = fadeIn(tween(if (reducedMotion) 0 else 420)) +
                            slideInVertically(
                                animationSpec = if (reducedMotion) tween(0) else spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy
                                ),
                                initialOffsetY = { 36 }
                            )
                    ) {
                        AuthDestinationHost(
                            destination = destination,
                            darkTheme = authDark,
                            reducedMotion = reducedMotion,
                            initialRememberMe = initialRememberMe,
                            initialRememberedIdentifier = initialRememberedIdentifier,
                            isGoogleLoading = isGoogleLoading,
                            isGoogleSuccess = isGoogleSuccess,
                            googleError = googleError,
                            onGoogleClick = handleGoogleAuth,
                            onSaveRememberMe = { enabled, id ->
                                scope.launch { appPrefs.saveRememberMe(enabled, id) }
                            },
                            onNavigate = navigateTo
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthBrandingHero(
    darkTheme: Boolean,
    reducedMotion: Boolean,
    orbSize: Dp,
    orbAlpha: Float,
    orbScale: Float,
    revealBrand: Boolean,
    compact: Boolean = false
) {
    val taglineColor = if (darkTheme) Color(0xFFB3BEDC) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FuturisticAiOrb(
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            orbSize = orbSize,
            modifier = Modifier
                .alpha(orbAlpha)
                .scale(orbScale)
        )

        Spacer(modifier = Modifier.height(if (compact) 8.dp else 14.dp))

        AnimatedVisibility(
            visible = revealBrand,
            enter = fadeIn(tween(if (reducedMotion) 0 else 380)) +
                slideInVertically(
                    animationSpec = tween(if (reducedMotion) 0 else 380, easing = FastOutSlowInEasing),
                    initialOffsetY = { 16 }
                )
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                GradientBrandTitle(
                    text = stringResource(R.string.app_name),
                    style = (if (compact) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall)
                        .copy(fontWeight = FontWeight.Bold),
                    darkTheme = darkTheme,
                    textAlign = TextAlign.Center
                )
                if (!compact) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Learn Smarter. Understand Faster. Achieve More.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = taglineColor,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthDestinationHost(
    destination: AuthDestination,
    darkTheme: Boolean,
    reducedMotion: Boolean,
    initialRememberMe: Boolean,
    initialRememberedIdentifier: String,
    isGoogleLoading: Boolean,
    isGoogleSuccess: Boolean,
    googleError: String?,
    onGoogleClick: () -> Unit,
    onSaveRememberMe: (Boolean, String) -> Unit,
    onNavigate: (AuthDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = destination,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                val forward = targetState.ordinal > initialState.ordinal
                val enterOffset = if (forward) { w: Int -> w / 5 } else { w: Int -> -w / 5 }
                (fadeIn(tween(260)) + slideInHorizontally(tween(280, easing = FastOutSlowInEasing), enterOffset)) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { w -> if (forward) -w / 6 else w / 6 })
            }
        },
        label = "authDestination",
        modifier = modifier
    ) { dest ->
        when (dest) {
            AuthDestination.LOGIN -> LoginFormCard(
                darkTheme = darkTheme,
                reducedMotion = reducedMotion,
                initialRememberMe = initialRememberMe,
                initialRememberedIdentifier = initialRememberedIdentifier,
                isGoogleLoading = isGoogleLoading,
                isGoogleSuccess = isGoogleSuccess,
                googleError = googleError,
                onGoogleSignIn = onGoogleClick,
                onSaveRememberMe = onSaveRememberMe,
                onOpenForgotPassword = { onNavigate(AuthDestination.FORGOT_PASSWORD) },
                onOpenSignup = { onNavigate(AuthDestination.SIGNUP) }
            )

            AuthDestination.SIGNUP -> SignupFormCard(
                darkTheme = darkTheme,
                reducedMotion = reducedMotion,
                isGoogleLoading = isGoogleLoading,
                isGoogleSuccess = isGoogleSuccess,
                googleError = googleError,
                onGoogleSignUp = onGoogleClick,
                onBackToLogin = { onNavigate(AuthDestination.LOGIN) }
            )

            AuthDestination.FORGOT_PASSWORD -> ForgotPasswordCard(
                darkTheme = darkTheme,
                reducedMotion = reducedMotion,
                onBackToLogin = { onNavigate(AuthDestination.LOGIN) }
            )
        }
    }
}

@Composable
private fun LoginFormCard(
    darkTheme: Boolean,
    reducedMotion: Boolean,
    initialRememberMe: Boolean,
    initialRememberedIdentifier: String,
    isGoogleLoading: Boolean,
    isGoogleSuccess: Boolean,
    googleError: String?,
    onGoogleSignIn: () -> Unit,
    onSaveRememberMe: (Boolean, String) -> Unit,
    onOpenForgotPassword: () -> Unit,
    onOpenSignup: () -> Unit
) {
    val focusManager = LocalFocusManager.current

    var identifier by remember(initialRememberedIdentifier) {
        mutableStateOf(if (initialRememberMe) initialRememberedIdentifier else "")
    }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var rememberMe by remember(initialRememberMe) { mutableStateOf(initialRememberMe) }

    var identifierError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var providerNotice by remember { mutableStateOf<String?>(null) }

    val primaryTextColor = if (darkTheme) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (darkTheme) Color(0xFFAAB4D0) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = if (darkTheme) EduLavenderAccent else InkBlue

    val submitLogin: () -> Unit = {
        focusManager.clearFocus()
        val idTrimmed = identifier.trim()
        val idErr = when {
            idTrimmed.isEmpty() -> "Enter your email address or mobile number"
            !isValidEmailOrPhone(idTrimmed) -> "Enter a valid email or 10-digit mobile number"
            else -> null
        }
        val pwErr = when {
            password.isEmpty() -> "Enter your password"
            password.length < 6 -> "Password must be at least 6 characters"
            else -> null
        }
        identifierError = idErr
        passwordError = pwErr

        if (idErr == null && pwErr == null) {
            onSaveRememberMe(rememberMe, idTrimmed)
            providerNotice = if (isValidPhone(idTrimmed) && !isValidEmail(idTrimmed)) {
                "Mobile number sign-in isn't enabled on this Firebase project yet. Enable Phone Auth and SMS billing in Firebase Console, or tap Continue with Google below."
            } else {
                "Email/Password sign-in isn't enabled on this Firebase project yet. Enable Email/Password in Firebase Console (Authentication → Sign-in method), or tap Continue with Google below."
            }
        } else {
            providerNotice = null
        }
    }

    PremiumGlassCard(darkTheme = darkTheme, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Welcome Back!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = primaryTextColor
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Continue Your Learning Journey.",
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryTextColor
        )

        Spacer(modifier = Modifier.height(20.dp))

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
            value = identifier,
            onValueChange = { identifier = it; identifierError = null; providerNotice = null },
            label = "Email Address / Mobile Number",
            leadingIcon = Icons.Rounded.Email,
            darkTheme = darkTheme,
            errorText = identifierError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            testTag = "login_identifier_input"
        )

        Spacer(modifier = Modifier.height(14.dp))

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
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submitLogin() }),
            testTag = "login_password_input"
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        rememberMe = !rememberMe
                        onSaveRememberMe(rememberMe, identifier.trim())
                    }
                    .padding(end = 6.dp)
            ) {
                Checkbox(
                    checked = rememberMe,
                    onCheckedChange = { checked ->
                        rememberMe = checked
                        onSaveRememberMe(checked, identifier.trim())
                    },
                    colors = CheckboxDefaults.colors(
                        checkedColor = if (darkTheme) EduElectricBlue else InkBlue,
                        uncheckedColor = secondaryTextColor
                    ),
                    modifier = Modifier.testTag("login_remember_me_checkbox")
                )
                Text(
                    text = "Remember Me",
                    style = MaterialTheme.typography.bodySmall,
                    color = secondaryTextColor
                )
            }

            TextButton(
                onClick = onOpenForgotPassword,
                modifier = Modifier.testTag("login_forgot_password_button")
            ) {
                Text(
                    text = "Forgot Password?",
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        PremiumGradientButton(
            text = "Sign In",
            isLoading = false,
            reducedMotion = reducedMotion,
            darkTheme = darkTheme,
            onClick = submitLogin,
            testTag = "login_submit_button"
        )

        Spacer(modifier = Modifier.height(16.dp))
        OrDivider(darkTheme = darkTheme)
        Spacer(modifier = Modifier.height(16.dp))

        GoogleAuthButton(
            text = "Continue with Google",
            isLoading = isGoogleLoading,
            isSuccess = isGoogleSuccess,
            darkTheme = darkTheme,
            onClick = onGoogleSignIn,
            testTag = "google_sign_in_button"
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Don't have an account?",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryTextColor
            )
            TextButton(
                onClick = onOpenSignup,
                modifier = Modifier.testTag("login_create_account_button")
            ) {
                Text(
                    text = "Create Account",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }
    }
}
