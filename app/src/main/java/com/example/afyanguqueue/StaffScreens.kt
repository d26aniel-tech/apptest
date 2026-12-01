package com.example.afyanguqueue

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate

@Composable
fun StaffHomeScreen(
    profile: Profile?,
    onAddDoctor: () -> Unit,
    onLogout: () -> Unit
) {
    val today = remember { LocalDate.now().toString() }
    var doctors by remember { mutableStateOf<List<Doctor>>(emptyList()) }
    var queues by remember { mutableStateOf<List<QueueStatus>>(emptyList()) }
    var appointments by remember { mutableStateOf<List<Appointment>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var callingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refreshKey) {
        try {
            doctors = supabase.from("doctors").select().decodeList<Doctor>()
            queues = supabase.from("queue_status").select {
                filter { eq("date", today) }
            }.decodeList<QueueStatus>()
            appointments = supabase.from("appointments").select {
                filter { eq("date", today) }
                order("queue_number", Order.ASCENDING)
            }.decodeList<Appointment>()
            error = null
        } catch (e: Exception) {
            error = "Could not load: ${e.message}"
        }
        loading = false
    }

    val waitingTotal = queues.sumOf { (it.lastIssuedNumber - it.nowServing).coerceAtLeast(0) }
    val bookedToday = appointments.count { it.status != "cancelled" }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Staff: ${profile?.name ?: ""}", style = MaterialTheme.typography.headlineSmall)
            Text("Today's queue ($today)", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAddDoctor) { Text("Add doctor") }
                OutlinedButton(onClick = { refreshKey++ }) { Text("Refresh") }
                OutlinedButton(onClick = onLogout) { Text("Log out") }
            }
            Spacer(Modifier.height(8.dp))
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Booked today: $bookedToday")
                    Text("Waiting now: $waitingTotal")
                }
            }
            message?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.primary)
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            if (loading) Text("Loading...")
        }

        item { Text("Doctors", style = MaterialTheme.typography.titleMedium) }

        items(doctors) { doctor ->
            val q = queues.find { it.doctorId == doctor.id }
            val issued = q?.lastIssuedNumber ?: 0
            val serving = q?.nowServing ?: 0
            val waiting = (issued - serving).coerceAtLeast(0)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(doctor.name, style = MaterialTheme.typography.titleMedium)
                    Text(doctor.specialty, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Text("Issued: $issued   Now serving: $serving   Waiting: $waiting")
                    Spacer(Modifier.height(8.dp))
                    Button(
                        enabled = waiting > 0 && callingId == null,
                        onClick = {
                            scope.launch {
                                callingId = doctor.id
                                message = null
                                try {
                                    val result = supabase.postgrest.rpc(
                                        "call_next_patient",
                                        buildJsonObject {
                                            put("p_doctor_id", doctor.id)
                                            put("p_date", today)
                                        }
                                    )
                                    message = "${doctor.name}: now serving #${result.decodeAs<Int>()}"
                                    refreshKey++
                                } catch (e: Exception) {
                                    error = "Could not call next: ${e.message}"
                                }
                                callingId = null
                            }
                        }
                    ) { Text(if (callingId == doctor.id) "Calling..." else "Call next patient") }
                }
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text("Today's appointments", style = MaterialTheme.typography.titleMedium)
            if (appointments.isEmpty() && !loading) Text("No appointments today.")
        }

        items(appointments) { a ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("#${a.queueNumber}  ${a.patientName}", style = MaterialTheme.typography.titleSmall)
                    Text("${a.doctorName} · ${a.timeSlot} · ${a.status}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}