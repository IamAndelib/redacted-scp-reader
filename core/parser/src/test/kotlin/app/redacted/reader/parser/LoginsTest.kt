package app.redacted.reader.parser

import app.redacted.reader.model.Block
import app.redacted.reader.model.Login
import app.redacted.reader.model.LoginField
import app.redacted.reader.model.answer
import app.redacted.reader.model.asksLogin
import app.redacted.reader.model.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The forms are those of the wiki's two fake logins; the words are made up. */
class LoginsTest {
    private fun field(name: String, value: String) = """<div class="mailform-box"><form action="javascript:send()"><table class="form">
        <tr><td>$name</td><td><input class="text" name="name" size="30" type="text" value="$value"/></td></tr></table></form>
        <div style="display: none;">0a1b2c_1797823405</div></div>"""

    private val fold = """<div class="collapsible-block"><div class="collapsible-block-folded"><a class="collapsible-block-link"
        href="javascript:;">Login</a></div><div class="collapsible-block-unfolded" style="display:none">
        <div class="collapsible-block-unfolded-link"><a class="collapsible-block-link" href="javascript:;">Logout</a></div>
        <div class="collapsible-block-content"><p>The lamp hums.</p></div></div></div>"""

    private fun parse(html: String) = WikidotParser().parse("""<div id="page-content">$html</div>""")

    @Test
    fun `an ID and a password go to the fold behind them, as the author typed them`() {
        val page = """<div class="fakeprot">${field("ID", "o.orchard@example.scp")}<div class="passw">${field("PASSWORD", "・・・・")}</div></div>"""
        val login = (parse("$page <p><br/></p>\n$fold").single() as Block.Collapsible).login
        assertEquals(Login("", listOf(LoginField("ID", "o.orchard@example.scp"), LoginField("PASSWORD", "・・・・"))), login)
    }

    @Test
    fun `a login with a title and a false button is one card, and a placeholder is an empty field`() {
        val page = """<div class="log-form"><p><span class="logint"><br/> SHEDNET LOGIN<br/></span></p>
            <div class="input-container">${field("name", "&lt;YOUR ID&gt;")}</div><br/><a class="btn-false" href="btn-false">Login</a></div>"""
        val login = (parse(page + fold).single() as Block.Collapsible).login
        assertEquals(Login("SHEDNET LOGIN", listOf(LoginField("name", ""))), login)
    }

    @Test
    fun `words beside the form, or between it and the fold, keep it on the page`() {
        val form = field("Name", "O. Orchard")
        listOf("<div><p>Sign here.</p>$form</div>$fold", "<div>$form</div><p>Then wait.</p>$fold", "<div>$form</div>").forEach { page ->
            val blocks = parse(page)
            assertEquals(page, null, blocks.filterIsInstance<Block.Collapsible>().singleOrNull()?.login)
            assertTrue(page, blocks.plainText().run { contains("Name") && contains("O. Orchard") })
            assertFalse(page, blocks.any { it is Block.Unsupported })
        }
    }

    @Test
    fun `a form with a password logs in, whatever its fold is called`() {
        val page = """<div class="fakeprot">${field("ID", "")}<div class="passw">${field("PASSWORD", "")}</div></div>""" + fold.replace("Login", "Connect")
        val joined = parse(page).single() as Block.Collapsible
        assertEquals("Connect", joined.showLabel)
        assertEquals(listOf("ID", "PASSWORD"), joined.login?.fields?.map { it.name })
    }

    @Test
    fun `the wiki's empty place for complaints in front of a field changes nothing`() {
        val form = { name: String -> field(name, "").replace("<input", """<div class="field-error-message"></div><input""") }
        val page = """<div class="fakeprot">${form("ID")}<div class="passw">${form("PASSWORD")}</div></div>""" + fold
        val joined = parse(page).single() as Block.Collapsible
        assertEquals(listOf("ID", "PASSWORD"), joined.login?.fields?.map { it.name })
    }

    @Test
    fun `a letter with a fold behind it isn't a login`() {
        val blocks = parse("<div>${field("Your last wish:", "")}</div>" + fold.replace("Login", "Send").replace("Logout", "Sent"))
        assertEquals(null, blocks.filterIsInstance<Block.Collapsible>().single().login)
        assertTrue(blocks.plainText().contains("Your last wish:"))
    }

    @Test
    fun `the other fields of a form say what is written in them`() {
        val rows = listOf(
            "<textarea rows=\"5\">We ate soup.\n\nIt rained.</textarea>",
            """<select><option value="">-- Please select --</option><option value="a"> Lamp </option><option value="b"> Wick </option></select>""",
            """<input type="checkbox"/><div class="sub">Lamps may watch.</div>""",
        ).joinToString("") { "<tr><td>Name</td><td>$it</td></tr>" }
        val table = parse("""<div class="mailform-box"><form><table class="form">$rows</table></form></div>""").single() as Block.Table
        assertEquals(listOf("We ate soup.\n\nIt rained.", "Lamp · Wick", "☐\nLamps may watch."), table.rows.map { it[1].blocks.plainText() })
    }

    @Test
    fun `a label that asks for credentials plays a login too`() {
        fun asks(label: String) = Block.Collapsible(label, "", emptyList()).asksLogin
        listOf(
            "Login", "+ Enter Credentials", "[INPUT LEVEL 4/0000 SECURITY CREDENTIALS]", "LEVEL 3 CREDENTIAL REQUIRED", "Log In",
            "PLEASE SIGN IN", "+ Shed 4: enter password", "PASS PHRASE?", "Login to the shed",
        ).forEach { assertTrue(it, asks(it)) }
        listOf(
            "+ Entry added to log on a Monday",
            "+ Video Log Incident 4",
            "Interview log in the shed",
            "Verified lamps",
            "+ Open",
            "Blogin",
        ).forEach { assertFalse(it, asks(it)) }
    }

    @Test
    fun `the page answers when its label does more than close`() {
        fun answer(hide: String) = Block.Collapsible("+ Enter credentials", hide, emptyList()).answer
        listOf("Logout", "- Log out", "[SIGN OFF]", "- CLOSE FILE", "▲ Hide the lamps ▲", "- Enter credentials", "--", "")
            .forEach { assertEquals(it, null, answer(it)) }
        listOf("Welcome, keeper. Log out?", "- ERROR", "PASSWORD INVALID", "Closed rooms greet you")
            .forEach { assertEquals(it, it, answer(it)) }
    }
}
