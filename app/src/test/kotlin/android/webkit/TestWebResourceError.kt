package android.webkit

/** A failed request as the web view reports it; its constructor is open only to its own package. */
class TestWebResourceError(private val code: Int, private val words: String) : WebResourceError() {
    override fun getErrorCode() = code

    override fun getDescription() = words
}
