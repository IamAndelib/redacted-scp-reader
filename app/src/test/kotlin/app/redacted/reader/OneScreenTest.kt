package app.redacted.reader

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class OneScreenTest : ScreenTest() {
    @Test
    fun `however the app is started again, it is the same screen and not one more on top`() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val screen = app.packageManager.getActivityInfo(ComponentName(app, MainActivity::class.java), 0)
        assertEquals(ActivityInfo.LAUNCH_SINGLE_TOP, screen.launchMode)
    }
}
