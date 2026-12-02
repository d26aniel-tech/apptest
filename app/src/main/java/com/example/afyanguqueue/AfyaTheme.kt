package com.example.afyanguqueue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AfyaColors {
    val Pine = Color(0xFF2B6E50)
    val PineDark = Color(0xFF1E5A40)
    val Ink = Color(0xFF131B2C)
    val Paper = Color(0xFFFAFBF9)
    val Mint = Color(0xFFE3F0E8)
    val Mist = Color(0xFFE2E9E4)
    val Chip = Color(0xFFEBF1ED)
    val Muted = Color(0xFF5E6B66)
    val Clay = Color(0xFFC4572A)
    val Peach = Color(0xFFFCEBE2)
    val Amber = Color(0xFFFFB81C)
    val Coral = Color(0xFFC9372C)
}

private val AfyaColorScheme = lightColorScheme(
    primary = AfyaColors.Pine,
    onPrimary = Color.White,
    primaryContainer = AfyaColors.Mint,
    onPrimaryContainer = AfyaColors.PineDark,
    secondary = AfyaColors.Pine,
    onSecondary = Color.White,
    secondaryContainer = AfyaColors.Mint,
    onSecondaryContainer = AfyaColors.PineDark,
    tertiary = AfyaColors.Clay,
    onTertiary = Color.White,
    background = AfyaColors.Paper,
    onBackground = AfyaColors.Ink,
    surface = Color.White,
    onSurface = AfyaColors.Ink,
    surfaceVariant = AfyaColors.Mist,
    onSurfaceVariant = AfyaColors.Muted,
    outline = Color(0xFFB4C4BB),
    outlineVariant = AfyaColors.Mist,
    error = AfyaColors.Coral,
    onError = Color.White
)

private val AfyaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold,
        fontSize = 60.sp, lineHeight = 64.sp, letterSpacing = (-1).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold,
        fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.5).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 22.sp, lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 20.sp, lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold,
        fontSize = 16.sp, lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 14.sp, lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp, lineHeight = 20.sp
    )
)

private val AfyaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp)
)

@Composable
fun AfyaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AfyaColorScheme,
        typography = AfyaTypography,
        shapes = AfyaShapes,
        content = content
    )
}

/** Queue numbers are shown as tickets: 14 becomes A-014. */
fun ticketLabel(n: Int): String = "A-" + n.toString().padStart(3, '0')

/** White card with a thin border and a very soft shadow. */
@Composable
fun AfyaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = CardDefaults.cardColors(containerColor = Color.White)
    val border = BorderStroke(1.dp, AfyaColors.Mist)
    val shape = RoundedCornerShape(16.dp)
    val elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    if (onClick != null) {
        Card(
            onClick = onClick, modifier = modifier, shape = shape,
            colors = colors, border = border, elevation = elevation
        ) { Column(modifier = Modifier.padding(16.dp), content = content) }
    } else {
        Card(
            modifier = modifier, shape = shape,
            colors = colors, border = border, elevation = elevation
        ) { Column(modifier = Modifier.padding(16.dp), content = content) }
    }
}

/** Top bar: "AfyaQueue" with a bell, or a back arrow with a title. */
@Composable
fun AfyaTopBar(
    title: String? = null,
    onBack: (() -> Unit)? = null,
    showBell: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(title ?: "", style = MaterialTheme.typography.titleLarge)
        } else {
            Spacer(Modifier.width(8.dp))
            Text(
                "AfyaQueue",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = AfyaColors.Pine
            )
        }
        Spacer(Modifier.weight(1f))
        if (showBell) {
            Icon(
                Icons.Outlined.Notifications,
                contentDescription = "Notifications",
                tint = AfyaColors.Ink,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}

/** Fully rounded filter chip: solid green when selected, soft grey-green otherwise. */
@Composable
fun PillChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) AfyaColors.Pine else AfyaColors.Chip,
        contentColor = if (selected) Color.White else AfyaColors.Ink
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/** Rounded square with the first letter of a name. Stands in for a photo. */
@Composable
fun InitialAvatar(name: String, size: Dp) {
    val initial = name.removePrefix("Dr. ").removePrefix("Dr ")
        .firstOrNull()?.uppercase() ?: "?"
    Box(
        modifier = Modifier
            .size(size)
            .background(AfyaColors.Mint, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            initial,
            style = MaterialTheme.typography.titleLarge,
            color = AfyaColors.PineDark
        )
    }
}