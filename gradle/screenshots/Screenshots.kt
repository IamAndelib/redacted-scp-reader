package app.redacted.reader.screenshots

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.redacted.reader.designsystem.RedactedTheme
import app.redacted.reader.model.Scheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws screens without a phone and compares them with the pictures in src/test/screenshots. See screenshots.gradle.kts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
abstract class Screenshots {
    protected fun screenshot(
        name: String,
        scheme: Scheme = Scheme.NIGHT_SHIFT,
        dark: Boolean = true,
        fontScale: Float = 1f,
        direction: LayoutDirection = LayoutDirection.Ltr,
        content: @Composable () -> Unit,
    ) = captureRoboImage("${System.getProperty("screenshots")}/$name.png") {
        val density = LocalDensity.current.density
        CompositionLocalProvider(LocalDensity provides Density(density, fontScale), LocalLayoutDirection provides direction) {
            RedactedTheme(scheme, dark) { Surface(content = content) }
        }
    }
}
