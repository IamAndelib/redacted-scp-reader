package app.redacted.reader.designsystem

import androidx.annotation.DrawableRes
import app.redacted.reader.model.ObjectClass

/** A box and what it does to the thing inside: closed, open, broken out of. The same wherever a class is named. */
@get:DrawableRes
val ObjectClass.symbol: Int
    get() = when (this) {
        ObjectClass.SAFE -> R.drawable.class_safe
        ObjectClass.EUCLID -> R.drawable.class_euclid
        ObjectClass.KETER -> R.drawable.class_keter
        ObjectClass.THAUMIEL -> R.drawable.class_thaumiel
        ObjectClass.APOLLYON -> R.drawable.class_apollyon
        ObjectClass.ARCHON -> R.drawable.class_archon
        ObjectClass.NEUTRALIZED -> R.drawable.class_neutralized
        ObjectClass.EXPLAINED -> R.drawable.class_explained
        ObjectClass.PENDING -> R.drawable.class_pending
        ObjectClass.ESOTERIC -> R.drawable.class_esoteric
    }
