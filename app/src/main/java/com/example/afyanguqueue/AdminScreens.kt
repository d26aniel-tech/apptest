package com.example.afyanguqueue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AdminHomeScreen(
    profile: Profile?,
    onAddDoctor: () -> Unit,
    onLogout: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 overview, 1 doctors, 2 people

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            when (tab) {
                0 -> AdminOverview(profile = profile, onLogout = onLogout)
                1 -> AdminDoctors(onAddDoctor = onAddDoctor)
                else -> AdminPeople(myId = profile?.id)
            }
        }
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
                selected = tab == 0,
                onClick = { tab = 0 },
                icon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                label = { Text("Overview") },
                colors = colors
            )
            NavigationBarItem(
                selected = tab == 1,
                onClick = { tab = 1 },
                icon = { Icon(Icons.Outlined.Favorite, contentDescription = null) },
                label = { Text("Doctors") },
                colors = colors
            )
            NavigationBarItem(
                selected = tab == 2,
                onClick = { tab = 2 },
                icon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                label = { Text("People") },
                colors = colors
            )
        }
    }
}

// ---------- Overview ----------

@Composable
private fun AdminOverview(profile: Profile?, onLogout: () -> Unit) {
    val today = remember { LocalDate.now().toString() }
    val dateLabel = remember {
        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()))
    }
    var people by remember { mutableStateOf<List<Profile>>(emptyList()) }
    var doctors by remember { mutableStateOf<List<Doctor>>(emptyList()) }
    var appointments by remember { mutableStateOf<List<Appointment>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        try {
            people = supabase.from("profiles").select().decodeList<Profile>()
            doctors = supabase.from("doctors").select().decodeList<Doctor>()
            appointments = supabase.from("appointments").select {
                filter { eq("date", today) }
            }.decodeList<Appointment>()
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Could not load the overview. Check your connection."
        }
        loading = false
    }

    val patients = people.count { it.role == "patient" }
    val staff = people.count { it.role == "staff" }
    val booked = appointments.count { it.status != "cancelled" }
    val done = appointments.count { it.status == "completed" }
    val cancelled = appointments.count { it.status == "cancelled" }
    val busiest = appointments
        .filter { it.status != "cancelled" }
        .groupBy { it.doctorName }
        .maxByOrNull { it.value.size }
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
                        if (firstName.isEmpty()) "Admin" else "Admin, $firstName",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                TextButton(onClick = onLogout) { Text("Log out") }
            }
        }

        error?.let {
            item {
                Column {
                    Text(it, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { refreshKey++ }) { Text("Try again") }
                }
            }
        }
        if (loading) {
            item { Text("Loading...", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }

        item { Text("The clinic", style = MaterialTheme.typography.titleMedium) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminTile("Patients", patients.toString())
                AdminTile("Staff", staff.toString())
                AdminTile("Doctors", doctors.size.toString())
            }
        }

        item { Text("Today", style = MaterialTheme.typography.titleMedium) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminTile("Booked", booked.toString())
                AdminTile("Done", done.toString())
                AdminTile("Cancelled", cancelled.toString())
            }
        }

        item {
            AfyaCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Busiest doctor today",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    if (busiest == null) "No bookings yet"
                    else "${busiest.key} (${busiest.value.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        item {
            OutlinedButton(
                onClick = { refreshKey++ },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Refresh") }
        }
    }
}

@Composable
private fun RowScope.AdminTile(label: String, value: String) {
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

// ---------- Doctors ----------

@Composable
private fun AdminDoctors(onAddDoctor: () -> Unit) {
    var doctors by remember { mutableStateOf<List<Doctor>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Doctor?>(null) }
    var deleting by remember { mutableStateOf<Doctor?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refreshKey) {
        try {
            doctors = supabase.from("doctors").select().decodeList<Doctor>()
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Could not load doctors. Check your connection."
        }
        loading = false
    }

    editing?.let { d ->
        EditDoctorDialog(
            doctor = d,
            onDismiss = { editing = null },
            onSaved = {
                editing = null
                message = "Saved."
                refreshKey++
            }
        )
    }

    deleting?.let { d ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${d.name}?") },
            text = {
                Text(
                    "This removes the doctor and ALL of their bookings, past and upcoming. " +
                            "It can't be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            supabase.from("doctors").delete {
                                filter { eq("id", d.id) }
                            }
                            message = "${d.name} was deleted."
                            refreshKey++
                        } catch (e: Exception) {
                            error = "Could not delete. Try again."
                        }
                        deleting = null
                    }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Keep") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("Doctors", style = MaterialTheme.typography.headlineMedium) }
        item { AfyaButton("Add a doctor or service", onClick = onAddDoctor) }

        message?.let { item { Text(it, color = MaterialTheme.colorScheme.primary) } }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }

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

        items(doctors) { d ->
            AfyaCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AdminAvatar(d.name, 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(d.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            d.specialty,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editing = d }) {
                        Icon(Icons.Outlined.Edit, contentDescription = "Edit ${d.name}")
                    }
                    IconButton(onClick = { deleting = d }) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "Delete ${d.name}",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (d.availableSlots.isEmpty()) "No time slots"
                    else "Slots: ${d.availableSlots.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EditDoctorDialog(doctor: Doctor, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var name by remember { mutableStateOf(doctor.name) }
    var specialty by remember { mutableStateOf(doctor.specialty) }
    var slots by remember { mutableStateOf(doctor.availableSlots.joinToString(", ")) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Edit doctor") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AfyaField(value = name, onValueChange = { name = it }, label = "Name")
                AfyaField(value = specialty, onValueChange = { specialty = it }, label = "Specialty")
                AfyaField(
                    value = slots,
                    onValueChange = { slots = it },
                    label = "Time slots, separated by commas"
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val nameText = name.trim()
                    val specialtyText = specialty.trim()
                    val slotList = slots.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                    if (nameText.isEmpty() || specialtyText.isEmpty() || slotList.isEmpty()) {
                        error = "Add a name, a specialty and at least one time slot."
                        return@TextButton
                    }
                    scope.launch {
                        saving = true
                        error = null
                        try {
                            supabase.from("doctors").update(
                                NewDoctor(nameText, specialtyText, slotList)
                            ) {
                                filter { eq("id", doctor.id) }
                            }
                            onSaved()
                        } catch (e: Exception) {
                            error = "Could not save. Check your connection and try again."
                        }
                        saving = false
                    }
                }
            ) { Text(if (saving) "Saving..." else "Save") }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("Cancel") }
        }
    )
}

// ---------- People ----------

@Composable
private fun AdminPeople(myId: String?) {
    var people by remember { mutableStateOf<List<Profile>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var filterRole by remember { mutableStateOf<String?>(null) } // null = everyone
    var changing by remember { mutableStateOf<Profile?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refreshKey) {
        try {
            people = supabase.from("profiles").select {
                order("name", Order.ASCENDING)
            }.decodeList<Profile>()
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = "Could not load people. Check your connection."
        }
        loading = false
    }

    changing?.let { p ->
        val newRole = if (p.role == "staff") "patient" else "staff"
        AlertDialog(
            onDismissRequest = { changing = null },
            title = {
                Text(if (newRole == "staff") "Make ${p.name} clinic staff?" else "Make ${p.name} a patient?")
            },
            text = {
                Text(
                    if (newRole == "staff")
                        "They will see everyone's bookings today and can call patients in. " +
                                "They need to log out and back in."
                    else
                        "They will lose staff access and become a normal patient. " +
                                "They need to log out and back in."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        try {
                            supabase.postgrest.rpc(
                                "set_user_role",
                                buildJsonObject {
                                    put("p_user_id", p.id)
                                    put("p_role", newRole)
                                }
                            )
                            message = "${p.name} is now ${if (newRole == "staff") "clinic staff" else "a patient"}."
                            refreshKey++
                        } catch (e: Exception) {
                            error = "Could not change the role. Try again."
                        }
                        changing = null
                    }
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { changing = null }) { Text("Cancel") } }
        )
    }

    val visible = people.filter { p ->
        (filterRole == null || p.role == filterRole) &&
                (query.isBlank() ||
                        p.name.contains(query, ignoreCase = true) ||
                        p.email.contains(query, ignoreCase = true))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("People", style = MaterialTheme.typography.headlineMedium) }
        item {
            AfyaField(value = query, onValueChange = { query = it }, label = "Search name or email")
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterRole == null,
                        onClick = { filterRole = null },
                        label = { Text("Everyone") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterRole == "patient",
                        onClick = { filterRole = if (filterRole == "patient") null else "patient" },
                        label = { Text("Patients") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterRole == "staff",
                        onClick = { filterRole = if (filterRole == "staff") null else "staff" },
                        label = { Text("Staff") }
                    )
                }
            }
        }

        message?.let { item { Text(it, color = MaterialTheme.colorScheme.primary) } }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }

        if (loading) {
            item { Text("Loading...", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else if (visible.isEmpty()) {
            item {
                Text(
                    "Nobody matches.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(visible) { p ->
            val isMe = p.id == myId
            AfyaCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AdminAvatar(p.name.ifBlank { "?" }, 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isMe) "${p.name.ifBlank { "No name" }} (you)" else p.name.ifBlank { "No name" },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            p.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (p.phone.isNotBlank()) {
                            Text(
                                p.phone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    RolePill(p.role)
                }
                if (p.role != "admin" && !isMe) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { changing = p },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (p.role == "staff") "Make patient" else "Make clinic staff")
                    }
                }
            }
        }
    }
}

@Composable
private fun RolePill(role: String) {
    val (bg, fg, label) = when (role) {
        "admin" -> Triple(AfyaColors.Amber, AfyaColors.Ink, "Admin")
        "staff" -> Triple(AfyaColors.Mint, AfyaColors.PineDark, "Staff")
        else -> Triple(AfyaColors.Mist, AfyaColors.Muted, "Patient")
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

@Composable
private fun AdminAvatar(name: String, size: Dp) {
    val initial = name.removePrefix("Dr. ").removePrefix("Dr ")
        .firstOrNull()?.uppercase() ?: "?"
    Box(
        modifier = Modifier.size(size).background(AfyaColors.Mint, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initial,
            style = MaterialTheme.typography.titleMedium,
            color = AfyaColors.PineDark
        )
    }
}