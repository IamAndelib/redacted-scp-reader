package app.redacted.reader.reader

import androidx.compose.runtime.staticCompositionLocalOf
import app.redacted.reader.model.Block
import app.redacted.reader.model.pictures

/** The pictures of one file, in reading order (footnotes and clippings too), and what the file is called. */
internal class Exhibits(val file: String?, val pictures: List<Block.Image>)

/** The exhibits of the file on screen; null where a picture stands alone. */
internal val LocalExhibits = staticCompositionLocalOf<Exhibits?> { null }

/** Every picture of [blocks], in the order they are read. */
internal fun exhibitsOf(blocks: List<Block>): List<Block.Image> = pictures(blocks)
