package io.github.andrics.chinesewriting

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.andrics.chinesewriting.navigation.Navigator
import io.github.andrics.chinesewriting.ui.App

/** Keeps the navigation, and with it a half-written character, across rotation. */
class MainViewModel(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    val container = (application as ChineseWritingApplication).container
    val navigator = Navigator(saved[NAVIGATION])

    fun saveNavigation() {
        saved[NAVIGATION] = navigator.save()
    }

    private companion object {
        const val NAVIGATION = "navigation"
    }
}

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val navigation by viewModel.navigator.state.collectAsStateWithLifecycle()
            BackHandler(enabled = navigation.canGoBack) { viewModel.navigator.back() }
            App(viewModel.container, viewModel.navigator)
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) viewModel.container.backUp()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        viewModel.saveNavigation()
        super.onSaveInstanceState(outState)
    }
}
