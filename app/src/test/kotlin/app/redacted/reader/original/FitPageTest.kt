package app.redacted.reader.original

import org.junit.Assert.assertTrue
import org.junit.Test

class FitPageTest {
    @Test
    fun `nothing in the wiki's page is wider than the screen, and pictures keep their shape`() {
        val css = FIT_CSS.replace(" ", "")
        assertTrue(css, css.contains("#page-content*{max-width:100%!important;box-sizing:border-box!important}"))
        assertTrue(css, css.contains("#page-contentimg{height:auto!important}"))
    }

    @Test
    fun `the rule goes in once, however often the page is shown`() {
        assertTrue(FIT_PAGE, FIT_PAGE.contains("getElementById('redacted-fit')"))
        assertTrue(FIT_PAGE, FIT_PAGE.contains(FIT_CSS))
    }
}
