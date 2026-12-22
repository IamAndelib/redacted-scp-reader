package app.redacted.reader.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.Scheme

/** For text and symbols on [fill]. */
val OnClassColor = Color(0xFF17191C)

/** The ink of a rubber stamp on a folder: dark red, readable on every class color. */
val StampInk = Color(0xFF5E0F0F)

/**
 * The color of an object class, the same in every scheme. Some look alike to color-blind readers, so it always comes with
 * the symbol or the name.
 */
val ObjectClass.fill: Color
    get() = when (this) {
        ObjectClass.SAFE -> Color(0xFF7FDCC4)
        ObjectClass.EUCLID -> Color(0xFFF2C14E)
        ObjectClass.KETER -> Color(0xFFF0705F)
        ObjectClass.THAUMIEL -> Color(0xFF8FB8E8)
        ObjectClass.APOLLYON -> Color(0xFFFF8FC7)
        ObjectClass.ARCHON -> Color(0xFFE0A36B)
        ObjectClass.NEUTRALIZED -> Color(0xFFA9B0B8)
        ObjectClass.EXPLAINED -> Color(0xFFB5D46E)
        ObjectClass.PENDING -> Color(0xFFD8C3F0)
        ObjectClass.ESOTERIC -> Color(0xFFC7B8A0)
    }

/** The color of a file's marker, also one without a class or that nobody has opened. */
fun classFill(objectClass: ObjectClass?): Color = objectClass?.fill ?: NoClass

/** The class color for lines and symbols on the page around it. */
@Composable
fun classInk(objectClass: ObjectClass?): Color {
    val colors = MaterialTheme.colorScheme
    return objectClass?.ink(LocalScheme.current, dark = colors.background.luminance() < 0.5f) ?: colors.outline
}

/** The inside of a folder's back: the same color, muddy and darker. */
val ObjectClass.back: Color
    get() = when (this) {
        ObjectClass.SAFE -> Color(0xFF47776A)
        ObjectClass.EUCLID -> Color(0xFF8A6A2C)
        ObjectClass.KETER -> Color(0xFF8C443A)
        else -> lerp(Color(0xFF1C1509), fill, 0.52f)
    }

/** The class color for text and lines on the page. On light pages the bright tone would be too pale. */
fun ObjectClass.ink(scheme: Scheme, dark: Boolean): Color = when {
    !dark -> darkTone
    this == ObjectClass.KETER && scheme == Scheme.CONCRETE -> Color(0xFFFF9C8E)
    else -> fill
}

private val ObjectClass.darkTone: Color
    get() = when (this) {
        ObjectClass.SAFE -> Color(0xFF00695C)
        ObjectClass.EUCLID -> Color(0xFF805900)
        ObjectClass.KETER -> Color(0xFF8E1220)
        ObjectClass.THAUMIEL -> Color(0xFF2A5D99)
        ObjectClass.APOLLYON -> Color(0xFFA02268)
        ObjectClass.ARCHON -> Color(0xFF8A4B12)
        ObjectClass.NEUTRALIZED -> Color(0xFF5A616A)
        ObjectClass.EXPLAINED -> Color(0xFF4F6B12)
        ObjectClass.PENDING -> Color(0xFF6C4A94)
        ObjectClass.ESOTERIC -> Color(0xFF665A45)
    }
