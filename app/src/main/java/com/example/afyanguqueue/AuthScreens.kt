package com.example.afyanguqueue

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// ---------- Shared pieces (reused on later screens) ----------

fun friendlyAuthError(e: Exception): String {
    val m = e.message ?: ""
    return when {
        m.contains("Invalid login credentials", ignoreCase = true) ->
            "Wrong email or password."
        m.contains("already registered", ignoreCase = true) ||
                m.contains("already been registered", ignoreCase = true) ->
            "That email already has an account. Log in instead."
        m.contains("Unable to resolve host", ignoreCase = true) ||
                m.contains("timeout", ignoreCase = true) ->
            "No connection. Check your data or Wi-Fi and try again."
        m.contains("Password should be", ignoreCase = true) ->
            "Choose a password with at least 6 characters."
        else -> "Something went wrong: $m"
    }
}

@Composable
fun AfyaField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isPassword) KeyboardType.Password else keyboardType
        ),
        visualTransformation =
            if (isPassword && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (isPassword) {
            { TextButton(onClick = { visible = !visible }) { Text(if (visible) "Hide" else "Show") } }
        } else null,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun AfyaButton(
    text: String,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    onClick: () -> Unit
) {
    Button(
        onClick = { if (!loading) onClick() },
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth().height(52.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color.White
            )
        } else {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun BrandMark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(AfyaColors.Pine, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("A", color = Color.White, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.width(12.dp))
        Text("AfyaQueue", style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun MiniTicket() {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = AfyaColors.PineDark),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Now serving",
                    color = AfyaColors.Amber,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "#12",
                    color = AfyaColors.Amber,
                    style = MaterialTheme.typography.displayMedium
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "Your number",
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "#15",
                    color = Color.White,
                    style = MaterialTheme.typography.displayMedium
                )
            }
        }
    }
}

// ---------- Login ----------

@Composable
fun LoginScreen(onLoggedIn: () -> Unit, onGoRegister: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        BrandMark()
        Spacer(Modifier.height(28.dp))
        MiniTicket()
        Spacer(Modifier.height(32.dp))

        Text("Welcome back", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Log in to see your appointments and your place in line.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        AfyaField(
            value = email, onValueChange = { email = it },
            label = "Email", keyboardType = KeyboardType.Email
        )
        Spacer(Modifier.height(12.dp))
        AfyaField(
            value = password, onValueChange = { password = it },
            label = "Password", isPassword = true
        )

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.height(20.dp))
        AfyaButton("Log in", loading = loading) {
            val emailText = email.trim()
            val passwordText = password.trim()
            if (emailText.isEmpty() || passwordText.isEmpty()) {
                error = "Enter your email and password."
                return@AfyaButton
            }
            scope.launch {
                loading = true
                error = null
                try {
                    supabase.auth.signInWith(Email) {
                        this.email = emailText
                        this.password = passwordText
                    }
                    onLoggedIn()
                } catch (e: Exception) {
                    error = friendlyAuthError(e)
                }
                loading = false
            }
        }

        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onGoRegister, modifier = Modifier.fillMaxWidth()) {
            Text("New here? Create an account")
        }
    }
}

// ---------- Register (patients only) ----------

@Composable
fun RegisterScreen(onRegistered: () -> Unit, onBack: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        BrandMark()
        Spacer(Modifier.height(24.dp))
        Text("Create your account", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "It takes a minute. You can book your first visit right after.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        AfyaField(value = name, onValueChange = { name = it }, label = "Full name")
        Spacer(Modifier.height(12.dp))
        AfyaField(
            value = email, onValueChange = { email = it },
            label = "Email", keyboardType = KeyboardType.Email
        )
        Spacer(Modifier.height(12.dp))
        AfyaField(
            value = phone, onValueChange = { phone = it },
            label = "Phone number", keyboardType = KeyboardType.Phone
        )
        Spacer(Modifier.height(12.dp))
        AfyaField(
            value = password, onValueChange = { password = it },
            label = "Password (6 or more characters)", isPassword = true
        )

        Spacer(Modifier.height(12.dp))
        Text(
            "Clinic staff accounts are created by your clinic's administrator.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        info?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        }

        Spacer(Modifier.height(20.dp))
        AfyaButton("Create account", loading = loading) {
            val nameText = name.trim()
            val emailText = email.trim()
            val phoneText = phone.trim()
            val passwordText = password.trim()
            if (nameText.isEmpty() || emailText.isEmpty() || passwordText.length < 6) {
                error = "Fill in your name, email and a password of 6 or more characters."
                info = null
                return@AfyaButton
            }
            scope.launch {
                loading = true
                error = null
                info = null
                try {
                    supabase.auth.signUpWith(Email) {
                        this.email = emailText
                        this.password = passwordText
                        data = buildJsonObject {
                            put("name", nameText)
                            put("phone", phoneText)
                        }
                    }
                    if (supabase.auth.currentUserOrNull() == null) {
                        // Only happens if "Confirm email" is switched on in Supabase
                        info = "Account created. Open the email we sent you to confirm it, then log in."
                    } else {
                        onRegistered()
                    }
                } catch (e: Exception) {
                    error = friendlyAuthError(e)
                }
                loading = false
            }
        }

        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Already registered? Log in")
        }
    }
}