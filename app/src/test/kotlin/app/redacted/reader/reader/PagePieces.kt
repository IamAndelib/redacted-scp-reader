package app.redacted.reader.reader

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.redacted.reader.model.Block
import app.redacted.reader.model.LinkTarget
import app.redacted.reader.model.PictureCredit
import app.redacted.reader.model.Span
import coil3.ColorImage
import coil3.ImageLoader
import coil3.Uri
import coil3.decode.DataSource
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.size.Size
import kotlinx.coroutines.CompletableDeferred

internal fun words(text: String) = listOf(Span.Text(text))

internal fun text(text: String) = Block.Paragraph(words(text))

internal fun picture(
    name: String,
    caption: String = "Caption of $name",
    credit: PictureCredit? = null,
    server: String = "scp-wiki.wdfiles.com",
) = Block.Image("https://$server/$name", listOf(Span.Text(caption)), credit)

/** Pictures without a network: "wide.jpg" is 2:1, "other-wide.jpg" too in another color, "huge.jpg" 2:1 and wider than any phone, "tall.jpg" 1:2, "small.jpg" 120 by 60 pixels, "slow.jpg" waits for [arrive], "late.jpg" too and then fails like anything else. */
internal class MadeUpPictures(context: Context) {
    val asked = mutableListOf<String>()
    val sizes = mutableListOf<Size>()
    val arrive = CompletableDeferred<Unit>()
    val loader = ImageLoader.Builder(context).memoryCache(null).diskCache(null).components {
        add(
            Fetcher.Factory<Uri> { uri, options, _ ->
                Fetcher {
                    val name = uri.toString().substringAfterLast('/')
                    asked += uri.toString()
                    sizes += options.size
                    if (name in listOf("slow.jpg", "slow-wide.jpg", "late.jpg")) arrive.await()
                    val (width, height) = when (name) {
                        "slow-wide.jpg" -> 900 to 200
                        "wide.jpg", "other-wide.jpg" -> 600 to 300
                        "huge.jpg" -> 3000 to 1500
                        "small.jpg" -> 120 to 60
                        "tall.jpg", "slow.jpg" -> 300 to 600
                        else -> error("Not a picture")
                    }
                    ImageFetchResult(ColorImage(if (name == "other-wide.jpg") 0xFFAA8855.toInt() else 0xFF557799.toInt(), width, height), false, DataSource.NETWORK)
                }
            },
            Uri::class,
        )
    }.build()
}

@Composable
internal fun WithPictures(pictures: MadeUpPictures, content: @Composable () -> Unit) = CompositionLocalProvider(LocalPictures provides pictures.loader, content = content)

internal fun actions(onLink: (LinkTarget) -> Unit = {}, always: Boolean = false, onAlways: () -> Unit = {}) = BlockActions(onLink, onOpenOriginal = { _ -> }, showOthers = always, onShowOthers = onAlways)
