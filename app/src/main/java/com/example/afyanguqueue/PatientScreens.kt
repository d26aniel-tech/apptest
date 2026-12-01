package com.example.afyanguqueue

import android.util.Log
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.decodeRecord
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MyAppointmentsScreen(
    onBack: () -> Unit,
    onOpenQueue: (Appointment) -> Unit
) {
    var showUpcoming by remember { mutableStateOf(true) }
    var appointments by remember { mutableStateOf<List<Appointment>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(showUpcoming, refreshKey) {
        loading = true
        error = null
        val uid = supabase.auth.currentUserOrNull()?.id
        if (uid == null) {
            error = "Not signed in"
            loading = false
            return@LaunchedEffect
        }
        try {
            appointments = supabase.from("appointments").select {
                filter {
                    eq("patient_id", uid)
                    if (showUpcoming) eq("status", "upcoming") else neq("status", "upcoming")
                }
                order("created_at", Order.DESCENDING)
            }.decodeList<Appointment>()
        } catch (e: Exception) {
            error = "Could not load: ${e.message}"
        }
        loading = false
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("My appointments", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = showUpcoming,
                onClick = { showUpcoming = true },
                label = { Text("Upcoming") }
            )
            FilterChip(
                selected = !showUpcoming,
                onClick = { showUpcoming = false },
                label = { Text("Past") }
            )
        }

        Spacer(Modifier.height(12.dp))

        when {
            loading -> Text("Loading...")
            error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
            appointments.isEmpty() -> Text("Nothing here yet.")
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(appointments) { a ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = showUpcoming) { onOpenQueue(a) }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(a.doctorName, style = MaterialTheme.typography.titleMedium)
                            Text("${a.date} at ${a.timeSlot}")
                            Text("Queue number: #${a.queueNumber}")
                            Text("Status: ${a.status}", style = MaterialTheme.typography.bodySmall)
                            if (showUpcoming) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onOpenQueue(a) }) { Text("Live queue") }
                                    OutlinedButton(onClick = {
                                        scope.launch {
                                            try {
                                                supabase.from("appointments").update({
                                                    set("status", "cancelled")
                                                }) {
                                                    filter { eq("id", a.id) }
                                                }
                                                refreshKey++
                                            } catch (e: Exception) {
                                                error = "Cancel failed: ${e.message}"
                                            }
                                        }
                                    }) { Text("Cancel") }
                                }
                            }
                        }
                    }
                }
            }
        }

        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
    }
}

@Composable
fun QueueStatusScreen(appointment: Appointment, onBack: () -> Unit) {
    var nowServing by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf("Connecting...") }
    val myNumber = appointment.queueNumber

    LaunchedEffect(appointment.doctorId, appointment.date) {
        val channel = supabase.channel("queue-${appointment.doctorId}")
        // 1. Describe what to listen for (must happen BEFORE subscribe)
        val changes = channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
            table = "queue_status"
            filter("doctor_id", FilterOperator.EQ, appointment.doctorId)
        }
        launch {
            changes.collect { action ->
                val row = action.decodeRecord<QueueStatus>()
                if (row.date == appointment.date) {
                    nowServing = row.nowServing
                    Log.d("AfyaQueue", "Realtime update: nowServing=${row.nowServing}")
                }
            }
        }
        try {
            // 2. Open the live connection
            channel.subscribe(blockUntilSubscribed = true)
            status = "Live"

            // 3. Realtime announces changes only, so read the current value once
            val current = supabase.from("queue_status").select {
                filter {
                    eq("doctor_id", appointment.doctorId)
                    eq("date", appointment.date)
                }
            }.decodeSingleOrNull<QueueStatus>()
            if (current != null) nowServing = current.nowServing

            awaitCancellation()   // stay subscribed until the screen closes
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            status = "Connection problem: ${e.message}"
            Log.e("AfyaQueue", "Queue subscription failed", e)
        } finally {
            // Always detach when the screen closes
            withContext(NonCancellable) { supabase.realtime.removeChannel(channel) }
        }
    }

    val ahead = (myNumber - nowServing - 1).coerceAtLeast(0)

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(appointment.doctorName, style = MaterialTheme.typography.headlineSmall)
        Text("${appointment.date} at ${appointment.timeSlot}")
        Spacer(Modifier.height(24.dp))

        Text("Your number", style = MaterialTheme.typography.bodyMedium)
        Text("#$myNumber", style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Now serving: $nowServing", style = MaterialTheme.typography.titleMedium)
                Text("Ahead of you: $ahead ${if (ahead == 1) "person" else "people"}")
                // Simple estimate: about 5 minutes per patient
                Text("Estimated wait: about ${ahead * 5} minutes")
            }
        }

        if (nowServing >= myNumber) {
            Spacer(Modifier.height(16.dp))
            Text(
                "It's your turn. Please proceed to the doctor's office.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(8.dp))
        Text("Status: $status", style = MaterialTheme.typography.bodySmall)

        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
    }
}