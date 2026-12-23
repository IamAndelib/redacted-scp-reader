package app.redacted.reader.parser.css

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.rules.Timeout
import kotlin.time.measureTime

class CssReaderTest {
    /** A reader that stops moving through the text fails here instead of stalling the build. */
    @get:org.junit.Rule
    val limit: Timeout = Timeout.seconds(10)

    private fun rules(css: String) = readStyles(css).rules

    private fun Rule.value(property: String) = declarations.last { it.property == property }.value

    @Test
    fun `rules keep their order, selectors and declarations`() {
        val rules = rules(".lamp { display: none; color: red } #door > p, .chair:not(.old) { display:block }")
        assertEquals(listOf(".lamp"), rules[0].selectors.map { it.text })
        assertEquals("none", rules[0].value("display"))
        assertEquals("red", rules[0].value("color"))
        assertEquals(listOf("#door > p", ".chair:not(.old)"), rules[1].selectors.map { it.text })
        assertTrue(rules[0].order < rules[1].order)
    }

    @Test
    fun `important is read and taken off the value, written in any way`() {
        val rule = rules(".a { display: none !important; color: red ! IMPORTANT; opacity: 0 }").single()
        assertEquals(listOf(true, true, false), rule.declarations.map { it.important })
        assertEquals(listOf("none", "red", "0"), rule.declarations.map { it.value })
    }

    @Test
    fun `comments and strings don't end a rule early`() {
        val rule = rules(
            """.a /* } */ { content: "a } b; c"; /* display: none; */ color: blue } .b { color: green }""",
        )
        assertEquals("\"a } b; c\"", rule[0].value("content"))
        assertTrue(rule[0].declarations.none { it.property == "display" })
        assertEquals("green", rule[1].value("color"))
    }

    @Test
    fun `property names are lower case, custom properties keep theirs`() {
        val rule = rules(":root { DISPLAY: none; --Shade: dark; --shade: light }").single()
        assertEquals(listOf("display", "--Shade", "--shade"), rule.declarations.map { it.property })
    }

    @Test
    fun `a stray brace at the top spoils the next rule, with all it holds`() {
        assertEquals(listOf(".b"), rules("} .a { color: red } .b { color: blue }").map { it.selectors.single().text })
    }

    @Test
    fun `inside a block, a broken declaration costs only itself`() {
        // "color: red .b {" reads as a nested rule whose selector is broken; .c and .d still nest in .a.
        val rules = rules(".a { color: red .b { display: none } .c { display: block } garbage ; .d { opacity: 0")
        assertEquals(listOf(".a .c", ".a .d"), rules.map { it.selectors.single().text })
        assertEquals("0", rules.last().value("opacity"))
    }

    @Test
    fun `an unclosed comment or string ends the sheet without a hang`() {
        // A string runs to the end of the text, braces and all; only a line break would spoil it.
        val strung = rules(".a { color: red } .b { content: \"never closed } .c { color: blue }")
        assertEquals(listOf(".a", ".b"), strung.map { it.selectors.single().text })
        val broken = rules(".a { color: red } .b { content: \"broken\n; color: blue }").last()
        assertEquals(listOf("color"), broken.declarations.map { it.property })
        assertEquals(1, rules(".a { color: red } /* never closed .b { color: blue }").size)
    }

    @Test
    fun `media blocks count only where a phone matches them`() {
        val rules = rules(
            """
            @media (max-width: 600px) { .narrow { display: block } }
            @media (min-width: 900px) { .wide { display: block } }
            @media screen { @media (orientation: landscape) { .side { display: none } } .upright { color: red } }
            """,
        )
        assertEquals(listOf(".narrow", ".upright"), rules.map { it.selectors.single().text })
    }

    @Test
    fun `supports applies, unless it asks what is not there`() {
        val rules = rules("@supports (display: grid) { .a { color: red } } @supports not (display: grid) { .b { color: red } }")
        assertEquals(listOf(".a"), rules.map { it.selectors.single().text })
    }

    @Test
    fun `layers are kept and marked, other at-rules are skipped, keyframe names are kept`() {
        val sheet = readStyles(
            """
            @import url("theme.css");
            @font-face { font-family: X; src: url(x.woff) }
            @keyframes Appear { from { opacity: 0 } to { opacity: 1 } }
            @-webkit-keyframes slide { 0% { left: 0 } }
            @layer base { .a { color: red } }
            .b { color: blue }
            """,
        )
        assertEquals(listOf(".a" to true, ".b" to false), sheet.rules.map { it.selectors.single().text to it.layered })
        assertEquals(setOf("Appear", "slide"), sheet.keyframes)
    }

    @Test
    fun `nested rules are flattened`() {
        val rules = rules(".box { color: red; &.shut { display: none } p { opacity: 0 } }")
        assertEquals(listOf(".box", ".box.shut", ".box p"), rules.map { it.selectors.single().text })
        assertEquals("none", rules[1].value("display"))
    }

    @Test
    fun `before and after are told apart from the element they belong to`() {
        val selectors = rules(".a::before, .b:after, .c { content: \"x\" }").single().selectors
        assertEquals(listOf(".a" to "before", ".b" to "after", ".c" to null), selectors.map { it.element to it.pseudo })
    }

    @Test
    fun `specificity is counted as CSS counts it`() {
        fun weight(selector: String) = rules("$selector { color: red }").single().selectors.single().specificity
        assertEquals(Specificity(1, 0, 0), weight("#a"))
        assertEquals(Specificity(0, 2, 1), weight("p.a[title=\"#b.c\"]"))
        assertEquals(Specificity(0, 0, 0), weight(":where(#a, .b) *"))
        assertEquals(Specificity(1, 0, 1), weight("p:not(.a, #b)"))
        assertEquals(Specificity(0, 1, 2), weight("div > .a::before"))
        assertEquals(Specificity(0, 1, 2), weight("div .a:after"))
        assertTrue(Specificity(0, 1, 0) > Specificity(0, 0, 9))
    }

    @Test
    fun `non-breaking spaces count as spaces`() {
        val rule = rules(".a\u00a0{\n\u00a0\u00a0display:\u00a0none;\n}").single()
        assertEquals("none", rule.value("display"))
        assertEquals("#box .lamp", rules("#box\u00a0.lamp { color: red }").single().selectors.single().text)
    }

    @Test
    fun `too long a sheet, too many rules, too heavy a selector, and the rest is left out and counted`() {
        val many = readStyles((1..6_000).joinToString(" ") { ".r$it { color: red }" })
        assertEquals(5_000, many.rules.size)
        assertTrue(many.skipped >= 1_000)
        val heavy = readStyles(List(40) { "div" }.joinToString(" ") + " { display: none } .ok { display: none }")
        assertEquals(listOf(".ok"), heavy.rules.map { it.selectors.single().text })
        val deep = readStyles(":has(:has(:has(.a))) { display: none } .ok { display: none }")
        assertEquals(listOf(".ok"), deep.rules.map { it.selectors.single().text })
        val long = readStyles(".a { color: red } " + "x".repeat(600_000))
        assertEquals(1, long.rules.size)
    }

    @Test
    fun `a megabyte of nonsense reads in well under a second`() {
        for (junk in listOf("{(\"[/*;}".repeat(130_000), "a{".repeat(500_000), "@media all{".repeat(100_000))) {
            // The fastest of three: a busy machine can hold up one, slow code holds up all.
            val took = (1..3).minOf { measureTime { readStyles(junk) } }
            assertTrue("$took", took.inWholeMilliseconds < 1_000)
        }
    }
}
