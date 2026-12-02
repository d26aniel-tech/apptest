package com.example.afyanguqueue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun StaffHomeScreen(
    profile: Profile?,
    onAddDoctor: () -> Unit,
    onLogout: () -> Unit
) {
    val today = remember { LocalDate.now().toString() }
    val dateLabel = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()))
    }
    var doctors by remember { mutableStateOf<List<Doctor>>(emptyList()) }
    var queues by remember { mutableStateOf<List<QueueStatus>>(emptyList()) }
    var appointments by remember { mutableStateOf<List<Appointment>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var callingId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun load() {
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Could not refresh. Check your connection."
        }
        loading = false
    }

    LaunchedEffect(refreshKey) { load() }
    // Refresh by itself every 10 seconds so new bookings appear
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            refreshKey++
        }
    }

    fun servingFor(doctorId: String): Int =
        queues.find { it.doctorId == doctorId }?.nowServing ?: 0

    fun waitingFor(doctorId: String): List<Appointment> =
        appointments.filter {
            it.doctorId == doctorId && it.status == "upcoming" && it.queueNumber > servingFor(doctorId)
        }

    val bookedToday = appointments.count { it.status != "cancelled" }
    val waitingTotal = doctors.sumOf { waitingFor(it.id).size }
    val doneToday = appointments.count { it.status == "completed" }
    val firstName = profile?.name?.trim()?.split(" ")?.firstOrNull().orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        dateLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        if (firstName.isEmpty()) "Clinic desk" else "Clinic desk, $firstName",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                TextButton(onClick = onLogout) { Text("Log out") }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Booked", bookedToday.toString())
                StatTile("Waiting", waitingTotal.toString())
                StatTile("Done", doneToday.toString())
            }
        }

        item {
            OutlinedButton(
                onClick = onAddDoctor,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Add a doctor or service") }
        }

        message?.let {
            item { Text(it, color = MaterialTheme.colorScheme.primary) }
        }
        error?.let {
            item { Text(it, color = MaterialTheme.colorScheme.error) }
        }

        item { Text("Doctors", style = MaterialTheme.typography.titleMedium) }

        if (loading) {
            item { Text("Loading...", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else if (doctors.isEmpty()) {
            item {
                AfyaCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No doctors yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Add the first doctor or service to open bookings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(doctors) { doctor ->
            val serving = servingFor(doctor.id)
            val waiting = waitingFor(doctor.id)
            val next = waiting.firstOrNull()
            val initial = doctor.name.removePrefix("Dr. ").removePrefix("Dr ")
                .firstOrNull()?.uppercase() ?: "?"

            AfyaCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(AfyaColors.Mint, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            initial,
                            style = MaterialTheme.typography.titleLarge,
                            color = AfyaColors.PineDark
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(doctor.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            doctor.specialty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = AfyaColors.PineDark),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Now serving",
                                color = AfyaColors.Amber,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                if (serving == 0) "-" else "#$serving",
                                color = AfyaColors.Amber,
                                style = MaterialTheme.typography.headlineLarge
                                    .copy(fontFamily = FontFamily.Monospace)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                "Waiting",
                                color = Color.White.copy(alpha = 0.75f),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                waiting.size.toString(),
                                color = Color.White,
                                style = MaterialTheme.typography.headlineLarge
                                    .copy(fontFamily = FontFamily.Monospace)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    if (next != null) "Next up: #${next.queueNumber} ${next.patientName.ifBlank { "Patient" }}"
                    else "Nobody is waiting.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(10.dp))
                Button(
                    enabled = waiting.isNotEmpty() && callingId == null,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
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
                                error = null
                                refreshKey++
                            } catch (e: Exception) {
                                error = "Could not call the next patient. Try again."
                            }
                            callingId = null
                        }
                    }
                ) {
                    if (callingId == doctor.id) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    } else {
                        Text(
                            if (waiting.isEmpty()) "No one waiting" else "Call next patient",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("Today's appointments", style = MaterialTheme.typography.titleMedium)
            if (!loading && appointments.isEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "No bookings yet today.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(appointments) { a ->
            AfyaCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "#${a.queueNumber}  ${a.patientName.ifBlank { "Patient" }}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "${a.doctorName}, ${a.timeSlot}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StaffStatusChip(a.status)
                }
            }
        }
    }
}

@Composable
private fun RowScope.StatTile(label: String, value: String) {
    AfyaCard(modifier = Modifier.weight(1f)) {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace)
        )
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StaffStatusChip(status: String) {
    val (bg, fg, label) = when (status) {
        "upcoming" -> Triple(AfyaColors.Mint, AfyaColors.PineDark, "Waiting")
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