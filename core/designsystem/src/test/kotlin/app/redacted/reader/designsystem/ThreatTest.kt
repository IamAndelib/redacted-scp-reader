package app.redacted.reader.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Test

class ThreatTest {
    @Test
    fun `one heat ramp for both scales, pale straw to deep crimson`() {
        assertEquals(
            listOf(Color(0xFFF3E3A0), Color(0xFFF2C14E), Color(0xFFF0903C), Color(0xFFE0533F), Color(0xFFB3243A)),
            (1..5).map(::heat),
        )
    }

    @Test
    fun `the file's step is full, the steps below half lit, the ones above dark`() = (1..5).forEach { at ->
        assertEquals(
            "at $at",
            (1..5).map {
                if (it == at) {
                    Rung.FULL
                } else if (it < at) {
                    Rung.HALF
                } else {
                    Rung.DARK
                }
            },
            (1..5).map { rung(it, at) },
        )
    }

    @Test
    fun `words on a full step can be read`() = (1..5).forEach { step ->
        assertReadable("step $step", onHeat(step), heat(step))
    }

    @Test
    fun `words on every step can be read, in every look`() = everyLook { look, colors ->
        (1..5).forEach { at ->
            (1..5).forEach { step ->
                val (behind, words) = rungColors(step, at, colors)
                assertReadable("$look, step $step of a file at $at", words, behind.compositeOver(colors.surfaceContainerHigh))
            }
        }
    }
}
