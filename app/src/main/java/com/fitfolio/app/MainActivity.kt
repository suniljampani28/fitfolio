package com.fitfolio.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.fitfolio.app.analytics.AnalyticsScreen
import com.fitfolio.app.bca.BodyScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.fitfolio.app.gym.GymScreen
import com.fitfolio.app.profile.ProfileForm
import com.fitfolio.app.profile.ProfileStore
import com.fitfolio.app.settings.SettingsScreen
import com.fitfolio.app.ui.theme.FitfolioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FitfolioTheme {
                val profileStore = remember { ProfileStore(this) }
                var hasProfile by remember { mutableStateOf(profileStore.load() != null) }
                if (!hasProfile) {
                    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                        ProfileForm(
                            initial = null,
                            onSave = {
                                profileStore.save(it)
                                hasProfile = true
                            },
                            onCancel = null,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                } else {
                    MainTabs()
                }
            }
        }
    }
}

@Composable
private fun MainTabs() {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                icon = { Icon(Icons.Filled.FitnessCenter, contentDescription = null) },
                                label = { Text("Workout") }
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                icon = { Icon(Icons.Filled.MonitorWeight, contentDescription = null) },
                                label = { Text("Body") }
                            )
                            NavigationBarItem(
                                selected = tab == 2,
                                onClick = { tab = 2 },
                                icon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                                label = { Text("Analytics") }
                            )
                            NavigationBarItem(
                                selected = tab == 3,
                                onClick = { tab = 3 },
                                icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                label = { Text("Settings") }
                            )
                        }
                    }
                ) { innerPadding ->
                    val m = Modifier.padding(innerPadding)
                    when (tab) {
                        0 -> GymScreen(m)
                        1 -> BodyScreen(m)
                        2 -> AnalyticsScreen(m)
                        else -> SettingsScreen(m)
                    }
                }
}
