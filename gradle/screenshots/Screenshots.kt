package app.redacted.reader.screenshots

import android.animation.ValueAnimator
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
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/** Draws screens without a phone and compares them with the pictures in src/test/screenshots. See screenshots.gradle.kts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
abstract class Screenshots {
    /** As with the phone's animations off: a picture waits for everything to stand still, and some lights never do. */
    @Before
    fun nothingMoves() {
        ReflectionHelpers.callStaticMethod<Unit>(ValueAnimator::class.java, "setDurationScale", ClassParameter.from(Float::class.java, 0f))
    }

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
