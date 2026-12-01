package com.safeband.presentation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
<<<<<<< HEAD
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safeband.R
import com.safeband.presentation.contacts.ContactsRoute
import com.safeband.presentation.dashboard.DashboardScreen
import com.safeband.presentation.dashboard.DashboardViewModel
import com.safeband.presentation.heartrate.HeartRateScreen
import com.safeband.presentation.heartrate.HeartRateViewModel
import com.safeband.presentation.history.HistoryRoute
import com.safeband.presentation.settings.SettingsRoute
=======
import androidx.compose.material3.Text
>>>>>>> dc207ed (feat: error compilaction)
import com.safeband.presentation.theme.SafeBandTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SafeBandTheme {
<<<<<<< HEAD
                SafeBandApp()
=======
                Text("SafeBand")
>>>>>>> dc207ed (feat: error compilaction)
            }
        }
    }

    companion object {
<<<<<<< HEAD
        const val EXTRA_FALL_KEY = "extra_fall_key"
    }
}

private enum class MainDestination {
    Dashboard,
    HeartRate,
    History,
    Contacts,
    Settings,
}

@Composable
private fun SafeBandApp() {
    var selected by rememberSaveable { mutableStateOf(MainDestination.Dashboard) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = selected == destination.destination,
                        onClick = { selected = destination.destination },
                        icon = {
                            Icon(destination.icon, contentDescription = stringResource(destination.label))
                        },
                        label = { Text(stringResource(destination.label)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        val modifier = Modifier.padding(innerPadding)
        when (selected) {
            MainDestination.Dashboard -> {
                val viewModel: DashboardViewModel = hiltViewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                DashboardScreen(
                    state = state,
                    onConfirmOk = viewModel::confirmOk,
                    onCancelFalseAlarm = viewModel::cancelFalseAlarm,
                    onRequestHelp = viewModel::requestHelp,
                    onClearDispatchResult = viewModel::clearDispatchResult,
                    modifier = modifier,
                )
            }
            MainDestination.HeartRate -> {
                val viewModel: HeartRateViewModel = hiltViewModel()
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                HeartRateScreen(state = state, modifier = modifier)
            }
            MainDestination.History -> HistoryRoute(modifier = modifier)
            MainDestination.Contacts -> ContactsRoute(modifier = modifier)
            MainDestination.Settings -> SettingsRoute(modifier = modifier)
        }
    }
}

private data class NavigationDestination(
    val destination: MainDestination,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val label: Int,
)

private val NavigationDestination.entries: List<NavigationDestination>
    get() = listOf(
        NavigationDestination(MainDestination.Dashboard, Icons.Filled.Home, R.string.nav_dashboard),
        NavigationDestination(MainDestination.HeartRate, Icons.Filled.Favorite, R.string.nav_heart),
        NavigationDestination(MainDestination.History, Icons.Filled.History, R.string.nav_history),
        NavigationDestination(MainDestination.Contacts, Icons.Filled.People, R.string.nav_contacts),
        NavigationDestination(MainDestination.Settings, Icons.Filled.Settings, R.string.nav_settings),
    )
=======
        const val EXTRA_FALL_KEY = "com.safeband.extra.FALL_KEY"
    }
}
>>>>>>> dc207ed (feat: error compilaction)
