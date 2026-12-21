package app.redacted.reader.original

import app.redacted.reader.model.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoStillTest {
    @Test
    fun `a YouTube video's still comes from YouTube's picture server`() {
        assertEquals("https://i.ytimg.com/vi/abcDEF12_-x/hqdefault.jpg", videoStill(Block.Video.YOUTUBE, "abcDEF12_-x"))
    }

    @Test
    fun `other sites have no still, and the card stays dark`() {
        assertNull(videoStill(Block.Video.VIMEO, "76979871"))
        assertNull(videoStill("dailymotion", "x"))
    }
}
