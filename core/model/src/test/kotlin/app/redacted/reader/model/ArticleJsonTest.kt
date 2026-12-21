package app.redacted.reader.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ArticleJsonTest {
    private val article = Article(
        slug = "scp-0000",
        title = "SCP-0000",
        type = ArticleType.SCP,
        flags = setOf(ArticleFlag.JOKE, ArticleFlag.PARTIAL),
        sourceUrl = "https://scpwiki.com/scp-0000",
        classes = listOf(ClassLabel(ObjectClass.EUCLID), ClassLabel(ObjectClass.ESOTERIC, "Hiemal")),
        acs = Acs(ObjectClass.EUCLID, disruption = DisruptionClass.VLAM, risk = RiskClass.CAUTION),
        credits = listOf(Credit("Someone")),
        blocks = listOf(
            Block.Heading(2, listOf(Span.Text("Description"))),
            Block.Collapsible("+ Open", "- Close", listOf(Block.Paragraph(listOf(Span.Bold(listOf(Span.Text("Hi"))))))),
            Block.Divider,
        ),
    )

    @Test
    fun `an article survives being saved and read back`() {
        val json = ArticleJson.encodeToString(Article.serializer(), article)
        assertEquals(article, ArticleJson.decodeFromString(Article.serializer(), json))
    }

    @Test
    fun `a block type from a newer version doesn't break the article`() {
        val json = """{"slug":"a","title":"A","type":"SCP","sourceUrl":"u","blocks":[
            {"type":"hologram","depth":3},{"type":"divider"}]}"""
        val blocks = ArticleJson.decodeFromString(Article.serializer(), json).blocks
        assertEquals(listOf(Block.Unsupported(""), Block.Divider), blocks)
    }

    @Test
    fun `an article saved before withheld hints, picture widths, logs and clippings still reads`() {
        val json = """{"slug":"a","title":"A","type":"SCP","sourceUrl":"u","blocks":[
            {"type":"unsupported","html":"<div></div>"},{"type":"image","src":"https://scp-wiki.wdfiles.com/a.jpg"}]}"""
        val blocks = ArticleJson.decodeFromString(Article.serializer(), json).blocks
        assertEquals(listOf(Block.Unsupported("<div></div>"), Block.Image("https://scp-wiki.wdfiles.com/a.jpg")), blocks)
    }

    @Test
    fun `logs, clippings and videos survive being saved`() {
        val saved = article.copy(
            blocks = listOf(
                Block.Log(
                    "Interview",
                    listOf(LogField("Interviewer", listOf(Span.Text("Dr. Vale")))),
                    listOf(
                        LogLine.Marker("<Begin>"),
                        LogLine.Said("Dr. Vale", listOf(Span.Text("Hi."))),
                        LogLine.Action(listOf(Span.Text("[Sits.]"))),
                    ),
                ),
                Block.Clipping(listOf(Span.Text("Lamp")), dateline = listOf(listOf(Span.Text("1962")))),
                Block.Video(Block.Video.VIMEO, "123"),
            ),
        )
        assertEquals(saved, ArticleJson.decodeFromString(Article.serializer(), ArticleJson.encodeToString(Article.serializer(), saved)))
    }

    @Test
    fun `plain text drops formatting and footnote numbers`() {
        val spans = listOf(
            Span.Text("It "),
            Span.Bold(listOf(Span.Text("moves"), Span.FootnoteRef(1))),
            Span.LineBreak,
            Span.Link("/scp-173", listOf(Span.Text("See"))),
        )
        assertEquals("It moves\nSee", spans.plainText())
    }

    @Test
    fun `values from a newer version don't break the article`() {
        val json = """{"slug":"a","title":"A","type":"OPERA","flags":["JOKE","SUNG"],"sourceUrl":"u",
            "classes":[{"main":"NEBULOUS","label":"Nebulous"}],"acs":{"containment":"NEBULOUS","risk":"MILD"},
            "blocks":[{"type":"paragraph","spans":[{"type":"ruby","base":"x"},{"type":"text","text":"Hi"}]}]}"""
        val article = ArticleJson.decodeFromString(Article.serializer(), json)
        assertEquals(ArticleType.OTHER, article.type)
        assertEquals(setOf(ArticleFlag.JOKE, ArticleFlag.UNKNOWN), article.flags)
        assertEquals(listOf(ClassLabel(ObjectClass.ESOTERIC, "Nebulous")), article.classes)
        assertEquals(Acs(ObjectClass.ESOTERIC, risk = null), article.acs)
        assertEquals(listOf(Block.Paragraph(listOf(Span.Unsupported, Span.Text("Hi")))), article.blocks)
    }
}
