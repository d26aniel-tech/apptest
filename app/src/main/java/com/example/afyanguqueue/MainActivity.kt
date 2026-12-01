package com.example.afyanguqueue

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AfyaApp()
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
        // Staff and patients get different home screens
        screen = if (profile?.role == "staff") "staff" else "home"
    }

    // On start: restore a saved session if there is one
    LaunchedEffect(Unit) {
        supabase.auth.awaitInitialization()
        goHome()
    }

    when (screen) {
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
            },
            onMyAppointments = { screen = "myAppointments" },
            onAddDoctor = { screen = "addDoctor" },
            onLogout = {
                scope.launch {
                    supabase.auth.signOut()
                    screen = "login"
                }
            }
        )

        "staff" -> StaffHomeScreen(
            profile = profile,
            onAddDoctor = { screen = "addDoctor" },
            onLogout = {
                scope.launch {
                    supabase.auth.signOut()
                    screen = "login"
                }
            }
        )

        "addDoctor" -> AddDoctorScreen(
            onDone = { screen = if (profile?.role == "staff") "staff" else "home" }
        )

        "booking" -> {
            val doctor = selectedDoctor
            if (doctor != null) {
                BookingScreen(doctor = doctor, onBack = { screen = "home" })
            } else {
                screen = "home"
            }
        }

        "myAppointments" -> MyAppointmentsScreen(
            onBack = { screen = "home" },
            onOpenQueue = { appointment ->
                selectedAppointment = appointment
                screen = "queue"
            }
        )

        "queue" -> {
            val appointment = selectedAppointment
            if (appointment != null) {
                QueueStatusScreen(
                    appointment = appointment,
                    onBack = { screen = "myAppointments" }
                )
            } else {
                screen = "home"
            }
        }
    }
}