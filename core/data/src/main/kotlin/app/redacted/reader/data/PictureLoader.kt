package app.redacted.reader.data

import android.content.Context
import app.redacted.reader.model.PictureAddress
import app.redacted.reader.model.pictureAddress
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.serviceLoaderEnabled
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.Path.Companion.toOkioPath
import okio.Source
import okio.buffer
import java.io.IOException
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException

private const val ON_DISK = 100_000_000L
private const val OF_MEMORY = 0.15

/** Loads pictures by the rules of [pictureHttp]. Android may empty its folder when the phone is full. */
internal fun pictureLoader(context: Context, http: () -> OkHttpClient): ImageLoader = ImageLoader.Builder(context)
    // Otherwise the library adds a connection of its own, without these rules.
    .serviceLoaderEnabled(false)
    .components { add(OkHttpNetworkFetcherFactory(callFactory = http)) }
    .memoryCache { MemoryCache.Builder().maxSizePercent(context, OF_MEMORY).build() }
    .diskCache { DiskCache.Builder().directory(context.cacheDir.resolve("pictures").toOkioPath()).maxSizeBytes(ON_DISK).build() }
    .build()

/**
 * The connection for pictures, apart from the one for pages, so a slow picture never holds up a page. It learns nothing
 * about the reader or the article. With [standIn], the wiki's pictures come from there: only for test builds.
 */
internal fun pictureHttp(version: String, clock: () -> Long, dns: Dns = Dns.SYSTEM, standIn: HttpUrl? = null): OkHttpClient =
    wikiHttp(version, encryptedOnly = standIn == null).newBuilder()
        .dns { name ->
            dns.lookup(name).filter { isPublic(it) || name == standIn?.host }.ifEmpty { throw UnknownHostException("$name isn't public") }
        }
        .dispatcher(Dispatcher().apply { maxRequests = 2 })
        .addInterceptor(PictureRules(Pause(clock), standIn))
        .build()

private class PictureRules(private val pause: Pause, private val standIn: HttpUrl?) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val asked = chain.request()
        if (!asked.url.isHttps) throw IOException("Not encrypted")
        var address = allowed(asked.url)
        repeat(MAX_FORWARDS + 1) {
            val onWiki = address.onWiki
            if (onWiki && pause.isOn) throw IOException("The wiki asked to be left alone")
            val plain = Request.Builder().url(target(address)).header("User-Agent", asked.header("User-Agent").orEmpty()).build()
            val response = chain.proceed(plain)
            if (!response.isRedirect) {
                if (onWiki) pause.after(response)
                return response.limited()
            }
            val next = response.use { it.header("Location")?.let(plain.url::resolve) } ?: throw IOException("Leads nowhere")
            address = allowed(next)
            if (onWiki && !address.onWiki) throw IOException("Leads away from the wiki")
        }
        throw IOException("Too many forwards")
    }

    private fun allowed(url: HttpUrl): PictureAddress = pictureAddress(url.toString()) ?: throw IOException("Not a public address")

    private fun target(address: PictureAddress): HttpUrl {
        val url = address.url.toHttpUrl()
        return if (standIn == null ||
            !address.onWiki
        ) {
            url
        } else {
            url.newBuilder().scheme(standIn.scheme).host(standIn.host).port(standIn.port).build()
        }
    }

    private fun Response.limited(): Response {
        val size = body.contentLength()
        if (size > MAX_BYTES) {
            close()
            throw IOException("Too large")
        }
        return newBuilder().body(Limited(body.source()).buffer().asResponseBody(body.contentType(), size)).build()
    }

    /** Counts what arrives: a server can leave out the size, or send something small that unpacks to something huge. */
    private class Limited(source: Source) : ForwardingSource(source) {
        private var total = 0L

        override fun read(sink: Buffer, byteCount: Long): Long = super.read(sink, byteCount).also {
            total += it.coerceAtLeast(0)
            if (total > MAX_BYTES) throw IOException("Too large")
        }
    }

    private companion object {
        const val MAX_FORWARDS = 5
        const val MAX_BYTES = 10_000_000L
    }
}

/**
 * Whether an address is on the open internet. A page could name a server that leads to the reader's router or printer.
 * Checked on the very address that is connected to, so it can't change in between.
 */
internal fun isPublic(address: InetAddress): Boolean {
    if (address.run {
            isAnyLocalAddress || isLoopbackAddress || isLinkLocalAddress || isSiteLocalAddress || isMulticastAddress
        }
    ) {
        return false
    }
    val bytes = address.address.map { it.toInt() and 0xFF }
    return when (address) {
        is Inet4Address -> when (bytes[0]) {
            0 -> false
            100 -> bytes[1] !in 64..127
            192 -> !(bytes[1] == 0 && bytes[2] == 0)
            198 -> bytes[1] !in 18..19
            else -> bytes[0] < 240
        }

        is Inet6Address -> when {
            bytes[0] and 0xFE == 0xFC -> false

            OldInNew.any { bytes.subList(0, it.size) == it } -> false

            // Mobile networks without old addresses write them inside a new one.
            bytes.take(12) == NAT64 -> isPublic(InetAddress.getByAddress(address.address.copyOfRange(12, 16)))

            else -> true
        }

        else -> false
    }
}

/** Other ways to write an old address inside a new one: ::/96, 2002::/16 and 64:ff9b:1::/48. Nobody needs them for pictures. */
private val OldInNew = listOf(List(12) { 0 }, listOf(0x20, 0x02), listOf(0x00, 0x64, 0xFF, 0x9B, 0x00, 0x01))

/** 64:ff9b::/96 */
private val NAT64 = listOf(0x00, 0x64, 0xFF, 0x9B, 0, 0, 0, 0, 0, 0, 0, 0)
