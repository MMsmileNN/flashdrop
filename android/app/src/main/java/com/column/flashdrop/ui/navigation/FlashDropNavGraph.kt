package com.column.flashdrop.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.column.flashdrop.feature.home.HomeScreen
import com.column.flashdrop.feature.onboarding.OnboardingPage
import com.column.flashdrop.feature.onboarding.OnboardingScreen
import com.column.flashdrop.feature.receive.ReceiveScreen
import com.column.flashdrop.feature.send.done.DoneScreen
import com.column.flashdrop.feature.send.picker.PickerScreen
import com.column.flashdrop.feature.send.radar.RadarScreen
import com.column.flashdrop.feature.send.transfer.TransferScreen
import com.column.flashdrop.feature.settings.SettingsScreen
import com.column.flashdrop.feature.history.HistoryScreen
import com.column.flashdrop.feature.splash.SplashScreen
import com.column.flashdrop.feature.send.qrconnect.QrConnectScreen
import com.column.flashdrop.feature.send.connect.ConnectionRequestScreen
import com.column.flashdrop.feature.toolbox.ToolboxScreen
import androidx.navigation.navArgument
import androidx.navigation.NavType
import androidx.lifecycle.viewmodel.compose.viewModel
import com.column.flashdrop.feature.send.transfer.TransferViewModel
import com.column.flashdrop.data.model.ConnectionType

private const val TRANSITION_DURATION = 350

@Composable
fun FlashDropNavGraph() {
    val nav = rememberNavController()
    val context = LocalContext.current
    val onboardingPrefs = context.getSharedPreferences("flashdrop_onboarding", android.content.Context.MODE_PRIVATE)

    fun finishOnboarding() {
        onboardingPrefs.edit().putBoolean("completed", true).apply()
        nav.navigate(Screen.HOME) {
            popUpTo(Screen.ONBOARDING_REACH) { inclusive = true }
        }
    }

    NavHost(
        navController = nav,
        startDestination = Screen.SPLASH,
        enterTransition = {
            fadeIn(tween(TRANSITION_DURATION)) + slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                tween(TRANSITION_DURATION),
                initialOffset = { it / 8 },
            )
        },
        exitTransition = {
            fadeOut(tween(TRANSITION_DURATION)) + slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.Start,
                tween(TRANSITION_DURATION),
                targetOffset = { -it / 8 },
            )
        },
        popEnterTransition = {
            fadeIn(tween(TRANSITION_DURATION)) + slideIntoContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                tween(TRANSITION_DURATION),
                initialOffset = { -it / 8 },
            )
        },
        popExitTransition = {
            fadeOut(tween(TRANSITION_DURATION)) + slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                tween(TRANSITION_DURATION),
                targetOffset = { it / 8 },
            )
        },
    ) {
        composable(Screen.SPLASH) {
            SplashScreen(
                onFinished = {
                    val destination = if (onboardingPrefs.getBoolean("completed", false)) {
                        Screen.HOME
                    } else {
                        Screen.ONBOARDING_REACH
                    }
                    nav.navigate(destination) {
                        popUpTo(Screen.SPLASH) { inclusive = true }
                    }
                },
            )
        }

        composable(Screen.ONBOARDING_REACH) {
            OnboardingScreen(
                page = OnboardingPage.REACH,
                onNext = { nav.navigate(Screen.ONBOARDING_PRIVACY) },
                onSkip = { finishOnboarding() },
            )
        }

        composable(Screen.ONBOARDING_PRIVACY) {
            OnboardingScreen(
                page = OnboardingPage.PRIVACY,
                onNext = { nav.navigate(Screen.ONBOARDING_SPEED) },
                onSkip = { finishOnboarding() },
            )
        }

        composable(Screen.ONBOARDING_SPEED) {
            OnboardingScreen(
                page = OnboardingPage.SPEED,
                onNext = { finishOnboarding() },
                onSkip = { finishOnboarding() },
            )
        }

        composable(Screen.HOME) {
            HomeScreen(
                onSendClick = { nav.navigate(Screen.PICKER) },
                onReceiveClick = { nav.navigate(Screen.RECEIVE_STANDBY) },
                onToolboxClick = { nav.navigate(Screen.TOOLBOX) },
                onHistoryClick = { nav.navigate(Screen.HISTORY) },
                onSettingsClick = { nav.navigate(Screen.SETTINGS) },
                onQrScanClick = { nav.navigate(Screen.QR_CONNECT) },
            )
        }

        composable(Screen.PICKER) {
            PickerScreen(
                onBack = { nav.popBackStack() },
                onNext = { nav.navigate(Screen.RADAR) },
            )
        }

        composable(Screen.RADAR) {
            RadarScreen(
                onBack = { nav.popBackStack() },
                onDeviceSelected = { device ->
                    when (device.connectionType) {
                        ConnectionType.WIFI_DIRECT, ConnectionType.HOTSPOT, ConnectionType.QR -> {
                            if (device.wsUrl.isNullOrEmpty()) {
                                nav.navigate(Screen.TRANSFER_SIMPLE)
                            } else {
                                nav.navigate(Screen.transferRoute(device.wsUrl, device.name))
                            }
                        }
                        ConnectionType.BLUETOOTH, null -> nav.navigate(
                            Screen.connectionRequestRoute(
                                device.name,
                                device.connectionType?.name ?: "UNKNOWN",
                            )
                        )
                    }
                },
                onQrConnect = { nav.navigate(Screen.QR_CONNECT) },
            )
        }

        composable(
            route = Screen.CONNECTION_REQUEST,
            arguments = listOf(
                navArgument("name") { type = NavType.StringType; defaultValue = "" },
                navArgument("type") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            val deviceName = java.net.URLDecoder.decode(entry.arguments?.getString("name") ?: "", "UTF-8")
            val connectionType = java.net.URLDecoder.decode(entry.arguments?.getString("type") ?: "", "UTF-8")
            ConnectionRequestScreen(
                deviceName = deviceName,
                connectionType = connectionType,
                onBack = { nav.popBackStack() },
            )
        }

        composable(Screen.QR_CONNECT) {
            QrConnectScreen(
                onBack = { nav.popBackStack() },
                onConnected = { wsUrl, peerName ->
                    nav.navigate(Screen.transferRoute(wsUrl, peerName)) { popUpTo(Screen.HOME) }
                },
            )
        }

        composable(
            route = Screen.TRANSFER,
            arguments = listOf(
                navArgument("ws") { type = NavType.StringType; defaultValue = "" },
                navArgument("peer") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            val wsUrl = java.net.URLDecoder.decode(entry.arguments?.getString("ws") ?: "", "UTF-8")
            val peerName = java.net.URLDecoder.decode(entry.arguments?.getString("peer") ?: "", "UTF-8")
            val vm: TransferViewModel = viewModel()
            if (wsUrl.isNotEmpty()) {
                androidx.compose.runtime.LaunchedEffect(wsUrl) {
                    vm.connectAndListen(wsUrl, peerName)
                }
            }
            TransferScreen(
                onBack = { vm.disconnect(); nav.popBackStack() },
                onComplete = { vm.disconnect(); nav.navigate(Screen.HOME) { popUpTo(Screen.HOME) { inclusive = true } } },
                viewModel = vm,
            )
        }

        composable(Screen.TRANSFER_SIMPLE) {
            TransferScreen(
                onBack = { nav.popBackStack() },
                onComplete = { nav.navigate(Screen.DONE) { popUpTo(Screen.HOME) } },
            )
        }

        composable(Screen.DONE) {
            DoneScreen(
                onHome = { nav.navigate(Screen.HOME) { popUpTo(Screen.HOME) { inclusive = true } } },
                onSendMore = { nav.navigate(Screen.PICKER) { popUpTo(Screen.HOME) } },
            )
        }

        composable(Screen.RECEIVE_STANDBY) {
            ReceiveScreen(onBack = { nav.popBackStack() })
        }

        composable(Screen.TOOLBOX) {
            ToolboxScreen(onBack = { nav.popBackStack() })
        }

        composable(Screen.HISTORY) {
            HistoryScreen(
                onBack = { nav.popBackStack() },
                onHomeClick = { nav.navigate(Screen.HOME) { popUpTo(Screen.HOME) { inclusive = true } } },
                onSettingsClick = { nav.navigate(Screen.SETTINGS) },
            )
        }

        composable(Screen.SETTINGS) {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onHomeClick = { nav.navigate(Screen.HOME) { popUpTo(Screen.HOME) { inclusive = true } } },
                onHistoryClick = { nav.navigate(Screen.HISTORY) },
            )
        }
    }
}
