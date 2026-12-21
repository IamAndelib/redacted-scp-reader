package app.redacted.reader.parser

import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaTest {
    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    @Test
    fun `a footnote that is only a picture keeps it`() {
        val notes = parse(
            """<div class="footnotes-footer"><div class="title">Footnotes</div>
            <div class="footnote-footer" id="footnote-4"><a href="javascript:;">4</a>. <img src="https://scp-wiki.wdfiles.com/local--files/scp-0000/lamp.jpg" alt="lamp.jpg" class="image"/></div></div>""",
        ).single() as Block.Footnotes
        assertTrue(notes.notes.single().more.single() is Block.Image)
    }

    @Test
    fun `videos from YouTube and Vimeo are videos`() {
        assertEquals(
            Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"),
            parse("""<iframe src="https://www.youtube.com/embed/abcDEF12_-x?rel=0" width="560" height="315"></iframe>""").single(),
        )
        assertEquals(
            Block.Video(Block.Video.YOUTUBE, "abcDEF12_-x"),
            parse("""<iframe src="//www.youtube-nocookie.com/embed/abcDEF12_-x"></iframe>""").single(),
        )
        assertEquals(
            Block.Video(Block.Video.VIMEO, "123456"),
            parse("""<iframe src="https://player.vimeo.com/video/123456"></iframe>""").single(),
        )
    }

    @Test
    fun `other frames stay withheld`() {
        assertTrue(parse("""<iframe src="https://example.org/embed/abc"></iframe>""").single() is Block.Unsupported)
    }
}
