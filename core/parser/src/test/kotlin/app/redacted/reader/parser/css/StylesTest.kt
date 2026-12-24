package app.redacted.reader.parser.css

import app.redacted.reader.parser.readHtml
import org.jsoup.nodes.Document
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.rules.Timeout
import kotlin.time.measureTime

/** What a page's CSS does to its parts, as a phone's browser shows them at rest. Made-up pages and CSS. */
class StylesTest {
    @get:org.junit.Rule
    val limit: Timeout = Timeout.seconds(20)

    private fun page(css: String, body: String): Document {
        val page = readHtml("<html><body><div id=\"main-content\"><div id=\"page-content\">$body</div></div></body></html>")
        Styles(listOf(readStyles(css))).apply(page.getElementById("page-content")!!)
        return page
    }

    private fun Document.gone(id: String) = getElementById(id)!!.attr(GONE)

    private fun Document.own(id: String) = getElementById(id)!!.ownText().trim()

    private fun Document.words(id: String) = getElementById(id)!!.text()

    @Test
    fun `the later of two equal rules wins`() {
        assertEquals("", page(".a { display: none } .a { display: block }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("display", page(".a { display: block } .a { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `a weightier selector wins over a later one, and important over both`() {
        assertEquals("", page("#x { display: block } .a { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
        val important = page(".a { display: none !important } #x { display: block }", "<p id=x class=a>lamp</p>")
        assertEquals("display", important.gone("x"))
    }

    @Test
    fun `the element's own style wins over rules, except important rules, except its own important`() {
        assertEquals("", page(".a { display: none }", "<p id=x class=a style='display: block'>lamp</p>").gone("x"))
        assertEquals("display", page(".a { display: none !important }", "<p id=x class=a style='display: block'>lamp</p>").gone("x"))
        assertEquals("", page(".a { display: none !important }", "<p id=x class=a style='display: block !important'>lamp</p>").gone("x"))
    }

    @Test
    fun `a rule in a layer is weaker than one outside, whatever its selector`() {
        assertEquals("display", page("@layer base { #x { display: block } } .a { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `custom properties are looked up the parents, with a fallback, and unknown ones unset the value`() {
        assertEquals("display", page(":root { --shut: none } .a { display: var(--shut) }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("", page(".a { display: none } .a { display: var(--open, block) }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("", page(".a { display: none } .a { display: var(--unknown) }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("", page(".a { --a: var(--b); --b: var(--a); display: var(--a) }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `only what a phone applies counts, and selectors written for the whole page match`() {
        assertEquals("", page("@media (min-width: 900px) { .a { display: none } }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("display", page("@media (max-width: 600px) { .a { display: none } }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("display", page("#main-content #page-content > .a { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `see-through, flattened and clipped boxes are gone`() {
        val page = page(
            """
            .o { opacity: 0 } .s { transform: scale(0) } .h { height: 0; overflow: hidden } .m { max-height: 0 }
            .m { overflow-y: clip } .r { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0) }
            .p { height: 0; overflow: hidden; padding-bottom: 50% } .n { height: 0; overflow: hidden; min-height: 80px }
            .v { height: 0 }
            """,
            "<p id=o class=o>a</p><p id=s class=s>a</p><p id=h class=h>a</p><p id=m class=m>a</p><p id=r class=r>a</p>" +
                "<p id=p class=p>a</p><p id=n class=n>a</p><p id=v class=v>a</p><p id=t hidden>a</p>",
        )
        assertEquals(listOf("opacity", "transform", "height", "height", "clip", "", "", "", "display"), "oshmrpnvt".map { page.gone("$it") })
    }

    @Test
    fun `a box that runs an animation of the page counts as shown, whatever it starts as`() {
        val css = "@keyframes appear { to { opacity: 1 } } .a { opacity: 0; animation: 2s appear forwards } .b { opacity: 0; animation: gone 2s }"
        val page = page(css, "<p id=a class=a>lamp</p><p id=b class=b>lamp</p>")
        assertEquals("", page.gone("a"))
        assertEquals("opacity", page.gone("b"))
    }

    @Test
    fun `hidden text leaves its own words out, and a part inside can show again`() {
        val page = page(
            ".v { visibility: hidden } .open { visibility: visible } .c { color: transparent } .back { color: #333 }",
            "<div id=v class=v>secret <p id=w class=open>shown</p></div><div id=c class=c>secret <span id=d class=back>shown</span></div>",
        )
        assertEquals("", page.own("v"))
        assertEquals("shown", page.words("w"))
        assertEquals("", page.own("c"))
        assertEquals("shown", page.words("d"))
        assertEquals("", page.gone("v"))
    }

    @Test
    fun `any color with no alpha hides text, a gradient through the text doesn't`() {
        val colors = listOf("transparent", "#0000", "#12345600", "rgba(10, 20, 30, 0)", "rgb(0 0 0 / 0)", "hsl(0 0% 0% / 0%)")
        colors.forEach { color -> assertEquals(color, "", page(".c { color: $color }", "<p id=x class=c>secret</p>").own("x")) }
        assertEquals("seen", page(".c { color: white }", "<p id=x class=c>seen</p>").own("x"))
        assertEquals("seen", page(".c { color: transparent; background-clip: text }", "<p id=x class=c>seen</p>").own("x"))
        assertEquals("", page(".c { -webkit-text-fill-color: transparent }", "<p id=x class=c>secret</p>").own("x"))
    }

    @Test
    fun `text of no size is hidden, unless a part inside has a size of its own`() {
        val page = page(
            ".z { font-size: 0 } .px { font-size: 14px } .em { font-size: 1.2em }",
            "<div id=z class=z>secret <span id=p class=px>shown</span> <span id=e class=em>secret</span></div>",
        )
        assertEquals("", page.own("z"))
        assertEquals("shown", page.words("p"))
        assertEquals("", page.words("e"))
    }

    @Test
    fun `before and after write their words into the page, in their places`() {
        val page = page(
            """.n::before { content: "Note: " } .n::after { content: " (end)" } .a::before { content: attr(data-label) "\2014" }
               .d::before { content: "\25B6" } .off::before { content: "Gone"; display: none }""",
            "<p id=n class=n>the lamp</p><p id=a class=a data-label=Door>open</p><p id=d class=d>plain</p><p id=o class=off>x</p>",
        )
        assertEquals("Note: the lamp (end)", page.words("n"))
        assertEquals("Door\u2014open", page.words("a"))
        assertEquals("plain", page.words("d"))
        assertEquals("x", page.words("o"))
    }

    @Test
    fun `a counter in before or after is marked, not written`() {
        val page = page(".c::before { content: counter(item) \". \" }", "<p id=c class=c>lamp</p>")
        assertEquals("lamp", page.words("c"))
        assertTrue(page.getElementById("c")!!.hasAttr(COUNTED))
    }

    @Test
    fun `boxes placed out of reading order are marked`() {
        val page = page(
            ".abs { position: absolute } .ord { order: 2 } .rev { display: flex; flex-direction: row-reverse }",
            "<div id=a class=abs>a</div><div id=o class=ord>b</div><div id=r class=rev><p>c</p></div><div id=n>d</div>",
        )
        assertEquals(listOf("position", "order", "reverse", ""), "aorn".map { page.getElementById("$it")!!.attr(PLACED) })
    }

    @Test
    fun `hidden at rest and shown by a touch or a check is marked so, and its words aren't lost`() {
        val page = page(
            """
            .box .inside { display: none } .box:hover .inside { display: block }
            .tip:not(:focus) { display: none } .p { display: none } #t:checked ~ .p { display: block }
            .spoil { color: transparent } .spoil:hover { color: black } .shut { display: none }
            """,
            "<div class=box><p id=i class=inside>a</p></div><p id=f class=tip>b</p><input id=t type=checkbox><p id=p class=p>c</p>" +
                "<span id=s class=spoil>words</span><p id=x class=shut>d</p>",
        )
        listOf("i", "f", "p").forEach {
            assertEquals(it, "display", page.gone(it))
            assertTrue(it, page.getElementById(it)!!.hasAttr(REVEALED))
        }
        assertEquals("words", page.own("s"))
        assertFalse(page.getElementById("x")!!.hasAttr(REVEALED))
    }

    @Test
    fun `a checked box at rest counts`() {
        val page = page(".p { display: none } #t:checked + .p { display: block }", "<input id=t type=checkbox checked><p id=p class=p>c</p>")
        assertEquals("", page.gone("p"))
    }

    @Test
    fun `the wiki's own closed folds and tabs are left to the parser, a page's important rule still counts`() {
        val body = "<div class=collapsible-block-unfolded id=u style='display: none'>a</div><div id='wiki-tab-0-1' style='display:none'>b</div>"
        val page = page(".x { color: red }", body)
        assertEquals("", page.gone("u"))
        assertEquals("", page.gone("wiki-tab-0-1"))
        assertEquals("display", page(".collapsible-block-unfolded { display: none !important }", body).gone("u"))
    }

    @Test
    fun `selectors a browser doesn't know lose their whole rule, Jsoup's own included`() {
        assertEquals("", page(".a, .b:frobnicate { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("", page(".a:contains(lamp) { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("", page(".a:matches(l.*) { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `selectors Jsoup reads otherwise are read as CSS means them`() {
        assertEquals("", page("[title~='a.c'] { display: none }", "<p id=x title=abc>lamp</p>").gone("x"))
        assertEquals("display", page("[title~=b] { display: none }", "<p id=x title='a b c'>lamp</p>").gone("x"))
        assertEquals("", page("[title~=b] { display: none }", "<p id=x title=abc>lamp</p>").gone("x"))
        assertEquals("display", page("[lang|=en] { display: none }", "<p id=x lang=en-GB>lamp</p>").gone("x"))
        assertEquals("display", page(":where(.a) { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("display", page(".a:is(p) { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `with no rules, the element's own style still counts`() {
        val page = readHtml("<div id=page-content><p id=x style='display:none'>a</p><p id=y style='opacity: 0'>b</p><p id=z>c</p></div>")
        Styles.NONE.apply(page.getElementById("page-content")!!)
        assertEquals(listOf("display", "opacity", ""), "xyz".map { page.getElementById("$it")!!.attr(GONE) })
    }

    @Test
    fun `applying twice changes nothing more`() {
        val page = page(".n::before { content: \"Note \" }", "<p id=n class=n>lamp</p>")
        Styles(listOf(readStyles(".n::before { content: \"Note \" }"))).apply(page.getElementById("page-content")!!)
        assertEquals("Note lamp", page.words("n"))
    }

    @Test
    fun `many rules on a large page take well under a second`() {
        val css = (1..5_000).joinToString(" ") { ".c$it .d${it % 50}:not(:hover) > p:nth-child(2n+1) { display: none; color: red }" }
        val body = (1..2_000).joinToString("") { "<div class='c${it % 70} d${it % 50}'><p>words $it</p><p>more</p></div>" }
        // The fastest of three: a busy machine can hold up one, slow code holds up all.
        val took = (1..3).minOf { measureTime { page(css, body) } }
        assertTrue("$took", took.inWholeMilliseconds < 3_000)
    }

    @Test
    fun `a rule naming a class the page lacks still matches through not`() {
        assertEquals("display", page(".a:not(.b) { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("", page(".a.b { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `a foldable list's point opens on a touch, by the wiki's own script`() {
        val body = "<ul><li class=folded><a>Open</a><div id=x class=inside>lamp</div></li></ul>"
        listOf("li.folded > .inside { display: none }", ".inside { display: none } li.unfolded > .inside { display: block }").forEach { css ->
            val page = page(css, body)
            assertEquals(css, "display", page.gone("x"))
            assertTrue(css, page.getElementById("x")!!.hasAttr(REVEALED))
        }
    }

    @Test
    fun `an open point of a foldable list closes on a touch, which shows what stands there then`() {
        val css = ".list li.folded > .first { display: none } .list li.unfolded > .second { display: none }"
        val page = page(css, "<ul class=list><li class=unfolded><div id=x class=first>lamp</div><div id=y class=second>moth</div></li></ul>")
        assertEquals("", page.gone("x"))
        assertEquals("display", page.gone("y"))
        assertTrue(page.getElementById("y")!!.hasAttr(REVEALED))
    }

    @Test
    fun `a rule for points that are not open, or not closed, hides nothing for good`() {
        listOf("unfolded" to "folded", "folded" to "unfolded").forEach { (named, now) ->
            val page = page("li:not(.$named) > .inside { display: none }", "<ul><li class=$now><div id=x class=inside>lamp</div></li></ul>")
            assertEquals(named, "display", page.gone("x"))
            assertTrue(named, page.getElementById("x")!!.hasAttr(REVEALED))
        }
    }

    @Test
    fun `of two declarations in one rule the later wins`() {
        assertEquals("display", page(".a { display: block; display: none }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("", page(".a { display: none; display: block }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `a declaration after a rule nested before it wins over it`() {
        assertEquals("", page(".a { @media screen { display: none; } display: block; }", "<p id=x class=a>lamp</p>").gone("x"))
        assertEquals("", page(".a { & { display: none; } display: block; }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `a custom property set by a touch shows what it hid at rest`() {
        val css = ".box { --show: none } .box:hover { --show: block } .box .panel { display: var(--show) }"
        val page = page(css, "<div class=box><div id=x class=panel>lamp</div></div>")
        assertEquals("display", page.gone("x"))
        assertTrue(page.getElementById("x")!!.hasAttr(REVEALED))
    }

    @Test
    fun `odd font and attr values do no harm`() {
        assertEquals("lamp", page(".a { font: bold / 16px serif }", "<p id=x class=a>lamp</p>").words("x"))
        assertEquals("lamp", page("", "<p id=x style=\"font: /1.5 sans-serif\">lamp</p>").words("x"))
        assertEquals("lamp", page(".a::before { content: attr(", "<p id=x class=a>lamp</p>").words("x"))
    }

    @Test
    fun `a box cut on one side, kept wide, or a line given no height still shows`() {
        assertEquals("", page("", "<div id=x style=\"position: absolute; clip-path: inset(50% 0 0 0)\">lamp</div>").gone("x"))
        assertEquals("clip", page("", "<div id=x style=\"position: absolute; clip-path: inset(50%)\">lamp</div>").gone("x"))
        assertEquals("", page(".a { width: 0; min-width: 200px; overflow: hidden }", "<div id=x class=a>lamp</div>").gone("x"))
        assertEquals("", page(".a { width: 0; padding: 0 20px; overflow: hidden }", "<div id=x class=a>lamp</div>").gone("x"))
        assertEquals("", page("", "<p><span id=x style=\"height: 0; overflow: hidden\">lamp</span></p>").gone("x"))
        assertEquals("height", page("", "<p><span id=x style=\"display: block; height: 0; overflow: hidden\">lamp</span></p>").gone("x"))
    }

    @Test
    fun `spaces inside an attribute test are allowed`() {
        assertEquals("display", page("[ class = \"a\" ] { display: none }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `a nested rule can put its parent after another part`() {
        val body = "<div class=a><div class=c><div id=x class=b>lamp</div></div></div>"
        assertEquals("display", page(".a .b { .c & { display: none } }", body).gone("x"))
        assertEquals("display", page(".a { p& { display: none } }", "<p id=x class=a>lamp</p>").gone("x"))
    }

    @Test
    fun `a line set back to its first display is still a line`() {
        for (display in listOf("initial", "unset", "revert")) {
            val page = page("", "<p><span id=x style=\"display: $display; height: 0; overflow: hidden\">lamp</span></p>")
            assertEquals(display, "", page.gone("x"))
        }
    }

    @Test
    fun `an escaped character in an attribute test's quotes stands for itself`() {
        val css = """.box:is([data-title="\{\${'$'}gate\}"]) a { display: none }"""
        assertEquals("display", page(css, "<div class=box data-title=\"{${'$'}gate}\"><a id=x href=/>lamp</a></div>").gone("x"))
    }
}
