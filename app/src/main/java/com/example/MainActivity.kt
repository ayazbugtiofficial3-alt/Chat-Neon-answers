package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.firebase.configureAppCheck
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.NeonSplashScreen
import com.example.ui.theme.NeonChatTheme
import com.example.ui.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandated App Check configuration with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        // STEP 2: Initialize UI with full-screen Splash on launch and persistent global AppThemeMode
        setContent {
            val viewModel: ChatViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            var isSplashVisible by rememberSaveable { mutableStateOf(true) }

            NeonChatTheme(themeMode = uiState.appThemeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ChatScreen(viewModel = viewModel)

                    AnimatedVisibility(
                        visible = isSplashVisible,
                        enter = fadeIn(),
                        exit = fadeOut(animationSpec = tween(durationMillis = 180))
                    ) {
                        NeonSplashScreen(
                            onSplashFinished = { isSplashVisible = false }
                        )
                    }
                }
            }
        }
    }
}
