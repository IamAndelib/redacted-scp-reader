package app.redacted.reader.parser

import app.redacted.reader.model.Acs
import app.redacted.reader.model.Article
import app.redacted.reader.model.ArticleType
import app.redacted.reader.model.Block
import app.redacted.reader.model.ClassLabel
import app.redacted.reader.model.Credit
import app.redacted.reader.model.CreditRole.AUTHOR
import app.redacted.reader.model.CreditRole.REWRITE
import app.redacted.reader.model.DisruptionClass
import app.redacted.reader.model.FileLink
import app.redacted.reader.model.ObjectClass
import app.redacted.reader.model.RiskClass
import app.redacted.reader.model.Span
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A license box citing the page as written [by]. */
internal fun licenseBox(by: String, license: String = "by-sa/3.0") = """
        <div class="licensebox"><div class="collapsible-block">
          <div class="collapsible-block-folded"><a class="collapsible-block-link">License</a></div>
          <div class="collapsible-block-unfolded"><div class="collapsible-block-content"><p>Cite this page as:</p>
            <div class="list-pages-box"><div class="list-pages-item"><blockquote>
              <p>&quot;<a href="/scp-0000">SCP-0000</a>&quot; by $by, from the <a href="https://scpwiki.com">SCP Wiki</a>.
              Licensed under <a href="https://creativecommons.org/licenses/$license/">CC BY-SA</a>.</p></blockquote></div></div>
            <blockquote><p><strong>Author:</strong> a photographer, from the archive</p></blockquote>
          </div></div></div></div>"""

/** The HTML copies the structure of a whole Wikidot page; the words are made up, so no wiki text is stored here. */
class WikiPageTest {
    private fun page(box: String = licenseBox("Ann Vale"), tags: String = "scp euclid _cc statue") = """
        <html><head><title>SCP-0000 - SCP Foundation</title></head><body>
        <div id="side-bar"><p>Menu</p></div>
        <div id="page-title"> SCP-0000 </div>
        <div id="page-content"><div style="text-align: right;"><div class="page-rate-widget-box">
          <span class="rate-points">rating:&nbsp;<span class="number prw54353">+1234</span></span></div></div>
          <p>It hums.</p>$box</div>
        <div class="page-tags"><span>${tags.split(" ").joinToString("") { "<a href=\"/t/$it\">$it</a>" }}</span></div>
        <div id="page-info">page revision: 5, last edited: <span class="odate time_1743596247 format_x">2 Apr</span></div>
        </body></html>"""

    private fun read(html: String, slug: String = "scp-0000"): Article? = WikiPage().article(html, slug)

    @Test
    fun `reads what the page says about itself`() {
        val expected = Article(
            slug = "scp-0000",
            title = "SCP-0000",
            sourceUrl = "https://scpwiki.com/scp-0000",
            type = ArticleType.SCP,
            displayNumber = "0000",
            classes = listOf(ClassLabel(ObjectClass.EUCLID)),
            tags = listOf("scp", "euclid", "statue"),
            rating = 1234,
            credits = listOf(Credit("Ann Vale")),
            license = "CC BY-SA 3.0",
            updatedAt = "2025-04-02T12:17:27Z",
            blocks = listOf(Block.Paragraph(listOf(Span.Text("It hums.")))),
        )
        assertEquals(expected, read(page()))
    }

    @Test
    fun `reads several authors and what they did`() {
        fun credits(by: String) = read(page(licenseBox(by)))?.credits
        val ann = Credit("Ann Vale", AUTHOR)
        assertEquals(listOf(ann, Credit("B. Stone", REWRITE)), credits("Ann Vale, rewritten by B. Stone"))
        assertEquals(
            listOf(ann, Credit("B. Stone", REWRITE), Credit("Cy", REWRITE)),
            credits("Ann Vale, rewritten by B. Stone, then rewritten by Cy"),
        )
        val three = listOf(ann, Credit("B. Stone", AUTHOR), Credit("Cy", AUTHOR))
        assertEquals(three, credits("Ann Vale, B. Stone, &amp; Cy"))
        assertEquals(three, credits("Ann Vale, B. Stone and Cy"))
    }

    @Test
    fun `a page that names no author has no credits, but a license`() {
        val article = read(page(box = ""))!!
        assertEquals(emptyList<Credit>(), article.credits)
        assertEquals("CC BY-SA 3.0", article.license)
    }

    @Test
    fun `reads a newer license`() = assertEquals("CC BY-SA 4.0", read(page(licenseBox("Ann Vale", "by-sa/4.0")))?.license)

    @Test
    fun `reads classes and kinds of pages`() {
        fun tagged(tags: String) = read(page(tags = tags))!!
        assertEquals(listOf(ClassLabel(ObjectClass.ESOTERIC)), tagged("scp esoteric-class").classes)
        assertEquals(ArticleType.TALE, tagged("tale").type)
        assertEquals(ArticleType.GOI_FORMAT, tagged("goi-format").type)
        assertEquals(ArticleType.OTHER, tagged("essay").type)
    }

    @Test
    fun `reads the number from the address`() {
        assertEquals("049-J", read(page(), "scp-049-j")?.displayNumber)
        assertNull(read(page(), "taboo")?.displayNumber)
    }

    @Test
    fun `a page that stops halfway is refused`() {
        assertNull(read(page().substringBefore("<div id=\"page-info\"")))
        assertNull(read(page().substringBefore("<div id=\"page-content\"")))
        assertNull(read(""))
    }

    @Test
    fun `the license of a picture isn't the license of the page`() {
        val pictureOnly = """<div class="licensebox"><blockquote><p><strong>Filename:</strong> a.jpg, under
            <a href="https://creativecommons.org/licenses/by/2.0/">CC BY</a></p></blockquote></div>"""
        val article = read(page(box = pictureOnly))!!
        assertEquals("CC BY-SA 3.0", article.license)
        assertEquals(emptyList<Credit>(), article.credits)
    }

    @Test
    fun `reads the class bar, and takes the class from it when the tags name none`() {
        val bar = """<div class="anom-bar-container clear-2 keter none ekhi warning"><div class="anom-bar"><div class="bottom-box"><div class="text-part">
            <div class="main-class"><div class="contain-class"><div class="class-category">Containment Class:</div><div class="class-text">keter</div></div></div>
            <div class="disrupt-class"><div class="class-text">ekhi</div></div><div class="risk-class"><div class="class-text">warning</div></div>
            </div></div></div></div>"""
        val article = read(page(box = bar + licenseBox("Ann Vale"), tags = "scp _cc"))!!
        assertEquals(Acs(ObjectClass.KETER, 2, null, DisruptionClass.EKHI, RiskClass.WARNING), article.acs)
        assertEquals(listOf(ClassLabel(ObjectClass.KETER)), article.classes)
        assertEquals(listOf(ClassLabel(ObjectClass.EUCLID)), read(page(box = bar + licenseBox("Ann Vale")))!!.classes)
    }

    @Test
    fun `the line at the end of the page names the files before and after`() {
        val line = """<p>« <a href="/scp-0099">SCP-0099</a> | SCP-0000 | <a href="/scp-0101">SCP-0101</a> »</p>"""
        val article = read(page().replace("<p>It hums.</p>", "<p>It hums.</p>$line"))!!
        assertEquals(FileLink("scp-0099", "SCP-0099"), article.previous)
        assertEquals(FileLink("scp-0101", "SCP-0101"), article.next)
        assertEquals(listOf(Block.Paragraph(listOf(Span.Text("It hums.")))), article.blocks)
    }

    @Test
    fun `the page's own style blocks hide its parts, from the head and from the content`() {
        val styled = page().replace("<title>", "<style>#page-content .hush { display: none }</style><title>")
            .replace("<p>It hums.</p>", "<style>.quiet { visibility: hidden }</style><p>It hums.</p><p class=\"hush\">Secret.</p><p class=\"quiet\">Also secret.</p>")
        val words = read(styled)!!.blocks.toString()
        assertTrue(words, "It hums." in words)
        assertFalse(words, "Secret." in words || "Also secret." in words)
    }
}
