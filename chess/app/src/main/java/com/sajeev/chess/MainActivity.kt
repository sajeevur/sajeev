package com.sajeev.chess

import android.graphics.Color as AColor
import android.os.Bundle
import android.view.HapticFeedbackConstants
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.sajeev.chess.data.Appearance
import com.sajeev.chess.game.Haptic
import com.sajeev.chess.ui.ProvideChessTheme
import com.sajeev.chess.ui.ThemedBackground
import com.sajeev.chess.ui.screens.GameScreen
import com.sajeev.chess.ui.screens.HistoryScreen
import com.sajeev.chess.ui.screens.HomeScreen
import com.sajeev.chess.ui.screens.NewGameScreen
import com.sajeev.chess.ui.screens.ReviewScreen
import com.sajeev.chess.ui.screens.SettingsScreen
import com.sajeev.chess.ui.screens.ThemesScreen
import com.sajeev.chess.ui.screens.TutorialScreen
import com.sajeev.chess.ui.theme.Themes

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { ChessApp(vm, this) }
    }

    override fun onStart() {
        super.onStart()
        vm.onAppForeground()
    }

    override fun onStop() {
        vm.onAppBackground()
        super.onStop()
    }
}

@Composable
fun ChessApp(vm: AppViewModel, activity: ComponentActivity) {
    val ctx = LocalContext.current
    val dark = when (vm.settings.appearance) {
        Appearance.SYSTEM -> isSystemInDarkTheme()
        Appearance.LIGHT -> false
        Appearance.DARK -> true
    }
    val dynamic = remember(dark) { if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx) }
    val theme = remember(vm.settings.theme, dark, dynamic) { Themes.build(vm.settings.theme, dark, dynamic) }

    LaunchedEffect(theme.dark) {
        val style = if (theme.dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    val view = LocalView.current
    LaunchedEffect(Unit) {
        vm.haptics.collect { h ->
            view.performHapticFeedback(
                when (h) {
                    Haptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
                    Haptic.CAPTURE -> HapticFeedbackConstants.KEYBOARD_TAP
                    Haptic.CHECK -> HapticFeedbackConstants.CONTEXT_CLICK
                    Haptic.END -> HapticFeedbackConstants.CONFIRM
                    Haptic.REJECT -> HapticFeedbackConstants.REJECT
                }
            )
        }
    }

    ProvideChessTheme(theme, dynamic) {
        ThemedBackground {
            BackHandler(enabled = vm.stack.size > 1) { vm.back() }
            AnimatedContent(
                targetState = vm.screen,
                transitionSpec = { (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.98f)) togetherWith fadeOut(tween(150)) },
                label = "screen",
            ) { screen ->
                when (screen) {
                    Screen.Home -> HomeScreen(vm)
                    is Screen.NewGame -> NewGameScreen(vm, screen.mode)
                    Screen.Play -> GameScreen(vm)
                    Screen.Settings -> SettingsScreen(vm)
                    Screen.Themes -> ThemesScreen(vm)
                    Screen.History -> HistoryScreen(vm)
                    is Screen.Review -> ReviewScreen(vm, screen.record)
                    Screen.Tutorial -> TutorialScreen(vm)
                }
            }
        }
    }
}
