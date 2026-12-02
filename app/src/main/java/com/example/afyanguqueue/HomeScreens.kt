package com.example.afyanguqueue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun HomeScreen(
    profile: Profile?,
    onDoctorClick: (Doctor) -> Unit
) {
    var doctors by remember { mutableStateOf<List<Doctor>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var specialty by remember { mutableStateOf<String?>(null) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey) {
        loading = true
        error = null
        try {
            doctors = supabase.from("doctors").select().decodeList<Doctor>()
        } catch (e: Exception) {
            error = "Could not load doctors. Check your connection and try again."
        }
        loading = false
    }

    val specialties = remember(doctors) { doctors.map { it.specialty }.distinct().sorted() }
    val visible = doctors.filter { d ->
        (specialty == null || d.specialty == specialty) &&
                (query.isBlank() ||
                        d.name.contains(query, ignoreCase = true) ||
                        d.specialty.contains(query, ignoreCase = true))
    }

    val firstName = profile?.name?.trim()?.split(" ")?.firstOrNull().orEmpty()
    val hour = remember { LocalTime.now().hour }
    val greeting = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
    val side = Modifier.padding(horizontal = 20.dp)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { AfyaTopBar() }

        item {
            Column(modifier = side) {
                Text(
                    if (firstName.isEmpty()) greeting else "$greeting, $firstName",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    "Healthier tomorrows, together.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item { HeroBanner(modifier = side) }

        item {
            Text("Find a doctor", style = MaterialTheme.typography.titleLarge, modifier = side)
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search doctors or services") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = AfyaColors.Pine,
                    unfocusedBorderColor = AfyaColors.Mist
                ),
                modifier = side.fillMaxWidth()
            )
        }

        if (specialties.size > 1) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item { PillChip("All", specialty == null) { specialty = null } }
                    items(specialties) { s ->
                        PillChip(s, specialty == s) { specialty = if (specialty == s) null else s }
                    }
                }
            }
        }

        if (loading) {
            item {
                Text(
                    "Loading...",
                    modifier = side,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else if (error != null) {
            item {
                Column(modifier = side) {
                    Text(error!!, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { refreshKey++ }) { Text("Try again") }
                }
            }
        } else if (doctors.isEmpty()) {
            item {
                AfyaCard(modifier = side.fillMaxWidth()) {
                    Text("No doctors yet", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "The clinic hasn't added any doctors. Check back soon.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (visible.isEmpty()) {
            item {
                Text(
                    "No match. Try a different name or clear the filter.",
                    modifier = side,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(visible) { doctor ->
                Box(modifier = side) {
                    DoctorCard(doctor, onClick = { onDoctorClick(doctor) })
                }
            }
        }
    }
}

@Composable
private fun HeroBanner(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(132.dp)
            .background(AfyaColors.Mint, RoundedCornerShape(20.dp))
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.align(Alignment.CenterStart)) {
            Text(
                "Quality care\ncloser to you",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Book. Queue. Be seen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        ClinicIllustration(
            modifier = Modifier.align(Alignment.CenterEnd).size(width = 120.dp, height = 96.dp)
        )
    }
}

@Composable
private fun ClinicIllustration(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // ground
        drawRoundRect(
            color = Color(0xFFBFDCCB),
            topLeft = Offset(0f, h * 0.86f),
            size = Size(w, h * 0.14f),
            cornerRadius = CornerRadius(12f, 12f)
        )
        // building
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(w * 0.18f, h * 0.35f),
            size = Size(w * 0.64f, h * 0.52f),
            cornerRadius = CornerRadius(10f, 10f)
        )
        // roof
        drawRoundRect(
            color = AfyaColors.Pine,
            topLeft = Offset(w * 0.12f, h * 0.25f),
            size = Size(w * 0.76f, h * 0.14f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // cross
        drawRect(
            color = AfyaColors.Clay,
            topLeft = Offset(w * 0.46f, h * 0.02f),
            size = Size(w * 0.08f, h * 0.22f)
        )
        drawRect(
            color = AfyaColors.Clay,
            topLeft = Offset(w * 0.39f, h * 0.09f),
            size = Size(w * 0.22f, h * 0.08f)
        )
        // door
        drawRoundRect(
            color = AfyaColors.Pine,
            topLeft = Offset(w * 0.43f, h * 0.62f),
            size = Size(w * 0.14f, h * 0.25f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        // windows
        for (x in listOf(0.26f, 0.64f)) {
            drawRoundRect(
                color = AfyaColors.Mint,
                topLeft = Offset(w * x, h * 0.50f),
                size = Size(w * 0.10f, h * 0.14f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
fun DoctorCard(doctor: Doctor, onClick: () -> Unit) {
    AfyaCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            InitialAvatar(doctor.name, 64.dp)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(doctor.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    doctor.specialty,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onClick,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
                modifier = Modifier.height(40.dp)
            ) { Text("Book") }
        }
    }
}

@Composable
fun SlotChip(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, AfyaColors.Mist)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
fun ProfileScreen(profile: Profile?, onLogout: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        AfyaTopBar()
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text("Profile", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            AfyaCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InitialAvatar(profile?.name ?: "?", 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(
                            profile?.name?.ifBlank { "Your account" } ?: "Your account",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            if (profile?.role == "staff") "Clinic staff" else "Patient",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!profile?.email.isNullOrBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Email",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(profile!!.email, style = MaterialTheme.typography.bodyLarge)
                }
                if (!profile?.phone.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Phone",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(profile!!.phone, style = MaterialTheme.typography.bodyLarge)
                }
            }
            Spacer(Modifier.height(20.dp))
            OutlinedButton(
                onClick = onLogout,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, AfyaColors.Coral),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Log out", color = AfyaColors.Coral) }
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
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        Text("Add a doctor or service", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Patients will see this in their list and can book any time slot you add.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        AfyaField(value = name, onValueChange = { name = it }, label = "Name (e.g. Dr. Achieng)")
        Spacer(Modifier.height(12.dp))
        AfyaField(
            value = specialty,
            onValueChange = { specialty = it },
            label = "Specialty (e.g. General Practice)"
        )
        Spacer(Modifier.height(12.dp))
        AfyaField(
            value = slots,
            onValueChange = { slots = it },
            label = "Time slots, separated by commas"
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Example: 09:00, 09:30, 10:00",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(20.dp))
        AfyaButton("Save doctor", loading = loading) {
            val nameText = name.trim()
            val specialtyText = specialty.trim()
            val slotList = slots.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            if (nameText.isEmpty() || specialtyText.isEmpty() || slotList.isEmpty()) {
                error = "Add a name, a specialty and at least one time slot."
                return@AfyaButton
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
                    error = "Could not save. Check your connection and try again."
                }
                loading = false
            }
        }

        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
    }
}