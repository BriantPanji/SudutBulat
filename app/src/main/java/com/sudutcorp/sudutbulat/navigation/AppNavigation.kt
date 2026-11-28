package com.sudutcorp.sudutbulat.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.sudutcorp.sudutbulat.core.ui.theme.SBColor
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.model.Role
import com.sudutcorp.sudutbulat.feature.auth.LoginScreen

internal val SmoothSlideEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Wraps sub-screen destinations so Predictive Back & transition animations continuously
 * round screen corners (0.dp -> 32.dp) and apply a soft shadow/border in lockstep with
 * the gesture progress, eliminating harsh 90-degree sharp corners on white-over-white screens.
 */
@Composable
internal fun AnimatedContentScope.PredictiveBackScreenContainer(
    content: @Composable () -> Unit
) {
    val cornerRadius by transition.animateDp(label = "ScreenCornerRadius") { state ->
        if (state == EnterExitState.Visible) 0.dp else 32.dp
    }
    val shadowElevation by transition.animateDp(label = "ScreenShadowElevation") { state ->
        if (state == EnterExitState.Visible) 0.dp else 18.dp
    }
    val borderStroke = if (cornerRadius > 0.5.dp) BorderStroke(1.dp, SBColor.Grey_100) else null

    Surface(
        modifier = Modifier.fillMaxSize(),
        shape = RoundedCornerShape(cornerRadius),
        color = Color.White,
        shadowElevation = shadowElevation,
        border = borderStroke
    ) {
        content()
    }
}

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    userRole: Role? = null,
    authRepository: AuthRepository = remember { AuthRepository() }
) {
    var currentRole by rememberSaveable {
        mutableStateOf(userRole ?: authRepository.getInitialRole())
    }
    var currentEmail by rememberSaveable {
        mutableStateOf(authRepository.getCurrentUserEmail())
    }

    LaunchedEffect(userRole) {
        if (userRole != null) {
            currentRole = userRole
        } else if (authRepository.isUserLoggedIn()) {
            currentEmail = authRepository.getCurrentUserEmail()
            authRepository.fetchCurrentUserRole { resolvedRole ->
                currentRole = resolvedRole
            }
        }
    }

    val startDestination = remember {
        if (authRepository.isUserLoggedIn()) AppRoutes.Main else AppRoutes.Login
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
                onLoginSuccess = { resolvedRole ->
                    currentRole = resolvedRole
                    currentEmail = authRepository.getCurrentUserEmail()
                    navController.navigateSingle(AppRoutes.Main) {
                        popUpTo<AppRoutes.Login> {
                            inclusive = true
                        }
                    }
                }
            )
        }

        composable<AppRoutes.Main> {
            MainScreen(
                userRole = currentRole,
                userEmail = currentEmail,
                onLogout = {
                    authRepository.logout()
                    currentEmail = null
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
