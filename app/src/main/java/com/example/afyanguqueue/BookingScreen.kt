package com.example.afyanguqueue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate

@Composable
fun BookingScreen(doctor: Doctor, onBack: () -> Unit) {
    val dates = remember { (0..6).map { LocalDate.now().plusDays(it.toLong()).toString() } }
    var selectedDate by remember { mutableStateOf(dates[0]) }
    var selectedSlot by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var queueNumber by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp)
    ) {
        Text(doctor.name, style = MaterialTheme.typography.headlineSmall)
        Text(doctor.specialty, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))

        if (queueNumber != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text("Booking confirmed", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("Your queue number", style = MaterialTheme.typography.bodyMedium)
                    Text("#$queueNumber", style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("$selectedDate at $selectedSlot")
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Done") }
        } else {
            Text("Choose a date", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(dates) { d ->
                    FilterChip(
                        selected = selectedDate == d,
                        onClick = { selectedDate = d },
                        label = { Text(d.substring(5)) }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("Choose a time", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (doctor.availableSlots.isEmpty()) {
                Text("This doctor has no time slots.")
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(doctor.availableSlots) { s ->
                        FilterChip(
                            selected = selectedSlot == s,
                            onClick = { selectedSlot = s },
                            label = { Text(s) }
                        )
                    }
                }
            }

            error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(24.dp))
            Button(
                enabled = !loading,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val slot = selectedSlot
                    if (slot == null) {
                        error = "Please choose a time slot"
                        return@Button
                    }
                    val date = selectedDate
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
                            queueNumber = result.decodeAs<Int>()
                        } catch (e: Exception) {
                            error = "Booking failed: ${e.message}"
                        }
                        loading = false
                    }
                }
            ) { Text(if (loading) "Booking..." else "Book appointment") }

            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
        }
    }
}