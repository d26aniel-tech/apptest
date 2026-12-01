package com.example.afyanguqueue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    profile: Profile?,
    onDoctorClick: (Doctor) -> Unit,
    onMyAppointments: () -> Unit,
    onAddDoctor: () -> Unit,
    onLogout: () -> Unit
) {
    var doctors by remember { mutableStateOf<List<Doctor>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            doctors = supabase.from("doctors").select().decodeList<Doctor>()
        } catch (e: Exception) {
            error = "Could not load doctors: ${e.message}"
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Hello, ${profile?.name ?: ""}", style = MaterialTheme.typography.headlineSmall)
        Text("Role: ${profile?.role ?: "unknown"}", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (profile?.role == "staff") {
                Button(onClick = onAddDoctor) { Text("Add doctor") }
            } else {
                Button(onClick = onMyAppointments) { Text("My appointments") }
            }
            OutlinedButton(onClick = onLogout) { Text("Log out") }
        }

        Spacer(Modifier.height(16.dp))
        Text("Doctors & services", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))

        when {
            loading -> Text("Loading...")
            error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
            doctors.isEmpty() -> Text("No doctors yet.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(doctors) { doctor ->
                    DoctorCard(doctor, onClick = { onDoctorClick(doctor) })
                }
            }
        }
    }
}

@Composable
fun DoctorCard(doctor: Doctor, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(doctor.name, style = MaterialTheme.typography.titleMedium)
            Text(doctor.specialty, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Slots: ${if (doctor.availableSlots.isEmpty()) "none" else doctor.availableSlots.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun AddDoctorScreen(onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var specialty by remember { mutableStateOf("") }
    var slots by remember { mutableStateOf("09:00, 09:30, 10:00, 10:30") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Add doctor / service", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("Name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = specialty, onValueChange = { specialty = it },
            label = { Text("Specialty (e.g. General Practice)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = slots, onValueChange = { slots = it },
            label = { Text("Time slots, separated by commas") },
            modifier = Modifier.fillMaxWidth()
        )

        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(16.dp))
        Button(
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val nameText = name.trim()
                val specialtyText = specialty.trim()
                val slotList = slots.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                if (nameText.isEmpty() || specialtyText.isEmpty() || slotList.isEmpty()) {
                    error = "Fill in the name, specialty and at least one time slot"
                    return@Button
                }
                scope.launch {
                    loading = true
                    error = null
                    try {
                        supabase.from("doctors").insert(
                            NewDoctor(nameText, specialtyText, slotList)
                        )
                        onDone()
                    } catch (e: Exception) {
                        error = "Could not save: ${e.message}"
                    }
                    loading = false
                }
            }
        ) { Text(if (loading) "Saving..." else "Save") }

        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }
}