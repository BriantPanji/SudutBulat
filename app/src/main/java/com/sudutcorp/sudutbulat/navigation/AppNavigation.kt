package com.sudutcorp.sudutbulat.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sudutcorp.sudutbulat.R
import com.sudutcorp.sudutbulat.core.notification.CriticalNotificationWorkScheduler
import com.sudutcorp.sudutbulat.core.notification.PushNotificationPayload
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.auth.SessionVerificationResult
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.feature.auth.LoginScreen

internal val SmoothSlideEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private sealed interface SessionGateState {
    data object Checking : SessionGateState
    data class Ready(val role: Role, val email: String?) : SessionGateState
    data class LoggedOut(val bannerError: String? = null) : SessionGateState
    data class Failed(val message: String) : SessionGateState
}

/**
 * Wraps sub-screen destinations so Predictive Back & transition animations continuously
 * round screen corners (0.dp -> 32.dp) and apply a soft shadow/border in lockstep with
 * the gesture progress, eliminating harsh 90-degree sharp corners on white-over-white screens.
 */
@Composable
internal fun AnimatedContentScope.PredictiveBackScreenContainer(
    content: @Composable () -> Unit
) {
    // Defer animation reads to Draw phase so sub-screens never recompose on transition frames.
    val transitionProgress = transition.animateFloat(label = "ScreenTransitionProgress") { state ->
        if (state == EnterExitState.Visible) 0f else 1f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = transitionProgress.value
                val cornerPx = (32.dp * p).toPx()
                shape = if (cornerPx > 0.5f) RoundedCornerShape(cornerPx) else RectangleShape
                clip = cornerPx > 0.5f
                shadowElevation = (18.dp * p).toPx()
            }
            .background(Color.White)
            .drawWithContent {
                drawContent()
                val p = transitionProgress.value
                if (p > 0.02f) {
                    val cornerPx = (32.dp * p).toPx()
                    drawRoundRect(
                        color = SBColor.Grey_100,
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
    ) {
        content()
    }
}

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    userRole: Role? = null,
    authRepository: AuthRepository = remember { AuthRepository() },
    pendingPushPayload: PushNotificationPayload? = null,
    onConsumePushPayload: () -> Unit = {},
    onSessionResolved: () -> Unit = {}
) {
    val context = LocalContext.current
    var retryCounter by remember { mutableIntStateOf(0) }
    var sessionState by remember(userRole) {
        mutableStateOf<SessionGateState>(
            when {
                userRole != null -> SessionGateState.Ready(userRole, authRepository.getCurrentUserEmail())
                !authRepository.isUserLoggedIn() -> SessionGateState.LoggedOut()
                else -> SessionGateState.Checking
            }
        )
    }

    LaunchedEffect(userRole, retryCounter) {
        if (userRole != null) {
            sessionState = SessionGateState.Ready(userRole, authRepository.getCurrentUserEmail())
            onSessionResolved()
            return@LaunchedEffect
        }
        if (!authRepository.isUserLoggedIn()) {
            sessionState = SessionGateState.LoggedOut()
            onSessionResolved()
            return@LaunchedEffect
        }

        sessionState = SessionGateState.Checking
        sessionState = when (val result = authRepository.verifyActiveSession()) {
            is SessionVerificationResult.Authenticated ->
                SessionGateState.Ready(result.role, result.email)
            is SessionVerificationResult.Deactivated ->
                SessionGateState.LoggedOut(bannerError = result.message)
            SessionVerificationResult.Unauthenticated ->
                SessionGateState.LoggedOut()
            is SessionVerificationResult.Failed ->
                SessionGateState.Failed(result.message)
        }
        onSessionResolved()
    }

    when (val gate = sessionState) {
        SessionGateState.Checking -> {
            SessionLoadingScreen(modifier = modifier)
            return
        }
        is SessionGateState.Failed -> {
            SessionVerificationErrorScreen(
                message = gate.message,
                onRetry = { retryCounter++ },
                onLogout = {
                    CriticalNotificationWorkScheduler.cancel(context)
                    authRepository.logout()
                    sessionState = SessionGateState.LoggedOut()
                },
                modifier = modifier
            )
            return
        }
        is SessionGateState.Ready,
        is SessionGateState.LoggedOut -> Unit
    }

    var currentRole by remember {
        mutableStateOf((sessionState as? SessionGateState.Ready)?.role)
    }
    var currentEmail by remember {
        mutableStateOf((sessionState as? SessionGateState.Ready)?.email)
    }
    var loginBannerError by remember {
        mutableStateOf((sessionState as? SessionGateState.LoggedOut)?.bannerError)
    }

    val startDestination = remember {
        if (sessionState is SessionGateState.Ready) AppRoutes.Main else AppRoutes.Login
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = {
            slideInHorizontally(tween(300, easing = SmoothSlideEasing)) { it }
        },
        exitTransition = {
            slideOutHorizontally(tween(300, easing = SmoothSlideEasing)) { -it / 4 }
        },
        popEnterTransition = {
            slideInHorizontally(tween(280, easing = SmoothSlideEasing)) { -it / 4 }
        },
        popExitTransition = {
            slideOutHorizontally(tween(280, easing = SmoothSlideEasing)) { it }
        },
        predictivePopEnterTransition = { swipeEdge ->
            slideInHorizontally { if (swipeEdge == 0) -it / 8 else it / 8 } +
                scaleIn(initialScale = 0.96f)
        },
        predictivePopExitTransition = { swipeEdge ->
            scaleOut(
                targetScale = 0.88f,
                transformOrigin = TransformOrigin(if (swipeEdge == 0) 0.72f else 0.28f, 0.5f)
            ) + slideOutHorizontally { if (swipeEdge == 0) it / 8 else -it / 8 }
        }
    ) {
        composable<AppRoutes.Login> {
            LoginScreen(
                initialBannerError = loginBannerError,
                onLoginSuccess = { resolvedRole ->
                    loginBannerError = null
                    currentRole = resolvedRole
                    currentEmail = authRepository.getCurrentUserEmail()
                    CriticalNotificationWorkScheduler.schedule(context)
                    navController.navigateSingle(AppRoutes.Main) {
                        popUpTo<AppRoutes.Login> {
                            inclusive = true
                        }
                    }
                }
            )
        }

        composable<AppRoutes.Main> {
            val verifiedRole = currentRole
            if (verifiedRole == null) {
                LaunchedEffect(Unit) {
                    navController.navigateSingle(AppRoutes.Login) {
                        popUpTo<AppRoutes.Main> { inclusive = true }
                    }
                }
            } else {
                LaunchedEffect(verifiedRole) {
                    CriticalNotificationWorkScheduler.schedule(context)
                }
                MainScreen(
                    userRole = verifiedRole,
                    userEmail = currentEmail,
                    pendingPushPayload = pendingPushPayload,
                    onConsumePushPayload = onConsumePushPayload,
                    onLogout = {
                        CriticalNotificationWorkScheduler.cancel(context)
                        authRepository.logout()
                        currentRole = null
                        currentEmail = null
                        loginBannerError = null
                        navController.navigateSingle(AppRoutes.Login) {
                            popUpTo<AppRoutes.Main> {
                                inclusive = true
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun SessionLoadingScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.lg_sudutbulat_icon),
                contentDescription = "Logo SudutBulat",
                modifier = Modifier.size(56.dp),
                colorFilter = ColorFilter.tint(SBColor.Primary_550)
            )
            CircularProgressIndicator(
                modifier = Modifier.size(28.dp),
                strokeWidth = 2.5.dp,
                color = SBColor.Primary_550
            )
            Text(
                text = "Memverifikasi sesi akun...",
                fontSize = 13.sp,
                color = SBColor.Grey_500
            )
        }
    }
}

@Composable
private fun SessionVerificationErrorScreen(
    message: String,
    onRetry: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.lg_sudutbulat_icon),
                contentDescription = "Logo SudutBulat",
                modifier = Modifier.size(52.dp),
                colorFilter = ColorFilter.tint(SBColor.Primary_550)
            )
            Text(
                text = "Gagal Memverifikasi Sesi",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = SBColor.Grey_700,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                fontSize = 13.sp,
                color = SBColor.Grey_500,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onLogout,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(text = "Keluar", color = SBColor.Grey_700)
                }
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SBColor.Primary_550,
                        contentColor = Color.White
                    )
                ) {
                    Text(text = "Coba lagi")
                }
            }
        }
    }
}
