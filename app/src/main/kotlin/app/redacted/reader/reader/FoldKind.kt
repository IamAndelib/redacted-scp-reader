package app.redacted.reader.reader

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.redacted.reader.model.Block
import app.redacted.reader.model.asksLogin
import app.redacted.reader.model.warns

/** What a card that holds a part of the page is, which is how it looks: only a [WARNING] is striped, and what asks for a login has no band at all. */
internal enum class FoldKind(val start: Dp, val end: Dp, val band: Dp) {
    /** Opens at a touch on its heading. */
    PLAIN(16.dp, 12.dp, 3.dp),

    /** The same, over something the reader may not want to see. Its band is wide enough to be striped. */
    WARNING(24.dp, 12.dp, 8.dp),

    /** Opens for whoever logs in: only its button answers a touch. */
    ACCESS(16.dp, 16.dp, 0.dp),
}

/** What the fold is; one that asks for a login is that first, also when its words warn. */
internal val Block.Collapsible.kind: FoldKind
    get() = when {
        asksLogin -> FoldKind.ACCESS
        warns -> FoldKind.WARNING
        else -> FoldKind.PLAIN
    }

/** Where the text inside these folds starts and ends, from the edges of the outermost card. */
internal fun List<FoldFrame>.start(): Dp = fold(0.dp) { all, frame -> all + frame.kind.start }

internal fun List<FoldFrame>.end(): Dp = fold(0.dp) { all, frame -> all + frame.kind.end }
