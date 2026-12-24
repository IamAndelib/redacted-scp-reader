package app.redacted.reader.parser

import app.redacted.reader.model.Login
import app.redacted.reader.model.LoginField
import app.redacted.reader.model.asksLogin
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

private const val FORM = ".mailform-box"

/** The button that does nothing: the card has its own, with the same word. */
internal const val BUTTON = "a[href=btn-false]:matchesOwn((?i)^log ?in$)"

/** What only a login has: its title, a password, the button that does nothing. Other forms are letters. */
private const val LOGIN_PARTS = ".logint, .passw, $BUTTON"

/** A value that asks the reader for one, such as <YOUR ID>. */
private val Placeholder = Regex("""<your [^>]*>""", RegexOption.IGNORE_CASE)

/** A form that plays a login, directly in front of the fold it opens: the fold has it. */
internal fun Element.isLoginOfFold(): Boolean {
    if (normalName() != "div" || selectFirst(FORM) == null) return false
    val fold = neighbour(Node::nextSibling)?.takeIf { it.hasClass("collapsible-block") || it.hasClass("colmod-block") } ?: return false
    return (selectFirst(LOGIN_PARTS) != null || fold.asksForLogin()) && login() != null
}

/** The login that stands directly in front of this fold. */
internal fun Element.loginBefore(): Login? = neighbour(Node::previousSibling)?.takeIf { it.isLoginOfFold() }?.login()

/** Null as well when there is more in the box than the form, its title and its button: that has to stay on the page. */
private fun Element.login(): Login? {
    if (selectFirst(FORM) == null) return null
    val rest = clone().apply { select("$FORM, .logint, $BUTTON").remove() }
    if (rest.shownText().any(Char::isLetterOrDigit)) return null
    val fields = select("$FORM tr").map { it.loginField() ?: return null }
    return if (fields.isEmpty()) null else Login(selectFirst(".logint")?.text()?.trim().orEmpty(), fields)
}

private fun Element.loginField(): LoginField? {
    val (name, field) = children().takeIf { it.size == 2 } ?: return null
    // The wiki keeps an empty place for its complaints in front of the field.
    val input = field.children().singleOrNull { !it.hasClass("field-error-message") }?.takeIf { it.isTextLine() } ?: return null
    return LoginField(name.text().trim(), input.written())
}

private fun Element.isTextLine() = normalName() == "input" && attr("type").lowercase() in setOf("", "text", "password")

/** A part of the wiki's form that sends a letter. Nobody sends one from here: it is read, not filled in. */
internal fun Element.isFormField(): Boolean =
    (isTextLine() || attr("type") == "checkbox" || normalName() == "textarea" || normalName() == "select") && closest(FORM) != null

/** What a field shows: the author's own words are part of the story, and so are the choices offered. */
internal fun Element.written(): String = when {
    normalName() == "select" -> select("option").filter { it.attr("value").isNotEmpty() }.joinToString(" · ") { it.text().trim() }
    normalName() == "textarea" -> text().trim()
    attr("type") == "checkbox" -> if (hasAttr("checked")) "☑" else "☐"
    else -> attr("value").trim().takeUnless(Placeholder::matches).orEmpty()
}

private fun Element.asksForLogin(): Boolean {
    val label: Element? = selectFirst(".collapsible-block-link, .colmod-link-top a")
    return label != null && asksLogin(label.text())
}

/** The next element in one direction, when there is nothing to see between. */
private fun Element.neighbour(next: (Node) -> Node?): Element? =
    generateSequence(next(this), next).firstOrNull { !it.showsNoWords() } as? Element

private fun Node.showsNoWords(): Boolean = when (this) {
    is TextNode -> isBlank
    is Element -> normalName() == "br" || (normalName() == "p" && text().isBlank() && children().all { it.normalName() == "br" })
    else -> true
}
