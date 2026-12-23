package app.redacted.reader.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** The stripes of a hazard band: the same on every page, like tape. */
val HazardYellow = Color(0xFFF2C14E)
val HazardBlack = Color(0xFF17191C)

/** A warning written on a file's paper. */
val PaperWarning = Color(0xFF8A1F1A)

/** Words that warn: amber, light on dark pages and dark on light ones. */
@Composable
@ReadOnlyComposable
fun warningInk(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFFFFD9A0) else Color(0xFF8A4A0A)

/** A warning fold's ground: its page's card with a trace of rust. */
@Composable
@ReadOnlyComposable
fun warningGround(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color(0xFF2A2020) else Color(0xFFFBEBDD)
