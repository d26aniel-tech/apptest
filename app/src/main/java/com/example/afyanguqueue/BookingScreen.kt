package com.example.afyanguqueue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** "2026-12-05" -> "Today" or "Saturday 5 Dec" */
fun prettyDate(date: String): String = try {
    val d = LocalDate.parse(date)
    if (d == LocalDate.now()) "Today"
    else d.format(DateTimeFormatter.ofPattern("EEEE d MMM", Locale.getDefault()))
} catch (e: Exception) {
    date
}

private fun slotPassed(date: LocalDate, slot: String): Boolean {
    if (date != LocalDate.now()) return false
    return try {
        LocalTime.parse(slot).isBefore(LocalTime.now())
    } catch (e: Exception) {
        false
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookingScreen(
    doctor: Doctor,
    onBack: () -> Unit,
    onTrackQueue: (Appointment) -> Unit
) {
    val today = remember { LocalDate.now() }
    val dates = remember { (0..9).map { today.plusDays(it.toLong()) } }
    var selectedDate by remember { mutableStateOf(today) }
    var selectedSlot by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmed by remember { mutableStateOf<Appointment?>(null) }
    val scope = rememberCoroutineScope()

    val done = confirmed
    val initial = doctor.name.removePrefix("Dr. ").removePrefix("Dr ")
        .firstOrNull()?.uppercase() ?: "?"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        if (done != null) {
            // ---------- Confirmation ----------
            Spacer(Modifier.height(8.dp))
            Text("You're booked", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Your number is saved under My appointments.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            QueueTicket(
                number = done.queueNumber,
                doctorName = done.doctorName,
                date = done.date,
                time = done.timeSlot
            )
            Spacer(Modifier.height(24.dp))
            AfyaButton("See my place in line") { onTrackQueue(done) }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Back to doctors")
            }
        } else {
            // ---------- Booking form ----------
            TextButton(onClick = onBack) { Text("Back") }
            Spacer(Modifier.height(4.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(AfyaColors.Mint, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        initial,
                        style = MaterialTheme.typography.headlineSmall,
                        color = AfyaColors.PineDark
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(doctor.name, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        doctor.specialty,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            Text("Pick a day", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dates) { d ->
                    DateCard(
                        date = d,
                        isToday = d == today,
                        selected = d == selectedDate,
                        onClick = {
                            selectedDate = d
                            val s = selectedSlot
                            if (s != null && slotPassed(d, s)) selectedSlot = null
                        }
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
            Text("Pick a time", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))

            val slots = doctor.availableSlots
            if (slots.isEmpty()) {
                Text(
                    "This doctor has no time slots yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    slots.forEach { s ->
                        SlotButton(
                            text = s,
                            selected = selectedSlot == s,
                            enabled = !slotPassed(selectedDate, s),
                            onClick = { selectedSlot = s; error = null }
                        )
                    }
                }
                if (slots.all { slotPassed(selectedDate, it) }) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "No more slots today. Pick another day.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            val slot = selectedSlot
            if (slot != null) {
                AfyaCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Your visit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "${prettyDate(selectedDate.toString())} at $slot",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(Modifier.height(16.dp))
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(12.dp))
            }

            AfyaButton("Confirm booking", loading = loading) {
                if (slot == null) {
                    error = "Pick a time first."
                    return@AfyaButton
                }
                val date = selectedDate.toString()
                scope.launch {
                    loading = true
                    error = null
                    try {
                        val result = supabase.postgrest.rpc(
                            "book_appointment",
                            buildJsonObject {
                                put("p_doctor_id", doctor.id)
                                put("p_date", date)
                                put("p_time_slot", slot)
                            }
                        )
                        val number = result.decodeAs<Int>()
                        confirmed = Appointment(
                            doctorId = doctor.id,
                            doctorName = doctor.name,
                            date = date,
                            timeSlot = slot,
                            queueNumber = number
                        )
                    } catch (e: Exception) {
                        error = "Could not book. Check your connection and try again."
                    }
                    loading = false
                }
            }
        }
    }
}

@Composable
private fun DateCard(date: LocalDate, isToday: Boolean, selected: Boolean, onClick: () -> Unit) {
    val textColor = if (selected) Color.White else AfyaColors.Ink
    val subColor = if (selected) Color.White.copy(alpha = 0.8f) else AfyaColors.Muted
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AfyaColors.Pine else Color.White,
        border = BorderStroke(1.dp, if (selected) AfyaColors.Pine else AfyaColors.Mist)
    ) {
        Column(
            modifier = Modifier.width(64.dp).padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (isToday) "Today"
                else date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()),
                style = MaterialTheme.typography.bodySmall,
                color = subColor
            )
            Text(
                date.dayOfMonth.toString(),
                style = MaterialTheme.typography.titleLarge,
                color = textColor
            )
            Text(
                date.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()),
                style = MaterialTheme.typography.bodySmall,
                color = subColor
            )
        }
    }
}

@Composable
private fun SlotButton(text: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) AfyaColors.Pine else Color.White,
        border = BorderStroke(1.dp, if (selected) AfyaColors.Pine else AfyaColors.Mist)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            style = MaterialTheme.typography.titleSmall,
            color = when {
                selected -> Color.White
                !enabled -> AfyaColors.Muted.copy(alpha = 0.45f)
                else -> AfyaColors.Ink
            }
        )
    }
}

/** The queue ticket. Public on purpose: the live queue screen reuses it. */
@Composable
fun QueueTicket(
    number: Int,
    doctorName: String,
    date: String,
    time: String,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = AfyaColors.PineDark),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp)
        ) {
            Text(
                "Your queue number",
                color = AfyaColors.Amber,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "#$number",
                color = Color.White,
                style = MaterialTheme.typography.displayLarge
            )
        }

        // Tear-off line: dashed rule with a notch cut into each side
        Box(modifier = Modifier.fillMaxWidth().height(24.dp)) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = (-12).dp)
                    .size(24.dp)
                    .background(AfyaColors.Paper, CircleShape)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 12.dp)
                    .size(24.dp)
                    .background(AfyaColors.Paper, CircleShape)
            )
            Canvas(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .height(2.dp)
            ) {
                drawLine(
                    color = Color.White.copy(alpha = 0.35f),
                    start = Offset(0f, size.height / 2),
                    end = Offset(size.width, size.height / 2),
                    strokeWidth = 3f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f))
                )
            }
        }

        Column(
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp)
        ) {
            Text(doctorName, color = Color.White, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(2.dp))
            Text(
                "${prettyDate(date)} at $time",
                color = Color.White.copy(alpha = 0.75f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}