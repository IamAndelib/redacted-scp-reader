package app.redacted.reader.original

import app.redacted.reader.ScreenTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.robolectric.Shadows.shadowOf

class LiveProgramTest : ScreenTest() {
    @Test
    fun `a program made narrow fills whatever it is shown in, also when it gets smaller again`() {
        screen.runOnUiThread {
            val program = LiveProgram(screen.activity, "/scp-0000/html/1", {}, {})
            val asked = { shadowOf(program.view).lastEvaluatedJavascript }
            // Two pixels to a dp here: 600 px are 300 of the page's own.
            program.shownAt(600)
            assertNull("nothing is known of it yet", asked())
            program.fill(400)
            assertEquals(widthOf(400, 0.75f), asked())
            program.shownAt(1600)
            assertEquals("the whole screen", widthOf(400, 2f), asked())
            program.shownAt(600)
            assertEquals("back on the page", widthOf(400, 0.75f), asked())
            program.close()
        }
    }
}
