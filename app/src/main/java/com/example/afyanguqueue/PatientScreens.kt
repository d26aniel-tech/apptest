package com.example.afyanguqueue

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------- My appointments ----------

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
    var toCancel by remember { mutableStateOf<Appointment?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(showUpcoming, refreshKey) {
        loading = true
        error = null
        val uid = supabase.auth.currentUserOrNull()?.id
        if (uid == null) {
            error = "You're signed out. Log in again."
            loading = false
            return@LaunchedEffect
        }
        try {
            val direction = if (showUpcoming) Order.ASCENDING else Order.DESCENDING
            appointments = supabase.from("appointments").select {
                filter {
                    eq("patient_id", uid)
                    if (showUpcoming) eq("status", "upcoming") else neq("status", "upcoming")
                }
                order("date", direction)
                order("time_slot", direction)
            }.decodeList<Appointment>()
        } catch (e: Exception) {
            error = "Could not load your appointments. Check your connection."
        }
        loading = false
    }

    toCancel?.let { a ->
        AlertDialog(
            onDismissRequest = { toCancel = null },
            title = { Text("Cancel this visit?") },
            text = {
                Text(
                    "${a.doctorName}, ${prettyDate(a.date)} at ${a.timeSlot}. " +
                            "You will lose queue number #${a.queueNumber}."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            supabase.from("appointments").update({
                                set("status", "cancelled")
                            }) {
                                filter { eq("id", a.id) }
                            }
                            refreshKey++
                        } catch (e: Exception) {
                            error = "Could not cancel. Try again."
                        }
                        toCancel = null
                    }
                }) { Text("Cancel visit", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { toCancel = null }) { Text("Keep it") }
            }
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
        TextButton(onClick = onBack) { Text("Back") }
        Text("My appointments", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(14.dp))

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
        Spacer(Modifier.height(14.dp))

        when {
            loading -> Text("Loading...", color = MaterialTheme.colorScheme.onSurfaceVariant)
            error != null -> Column {
                Text(error!!, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { refreshKey++ }) { Text("Try again") }
            }
            appointments.isEmpty() -> AfyaCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (showUpcoming) "No upcoming visits" else "Nothing in your history yet",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    if (showUpcoming) "Go back and pick a doctor to book your next visit."
                    else "Finished and cancelled visits will show up here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(appointments) { a ->
                    AppointmentCard(
                        a = a,
                        upcoming = showUpcoming,
                        onOpen = { onOpenQueue(a) },
                        onCancel = { toCancel = a }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppointmentCard(
    a: Appointment,
    upcoming: Boolean,
    onOpen: () -> Unit,
    onCancel: () -> Unit
) {
    AfyaCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = if (upcoming) onOpen else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(a.doctorName, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${prettyDate(a.date)} at ${a.timeSlot}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                StatusPill(a.status)
            }
            Text(
                "#${a.queueNumber}",
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace),
                color = AfyaColors.PineDark
            )
        }
        if (upcoming) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpen,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                ) { Text("Live queue") }
                OutlinedButton(
                    onClick = onCancel,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.weight(1f)
                ) { Text("Cancel visit") }
            }
        }
    }
}

@Composable
private fun StatusPill(status: String) {
    val (bg, fg, label) = when (status) {
        "upcoming" -> Triple(AfyaColors.Mint, AfyaColors.PineDark, "Upcoming")
        "completed" -> Triple(AfyaColors.Mist, AfyaColors.Muted, "Done")
        else -> Triple(Color(0xFFFBE4E1), AfyaColors.Coral, "Cancelled")
    }
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = fg
        )
    }
}

// ---------- Live queue ----------

@Composable
fun QueueStatusScreen(appointment: Appointment, onBack: () -> Unit) {
    var nowServing by remember { mutableIntStateOf(0) }
    var connection by remember { mutableStateOf("connecting") } // connecting | live | offline
    val myNumber = appointment.queueNumber

    LaunchedEffect(appointment.doctorId, appointment.date) {
        // Read the current number from the database (realtime only announces changes)
        suspend fun refresh() {
            try {
                val current = supabase.from("queue_status").select {
                    filter {
                        eq("doctor_id", appointment.doctorId)
                        eq("date", appointment.date)
                    }
                }.decodeSingleOrNull<QueueStatus>()
                if (current != null) nowServing = current.nowServing
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AfyaQueue", "Queue refresh failed", e)
            }
        }

        val channel = supabase.channel("queue-${appointment.doctorId}")
        // 1. Describe what to listen for (must happen BEFORE subscribe)
        val changes = channel.postgresChangeFlow<PostgresAction.Update>(schema = "public") {
            table = "queue_status"
            filter("doctor_id", FilterOperator.EQ, appointment.doctorId)
        }
        launch {
            changes.collect { action ->
                val row = action.decodeRecord<QueueStatus>()
                if (row.date == appointment.date) nowServing = row.nowServing
            }
        }
        // Backup: also re-read every 15 seconds in case the live connection drops
        launch {
            while (true) {
                delay(15_000)
                refresh()
            }
        }
        try {
            // 2. Open the live connection
            channel.subscribe(blockUntilSubscribed = true)
            connection = "live"
            refresh()
            awaitCancellation() // stay subscribed until the screen closes
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            connection = "offline"
            Log.e("AfyaQueue", "Queue subscription failed", e)
            refresh()
            awaitCancellation() // keep the 15-second backup running
        } finally {
            withContext(NonCancellable) {
                try {
                    supabase.realtime.removeChannel(channel)
                } catch (e: Exception) {
                    Log.e("AfyaQueue", "Could not detach channel", e)
                }
            }
        }
    }

    val ahead = myNumber - nowServing - 1
    val (headline, detail) = when {
        nowServing == myNumber ->
            "It's your turn" to "Please go to the doctor's office now."
        nowServing > myNumber ->
            "Your number has been passed" to "Ask at reception so the staff can help you."
        ahead == 0 ->
            "You're next" to "Stay close to the doctor's office."
        ahead == 1 ->
            "1 person ahead of you" to "About 5 minutes."
        else ->
            "$ahead people ahead of you" to
                    "About ${ahead * 5} minutes. This screen updates as the queue moves."
    }
    val highlight = nowServing == myNumber || (ahead == 0 && nowServing < myNumber)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("Back") }
            ConnectionPill(connection)
        }
        Spacer(Modifier.height(4.dp))
        Text(appointment.doctorName, style = MaterialTheme.typography.headlineSmall)
        Text(
            "${prettyDate(appointment.date)} at ${appointment.timeSlot}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(20.dp))
        NowServingBoard(nowServing)

        Spacer(Modifier.height(14.dp))
        AfyaCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                headline,
                style = MaterialTheme.typography.titleLarge,
                color = if (highlight) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.height(14.dp))
        QueueTicket(
            number = myNumber,
            doctorName = appointment.doctorName,
            date = appointment.date,
            time = appointment.timeSlot
        )
    }
}

@Composable
private fun NowServingBoard(nowServing: Int) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = AfyaColors.PineDark),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Text(
                "Now serving",
                color = AfyaColors.Amber,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                if (nowServing == 0) "-" else "#$nowServing",
                color = AfyaColors.Amber,
                style = MaterialTheme.typography.displayLarge
            )
            if (nowServing == 0) {
                Text(
                    "The doctor hasn't called anyone yet.",
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun ConnectionPill(state: String) {
    val (color, label) = when (state) {
        "live" -> AfyaColors.Pine to "Live"
        "offline" -> AfyaColors.Amber to "Updating every 15 seconds"
        else -> AfyaColors.Muted to "Connecting"
    }
    Surface(shape = RoundedCornerShape(50), color = Color.White) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}