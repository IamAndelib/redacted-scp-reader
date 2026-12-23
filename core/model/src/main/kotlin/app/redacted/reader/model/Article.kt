package app.redacted.reader.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One wiki page, already converted from HTML. [slug] identifies it, as in `scpwiki.com/<slug>`. Numbers can't: SCP-4000
 * lives at `taboo`, and dozens of pages share the number 001.
 */
@Serializable
data class Article(
    val slug: String,
    val title: String,
    val sourceUrl: String,
    val type: ArticleType = ArticleType.OTHER,
    val flags: Set<ArticleFlag> = emptySet(),
    /** The name an SCP goes by, e.g. "The Sculpture". */
    val altTitle: String? = null,
    /** The number as written, e.g. "173" or "3000-J". */
    val displayNumber: String? = null,
    val series: String? = null,
    val classes: List<ClassLabel> = emptyList(),
    val acs: Acs? = null,
    val tags: List<String> = emptyList(),
    val rating: Int? = null,
    val credits: List<Credit> = emptyList(),
    /** Also of pictures that the article doesn't show, or shows as something else. */
    val pictureCredits: List<PictureCredit> = emptyList(),
    val license: String = "CC BY-SA 3.0",
    val createdAt: String? = null,
    val updatedAt: String? = null,
    /** Only the warnings that are switched on: the wiki's warning box also lists the others, hidden. */
    val contentWarnings: List<String> = emptyList(),
    /** The page this one belongs to, for supplements and for the later parts of a long article. */
    val parentSlug: String? = null,
    val blocks: List<Block> = emptyList(),
    /** The file before this one, as the line at the end of its page names it. */
    val previous: FileLink? = null,
    /** The file after this one, likewise. */
    val next: FileLink? = null,
    /** Version of this format, so an app can tell when an article needs a newer one. */
    val schemaVersion: Int = SCHEMA_VERSION,
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}

/** Who made the page. It isn't always the account that created it: many old pages were reposted for their author. */
@Serializable
data class Credit(val name: String, val role: CreditRole = CreditRole.AUTHOR)

/** Another page of the wiki by its [slug], and the [name] the linking page gives it. */
@Serializable
data class FileLink(val slug: String, val name: String)

@Serializable
enum class CreditRole { AUTHOR, REWRITE, TRANSLATOR, MAINTAINER, SUBMITTER }

@Serializable
enum class ArticleType { SCP, TALE, GOI_FORMAT, HUB, SUPPLEMENT, LOG, ART, GUIDE, OTHER }

/** What else is true about a page. Several can apply: a joke can also be a tale. */
@Serializable(with = ArticleFlagSerializer::class)
enum class ArticleFlag {
    JOKE,
    EXPLAINED,
    ARCHIVED,
    DECOMMISSIONED,
    PROPOSAL_001,
    LOST_SERIES,
    ADULT,
    TRANSLATION,
    INTERACTIVE,

    /** The page warns about what is in it, in words that aren't in [Article.contentWarnings]: they are too long, or there are none. */
    WARNED,

    /** The page covers some of its pictures until a touch. */
    OBSCURES,

    /** Parts of the article couldn't be fetched. It must never be shown as complete. */
    PARTIAL,

    /** A flag added after this version of the app. */
    UNKNOWN,
}

/** An object class: one of the main ones, and the name the page uses when it is [ObjectClass.ESOTERIC]. */
@Serializable
data class ClassLabel(val main: ObjectClass = ObjectClass.ESOTERIC, val label: String? = null)

/** The main object classes. The hundreds that authors invented are [ESOTERIC]. */
@Serializable
enum class ObjectClass { SAFE, EUCLID, KETER, THAUMIEL, APOLLYON, ARCHON, NEUTRALIZED, EXPLAINED, PENDING, ESOTERIC }

/** The Anomaly Classification System bar that many newer articles carry. */
@Serializable
data class Acs(
    val containment: ObjectClass = ObjectClass.ESOTERIC,
    val clearanceLevel: Int? = null,
    val secondaryClass: String? = null,
    val disruption: DisruptionClass? = null,
    val risk: RiskClass? = null,
    /** The containment class as written, when it isn't one of [ObjectClass], such as "Uncontained". */
    val containmentName: String? = null,
    /** The disruption class as written, when it isn't one of [DisruptionClass]. */
    val disruptionName: String? = null,
    /** The risk class as written, when it isn't one of [RiskClass]. */
    val riskName: String? = null,
    /** What an older header writes beside the level, such as "Classified". */
    val access: String? = null,
    /** Classes the header shows struck out before the one it has now, as written. */
    val formerly: List<String> = emptyList(),
) {
    /** The class to show: an esoteric one goes by the name its page gives it, else by its secondary class. */
    val label: ClassLabel
        get() = ClassLabel(containment, if (containment == ObjectClass.ESOTERIC) containmentName ?: secondaryClass else null)
}

@Serializable
enum class DisruptionClass { DARK, VLAM, KENEQ, EKHI, AMIDA }

@Serializable
enum class RiskClass { NOTICE, CAUTION, WARNING, DANGER, CRITICAL }

/** What the page says about one of its pictures. Null where it says nothing. */
@Serializable
data class PictureCredit(
    val fileName: String,
    val author: String? = null,
    val license: String? = null,
    @SerialName("source") val sourceUrl: String? = null,
)
