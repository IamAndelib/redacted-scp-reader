package app.redacted.reader.data

import app.redacted.reader.model.isSlug
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionSpec
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The address of the wiki. Test builds can use a copy on the developer's computer, and then set [pictures] too, because
 * pictures have their own servers.
 */
data class WikiBase(val url: String, val pictures: String? = null)

internal sealed interface PageResult {
    /** [slug] is where the page was found: the wiki forwards some numbers, such as 4000, to a page with another name. */
    data class Page(val slug: String, val html: String) : PageResult

    data object NotFound : PageResult

    data object Offline : PageResult

    /** The wiki answered with an error, with something unusable, or not in time. */
    data object Failed : PageResult
}

/**
 * The connection to the wiki. It tells the wiki the app's name and version, nothing about the phone or the reader.
 * With [encryptedOnly], an address without encryption is refused before anything is sent.
 */
internal fun wikiHttp(version: String, encryptedOnly: Boolean, callTimeout: Duration = 30.seconds): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(10.seconds)
    .callTimeout(callTimeout)
    .followRedirects(false)
    .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS) + if (encryptedOnly) emptyList() else listOf(ConnectionSpec.CLEARTEXT))
    .addInterceptor { chain ->
        chain.proceed(chain.request().newBuilder().header("User-Agent", "REDACTED-Reader/$version").build())
    }
    .build()

/** Fetches pages from the wiki, and leaves it alone for a while after an error. [clock] counts milliseconds. */
internal class WikiClient(private val http: OkHttpClient, base: WikiBase, clock: () -> Long) {
    private val home = base.url.toHttpUrl()
    private val pause = Pause(clock)

    /** The page [slug], or a later [part] of a file that has several. */
    suspend fun page(slug: String, part: Int = 0): PageResult {
        if (!isSlug(slug)) return PageResult.NotFound
        if (pause.isOn) return PageResult.Failed
        var address = address(slug)
        if (part > 0) address = address.newBuilder().addPathSegment("offset").addPathSegment("$part").build()
        repeat(MAX_FORWARDS + 1) {
            when (val answer = get(address)) {
                is Answer.Done -> return answer.result
                is Answer.Forward -> address = answer.to
            }
        }
        return PageResult.Failed
    }

    /** The author's own page in the frame at [address], such as `/scp-0000/html/…`, or null. */
    suspend fun frame(address: String): String? {
        if (pause.isOn) return null
        val full = home.resolve(address)?.takeIf { it.host == home.host && it.port == home.port } ?: return null
        val answer = when (val first = get(full, ::toFiles)) {
            is Answer.Done -> first
            is Answer.Forward -> get(first.to, ::toFiles)
        }
        return ((answer as? Answer.Done)?.result as? PageResult.Page)?.html
    }

    /** The wiki keeps what stands in frames on the server of its files, where its pictures and sounds are too. */
    private fun toFiles(to: HttpUrl): Boolean = to.scheme == home.scheme && to.port == home.port &&
        (to.host == home.host || to.host.endsWith(".wdfiles.com")) && to.pathSegments.first() == "local--html"

    /** Only to another page of the wiki: another server would learn who reads what. */
    private fun toPage(to: HttpUrl): Boolean = to.pathSegments.singleOrNull()?.takeIf(::isSlug)?.let { to == address(it) } == true

    private fun address(slug: String) = home.newBuilder().addPathSegment(slug).build()

    private sealed interface Answer {
        data class Done(val result: PageResult) : Answer

        data class Forward(val to: HttpUrl) : Answer
    }

    private suspend fun get(address: HttpUrl, mayForward: (HttpUrl) -> Boolean = ::toPage): Answer =
        suspendCancellableCoroutine { waiting ->
            val call = http.newCall(Request.Builder().url(address).build())
            waiting.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) = waiting.resume(Answer.Done(problem(e)))

                override fun onResponse(call: Call, response: Response) {
                    val answer = try {
                        response.use { read(it, mayForward) }
                    } catch (e: IOException) {
                        Answer.Done(problem(e))
                    }
                    waiting.resume(answer)
                }
            })
        }

    private fun read(response: Response, mayForward: (HttpUrl) -> Boolean): Answer {
        val address = response.request.url
        return when {
            response.isSuccessful -> Answer.Done(page(address, response))

            response.code == 404 -> Answer.Done(PageResult.NotFound)

            response.isRedirect ->
                response.header("Location")?.let(address::resolve)?.takeIf(mayForward)?.let(Answer::Forward)
                    ?: Answer.Done(PageResult.Failed)

            else -> {
                pause.after(response)
                Answer.Done(PageResult.Failed)
            }
        }
    }

    private fun page(address: HttpUrl, response: Response): PageResult =
        if (response.body.contentType()?.run { type == "text" && subtype == "html" } != true) {
            PageResult.Failed
        } else if (response.body.source().request(MAX_BYTES + 1)) {
            PageResult.Failed
        } else {
            PageResult.Page(address.pathSegments.first(), response.body.string())
        }

    /** A server can have several addresses. [e] is the failure of one, the others are in its suppressed list. */
    private fun problem(e: IOException): PageResult {
        val unreachable = (e.suppressed.asList() + e).all {
            it is UnknownHostException || it is ConnectException || it is NoRouteToHostException
        }
        return if (unreachable) PageResult.Offline else PageResult.Failed
    }

    private companion object {
        const val MAX_FORWARDS = 5
        const val MAX_BYTES = 5_000_000L
    }
}
