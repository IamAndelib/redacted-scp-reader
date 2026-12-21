package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Test

/** How wide the wiki shows a picture, so the reader never shows it wider. */
class PictureWidthTest {
    private fun width(html: String) = (WikidotParser().parse("""<div id="page-content">$html</div>""").single() as Block.Image).width

    private fun box(
        style: String,
        img: String = """<img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg" alt="lamp.jpg" class="image"/>""",
    ) = """<div class="scp-image-block block-right" style="$style">$img<div class="scp-image-caption"><p>A lamp.</p></div></div>"""

    @Test
    fun `the box's width in pixels`() = assertEquals(300, width(box("width:300px;")))

    @Test
    fun `the picture's own width comes first`() {
        assertEquals(
            256,
            width(
                box(
                    "width:300px;",
                    """<img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg" style="width: 256px" class="image"/>""",
                ),
            ),
        )
        assertEquals(
            180,
            width(
                box(
                    "width:300px;",
                    """<img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg" width="180" class="image"/>""",
                ),
            ),
        )
    }

    @Test
    fun `a share of the page, or nothing said, leaves the width open`() {
        assertEquals(null, width(box("width:60%;")))
        assertEquals(null, width(box("")))
        assertEquals(
            300,
            width(
                box(
                    "width:300px;",
                    """<img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg" style="width:100%" class="image"/>""",
                ),
            ),
        )
    }

    @Test
    fun `a picture on its own`() = assertEquals(120, width("""<p><img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg" width="120px"/></p>"""))
}
