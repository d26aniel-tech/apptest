package com.example.afyanguqueue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AfyaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                        AfyaApp()
                    }
                }
            }
        }
    }
}

@Composable
fun AfyaApp() {
    var screen by remember { mutableStateOf("loading") }
    var profile by remember { mutableStateOf<Profile?>(null) }
    var selectedDoctor by remember { mutableStateOf<Doctor?>(null) }
    var selectedAppointment by remember { mutableStateOf<Appointment?>(null) }
    val scope = rememberCoroutineScope()

    fun homeScreen(): String = when (profile?.role) {
        "admin" -> "admin"
        "staff" -> "staff"
        else -> "home"
    }

    suspend fun goHome() {
        val uid = supabase.auth.currentUserOrNull()?.id
        if (uid == null) {
            screen = "login"
            return
        }
        profile = try {
            supabase.from("profiles")
                .select { filter { eq("id", uid) } }
                .decodeSingle<Profile>()
        } catch (e: Exception) {
            null
        }
        screen = homeScreen()
    }

    fun logout() {
        scope.launch {
            supabase.auth.signOut()
            profile = null
            screen = "login"
        }
    }

    // On start: restore a saved session if there is one
    LaunchedEffect(Unit) {
        supabase.auth.awaitInitialization()
        goHome()
    }

    // System Back button: go to the previous screen instead of closing the app
    BackHandler(
        enabled = screen in listOf(
            "register", "addDoctor", "booking", "queue", "appointments", "profile"
        )
    ) {
        screen = when (screen) {
            "register" -> "login"
            "addDoctor" -> homeScreen()
            "booking" -> "home"
            "queue" -> "appointments"
            "appointments", "profile" -> "home"
            else -> screen
        }
    }

    val showTabs = screen in listOf("home", "appointments", "profile")

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            Crossfade(targetState = screen, label = "screen") { current ->
                when (current) {
                    "loading" -> Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center
                    ) { Text("Loading...", modifier = Modifier.padding(24.dp)) }

                    "login" -> LoginScreen(
                        onLoggedIn = { scope.launch { goHome() } },
                        onGoRegister = { screen = "register" }
                    )

                    "register" -> RegisterScreen(
                        onRegistered = { scope.launch { goHome() } },
                        onBack = { screen = "login" }
                    )

                    "home" -> HomeScreen(
                        profile = profile,
                        onDoctorClick = { doctor ->
                            selectedDoctor = doctor
                            screen = "booking"
                        }
                    )

                    "appointments" -> MyAppointmentsScreen(
                        onBack = { screen = "home" },
                        onOpenQueue = { appointment ->
                            selectedAppointment = appointment
                            screen = "queue"
                        }
                    )

                    "profile" -> ProfileScreen(
                        profile = profile,
                        onLogout = { logout() }
                    )

                    "staff" -> StaffHomeScreen(
                        profile = profile,
                        onAddDoctor = { screen = "addDoctor" },
                        onLogout = { logout() }
                    )

                    "admin" -> AdminHomeScreen(
                        profile = profile,
                        onAddDoctor = { screen = "addDoctor" },
                        onLogout = { logout() }
                    )

                    "addDoctor" -> AddDoctorScreen(onDone = { screen = homeScreen() })

                    "booking" -> {
                        val doctor = selectedDoctor
                        if (doctor != null) {
                            BookingScreen(
                                doctor = doctor,
                                onBack = { screen = "home" },
                                onTrackQueue = { appointment ->
                                    selectedAppointment = appointment
                                    screen = "queue"
                                }
                            )
                        } else {
                            LaunchedEffect(Unit) { screen = "home" }
                        }
                    }

                    "queue" -> {
                        val appointment = selectedAppointment
                        if (appointment != null) {
                            QueueStatusScreen(
                                appointment = appointment,
                                onBack = { screen = "appointments" }
                            )
                        } else {
                            LaunchedEffect(Unit) { screen = "home" }
                        }
                    }

                    else -> {}
                }
            }
        }

        // Bottom bar: patients only, on the three main tabs
        if (showTabs) {
            NavigationBar(
                containerColor = Color.White,
                windowInsets = WindowInsets(0, 0, 0, 0)
            ) {
                val colors = NavigationBarItemDefaults.colors(
                    indicatorColor = AfyaColors.Mint,
                    selectedIconColor = AfyaColors.PineDark,
                    selectedTextColor = AfyaColors.PineDark
                )
                NavigationBarItem(
                    selected = screen == "home",
                    onClick = { screen = "home" },
                    icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                    label = { Text("Home") },
                    colors = colors
                )
                NavigationBarItem(
                    selected = screen == "appointments",
                    onClick = { screen = "appointments" },
                    icon = { Icon(Icons.Outlined.DateRange, contentDescription = null) },
                    label = { Text("Appointments") },
                    colors = colors
                )
                NavigationBarItem(
                    selected = screen == "profile",
                    onClick = { screen = "profile" },
                    icon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    label = { Text("Profile") },
                    colors = colors
                )
            }
        }
    }
}