package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureAddressTest {
    private fun url(src: String) = pictureAddress(src)?.url

    @Test
    fun `knows the wiki's own servers`() {
        listOf(
            "https://scp-wiki.wdfiles.com/local--files/scp-0000/a.jpg",
            "https://scp-wiki.wikidot.com/local--files/scp-0000/a.jpg",
            "/local--files/scp-0000/a.jpg",
            "//scp-wiki.wdfiles.com/a.jpg",
            "HTTPS://SCP-WIKI.WDFILES.COM/a.jpg",
        ).forEach { assertTrue(it, pictureAddress(it)!!.onWiki) }
        assertEquals("https://scp-wiki.wikidot.com/local--files/scp-0000/a.jpg", url("/local--files/scp-0000/a.jpg"))
    }

    @Test
    fun `isn't fooled by names that look like them`() {
        listOf(
            "https://evil-wdfiles.com/a.jpg",
            "https://wdfiles.com.evil.org/a.jpg",
            "https://evil.org/scp-wiki.wdfiles.com/a.jpg",
            "https://evil.org#.wdfiles.com",
            "https://evil.org?.wdfiles.com",
            "https://evil.org\\.wdfiles.com/a.jpg",
        ).forEach { assertFalse(it, pictureAddress(it)?.onWiki == true) }
        assertEquals(PictureAddress("https://i.example.org/a.jpg", "i.example.org", onWiki = false), pictureAddress("https://i.example.org/a.jpg"))
    }

    @Test
    fun `asks over https when the page says http`() {
        assertEquals("https://scp-wiki.wdfiles.com/a.jpg", url("http://scp-wiki.wdfiles.com/a.jpg"))
        assertEquals("https://example.org/a.jpg", url("http://example.org:80/a.jpg"))
    }

    @Test
    fun `refuses everything that isn't a plain web address`() = listOf(
        "", " ", "data:image/png;base64,AAAA", "file:///sdcard/a.jpg", "content://media/1", "javascript:alert(1)", "ftp://example.org/a.jpg",
        "https://example.org//", "https://example.org//?a", "https://example.org///", "https://user@scp-wiki.wdfiles.com/a.jpg", "https://scp-wiki.wdfiles.com:8443/a.jpg", "https:///a.jpg",
    ).forEach { assertNull(it, pictureAddress(it)) }

    @Test
    fun `refuses addresses in the reader's own network`() = listOf(
        "http://localhost/a.jpg", "http://router/a.jpg", "http://192.168.1.1/a.jpg", "http://127.0.0.1/a.jpg", "http://[::1]/a.jpg",
        "http://2130706433/a.jpg", "http://0x7f.1/a.jpg", "http://93.184.216.34/a.jpg", "http://printer.local/a.jpg", "http://nas.home.arpa/a.jpg",
    ).forEach { assertNull(it, pictureAddress(it)) }

    @Test
    fun `reads names with spaces, brackets and foreign letters`() {
        assertEquals("https://scp-wiki.wdfiles.com/old%20lamp%20%5B1%5D.jpg", url("https://scp-wiki.wdfiles.com/old lamp [1].jpg"))
        assertEquals("https://scp-wiki.wdfiles.com/B%C3%A4r%20(1).jpg?a=%7Cb", url(" https://scp-wiki.wdfiles.com/Bär%20(1).jpg?a=|b "))
    }
}
