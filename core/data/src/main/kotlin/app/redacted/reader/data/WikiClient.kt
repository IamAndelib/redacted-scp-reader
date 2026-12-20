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

/** The address of the wiki. Test builds can use a copy on the developer's computer. */
data class WikiBase(val url: String)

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
internal fun wikiHttp(
    version: String,
    encryptedOnly: Boolean,
    callTimeout: Duration = 30.seconds,
): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(10.seconds)
    .callTimeout(callTimeout)
    .followRedirects(false)
    .connectionSpecs(listOf(ConnectionSpec.MODERN_TLS) + if (encryptedOnly) emptyList() else listOf(ConnectionSpec.CLEARTEXT))
    .addInterceptor { chain ->
        chain.proceed(chain.request().newBuilder().header("User-Agent", "REDACTED-Reader/$version").build())
    }
    .build()

/** Fetches pages from the wiki, and leaves it alone for a while after an error. [clock] counts milliseconds. */
internal class WikiClient(private val http: OkHttpClient, base: WikiBase, private val clock: () -> Long) {
    private val home = base.url.toHttpUrl()
    @Volatile
    private var quietUntil = Long.MIN_VALUE

    suspend fun page(slug: String): PageResult {
        if (!isSlug(slug)) return PageResult.NotFound
        if (clock() < quietUntil) return PageResult.Failed
        var address = address(slug)
        repeat(MAX_FORWARDS + 1) {
            when (val answer = get(address)) {
                is Answer.Done -> return answer.result
                is Answer.Forward -> address = answer.to
            }
        }
        return PageResult.Failed
    }

    private fun address(slug: String) = home.newBuilder().addPathSegment(slug).build()

    private sealed interface Answer {
        data class Done(val result: PageResult) : Answer

        data class Forward(val to: HttpUrl) : Answer
    }

    private suspend fun get(address: HttpUrl): Answer = suspendCancellableCoroutine { waiting ->
        val call = http.newCall(Request.Builder().url(address).build())
        waiting.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = waiting.resume(Answer.Done(problem(e)))

            override fun onResponse(call: Call, response: Response) {
                val answer = try {
                    response.use(::read)
                } catch (e: IOException) {
                    Answer.Done(problem(e))
                }
                waiting.resume(answer)
            }
        })
    }

    private fun read(response: Response): Answer {
        val address = response.request.url
        return when {
            response.isSuccessful -> Answer.Done(page(address, response))
            response.code == 404 -> Answer.Done(PageResult.NotFound)
            response.isRedirect -> forward(address, response)
            else -> {
                if (response.code == 429 || response.code >= 500) pause(response)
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
            PageResult.Page(address.pathSegments.last(), response.body.string())
        }

    /** Only to another page of the wiki: another server would learn who reads what. */
    private fun forward(from: HttpUrl, response: Response): Answer {
        val to = response.header("Location")?.let(from::resolve)
        val slug = to?.pathSegments?.singleOrNull()?.takeIf(::isSlug)
        return if (slug != null && to == address(slug)) Answer.Forward(to) else Answer.Done(PageResult.Failed)
    }

    private fun pause(response: Response) {
        val asked = response.header("Retry-After")?.trim()?.toLongOrNull() ?: secondsUntilDate(response)
        quietUntil = clock() + (asked?.coerceIn(0, MAX_PAUSE_SECONDS) ?: PAUSE_SECONDS) * 1000
    }

    /** The wiki may also name a time. Its own clock counts, as the phone's can be wrong. */
    private fun secondsUntilDate(response: Response): Long? {
        val until = response.headers.getDate("Retry-After") ?: return null
        val now = response.headers.getDate("Date") ?: return null
        return (until.time - now.time) / 1000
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
        const val PAUSE_SECONDS = 30L
        const val MAX_PAUSE_SECONDS = 600L
    }
}
