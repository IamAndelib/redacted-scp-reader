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
import kotlinx.coroutines.CompletableDeferred

internal fun words(text: String) = listOf(Span.Text(text))

internal fun text(text: String) = Block.Paragraph(words(text))

internal fun picture(name: String, caption: String = "Caption of $name", credit: PictureCredit? = null, server: String = "scp-wiki.wdfiles.com") =
    Block.Image("https://$server/$name", listOf(Span.Text(caption)), credit)

/** Pictures without a network: "wide.jpg" is 2:1, "tall.jpg" 1:2, "slow.jpg" waits for [arrive], anything else fails. */
internal class MadeUpPictures(context: Context) {
    val asked = mutableListOf<String>()
    val arrive = CompletableDeferred<Unit>()
    val loader = ImageLoader.Builder(context).memoryCache(null).diskCache(null).components {
        add(
            Fetcher.Factory<Uri> { uri, _, _ ->
                Fetcher {
                    val name = uri.toString().substringAfterLast('/')
                    asked += uri.toString()
                    if (name == "slow.jpg") arrive.await()
                    val (width, height) = when (name) {
                        "wide.jpg" -> 600 to 300
                        "tall.jpg", "slow.jpg" -> 300 to 600
                        else -> error("Not a picture")
                    }
                    ImageFetchResult(ColorImage(0xFF557799.toInt(), width, height), false, DataSource.NETWORK)
                }
            },
            Uri::class,
        )
    }.build()
}

@Composable
internal fun WithPictures(pictures: MadeUpPictures, content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalPictures provides pictures.loader, content = content)

internal fun actions(
    onLink: (LinkTarget) -> Unit = {},
    always: Boolean = false,
    onAlways: () -> Unit = {},
) = BlockActions(onLink, onOpenOriginal = {}, showOthers = always, onShowOthers = onAlways)
