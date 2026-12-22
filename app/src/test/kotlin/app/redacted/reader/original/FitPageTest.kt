package app.redacted.reader.original

import org.junit.Assert.assertTrue
import org.junit.Test

class FitPageTest {
    @Test
    fun `nothing in the wiki's page is wider than the screen, and pictures keep their shape`() {
        val css = FIT_CSS.replace(" ", "")
        assertTrue(css, css.contains("#page-content*{max-width:100%!important;box-sizing:border-box!important}"))
        assertTrue(css, css.contains("#page-contentimg{height:auto!important}"))
        assertTrue(css, css.contains("#page-content{overflow-wrap:break-word}"))
    }

    @Test
    fun `the rule goes in once, however often the page is shown`() {
        assertTrue(FIT_PAGE, FIT_PAGE.contains("getElementById('redacted-fit')"))
        assertTrue(FIT_PAGE, FIT_PAGE.contains(FIT_CSS))
    }

    @Test
    fun `the wiki's mobile top bar and its menu button are not shown`() {
        assertTrue(FIT_CSS, FIT_CSS.replace(" ", "").contains(".mobile-top-bar{display:none!important}"))
    }

    @Test
    fun `boxes narrowed to the screen are centred on load and when a fold or tab opens`() {
        val waits = PAGE_TOUCHES.substringAfter(OUTSIDE_PAGE)
        assertTrue(waits, waits.contains(CENTRE_BOXES))
        assertTrue(CENTRE_BOXES, CENTRE_BOXES.contains("'margin-left','0','important'"))
        assertTrue(CENTRE_BOXES, CENTRE_BOXES.contains(".collapsible-block-link"))
    }

    @Test
    fun `another wiki's page shows without its menus, the English wiki's keeps its own look`() {
        assertTrue(OUTSIDE_CSS, OUTSIDE_CSS.startsWith("#header,#side-bar,"))
        assertTrue(PAGE_TOUCHES, PAGE_TOUCHES.contains(OUTSIDE_PAGE))
        assertTrue(OUTSIDE_PAGE, OUTSIDE_PAGE.contains("""/(^|\.)scp-wiki\.wikidot\.com$/.test(h)"""))
    }

    @Test
    fun `another wiki's row of tags wraps, so it doesn't make the page wider than the screen`() {
        assertTrue(OUTSIDE_CSS, OUTSIDE_CSS.contains(".page-tags a{display:inline-block!important}"))
    }

    @Test
    fun `whatever is still too wide is found by measuring, once the page is there and whenever it changes`() {
        assertTrue(PAGE_TOUCHES, PAGE_TOUCHES.contains("$CENTRE_BOXES;$KEEP_IN}"))
        // Run twice, it still watches once.
        assertTrue(KEEP_IN, KEEP_IN.startsWith("(function(){if(window.redactedKeepIn)return;"))
        assertTrue(KEEP_IN, KEEP_IN.contains("new ResizeObserver(soon).observe(document.body)"))
    }
}
