# Architecture

| Module | Kind | Holds |
|---|---|---|
| `app` | Android app | The activity, the tabs, and one package per screen |
| `core:designsystem` | Android library | Colors, themes and shared pieces such as the object class badge |
| `core:data` | Android library | Fetching pages from the wiki, and what is saved on the phone |
| `core:parser` | Plain Kotlin | Wikidot HTML → blocks |
| `core:model` | Plain Kotlin | Articles, blocks, settings |

`core:model` and `core:parser` use no Android code, so the job that prepares articles can run them on a server, and their
tests run without a phone.

## How an article is shown

The wiki's HTML is turned into a list of **blocks** (heading, paragraph, quote, collapsible, picture…), and the app draws
the blocks. This is what lets the reader change fonts and colors, split text into pages and work offline.

- A part that can't be converted becomes `Block.Unsupported`. It is never dropped silently, and the reader offers the
  original page instead.
- The page's own CSS (the `css` package of `core:parser`) is applied first, as a phone's browser shows the page before
  anyone touches it: what it hides is left out, the words its `::before` and `::after` write are read, and what a touch
  shows is offered from the original. A box of a kind the parser doesn't know shows what is in it.
- A file the wiki gives in several parts (`/offset/1`, …) is put together (`PartedFile`). A page that offers a choice, or the
  same words in another look, stays apart. A part that didn't come is said to be missing, with a way to ask again.
- Text that the page shows when a link in it is followed (CSS `:target`) becomes a fold under that link, or tabs when a menu
  swaps the whole page (`LinkedParts`).
- What an author's own frame holds is read like the page when it runs no script (`FramedPages` fetches it). With one it is a
  `Block.Live`: it runs only after a touch, in a locked-down web view that loads from nothing but the wiki's servers
  (`LiveProgram`).
- Articles are stored as JSON (`ArticleJson`). An older app reads a block type it doesn't know as `Unsupported`, so new
  types can be added without breaking installed apps.
- An article keeps its credits, source and license with it, because showing them is a condition of using it.

## How a file is opened and read

`ReaderScreen` is one screen with two stages. A file opened from the app starts with its folder and the summary
(`OpeningScreen`), and the page grows out of the summary (`ReadingPage`). A link inside a file shows a card first
(`CrossReference`) and leads straight to the text.

- **The place** (`ReadingPlace`) is a block and how much of it is already read, not a number of pixels. So it stays the
  same place when the phone is turned, the text gets larger or Android closes the app. A picture that arrives above the
  text being read moves the list by as much as it grew.
- **Sections** (`outline` in `core:model`) come from headings and from paragraphs that start with a bold name. A section
  is known by the way to it, through folds. `Folds` keeps which ones are open, so a jump can open them.
- **Backtrack** remembers the last 20 jumps, until the reader has read on for two screens.

## What stays on the phone

Everything here lies outside Android's backup (`noBackupFilesDir`) and never leaves the phone. Every file is written beside
the old one and then put in its place (`replaceSafely`), so a stop halfway or a full phone leaves the old one whole.

- **The pages** (`KeptPages`): each opened page as the wiki sent it, compressed. It is parsed again on opening, so a newer
  app reads old pages better. A kept page opens at once; when it is more than an hour old the wiki is asked quietly, and what
  comes is for the next opening. The page being read never changes.
- **The place** (`KeptMarks`, `ReadingMark`): a small file for each file that was started and isn't finished. In the same text
  the block and the part of it are exact. In a changed text `ArticleText` looks for the words that were at the top, nearest to
  where they were, then for half of them, then goes as far into the text as before.
- **The log** (`ReadingRecord`): which files were opened, when, and how far each was read. The Site page and the log show it.
  Clearing the history takes the places with it; the pages stay.
- **Files of other wikis** (`outsideFile`), such as the branches in other languages, open as web pages. They are on the log by
  their address, as `other-wiki.wikidot.com/scp-000`, once the page came up. No copy of them is kept.
- **Wiki pages in the web view** get the app's own touches (`PAGE_TOUCHES`): known causes of a page wider than the screen are
  styled away (`FIT_CSS`), and whatever is still too wide is found by measuring (`KEEP_IN`), again after each change.

## How a file is found

- **The lists.** The wiki lists its numbered files in ten series. `ArchiveLists` fetches the ten pages one at a time when the
  archive is first used, keeps them on the phone, and asks again after a day. `seriesList` reads them by the address of each
  link, because many files hide their number in the list. A list that suddenly has far fewer numbers is not used.
- **What comes with the app** (`core/data/src/main/resources/archive`, read by `ShippedFacts`). `classes.txt` has a letter for the
  class of each number, from the tags of the wiki's pages, so folders have their color without fetching ten thousand pages.
  `authors.tsv` names the authors of pages that don't: from the wiki's own list (`attribution-metadata`), else the account that
  created the page, which is the wiki's rule. Titles and texts are never shipped.
- **The files of 001 and the jokes** come from the wiki's own lists of them, kept the same way (`KeptList`, `ListForms`).
- **The search** (`FileSearch`) runs on the phone over numbers and titles, so nobody learns what is searched for.
- **What was opened and searched for** (`ReadingRecord`) stays on the phone, outside Android's backup.

## How it looks

Colors, fonts, class symbols, the text sizes (`TextSize`) and the corners (`Rounding`) live in `core:designsystem` only; the
pieces that cards share are in the reader's `CardPieces.kt`. `RedactedTheme` is the look of the app, `PageTheme` the
page being read, which can have a color of its own.

- **Literata** is for the story. The interface (titles, buttons, labels, messages) is **JetBrains Mono Nerd Font** in its
  Propo form, whose icons are the app's icons (`Glyphs`); **JetBrains Mono** sets facts from the archive, tables and code.
  For the story the reader can choose **Inter**, **Atkinson Hyperlegible Next**, **OpenDyslexic** or JetBrains Mono instead.
  All are under the SIL Open Font License (`docs/fonts`). `tools/fonts.sh` makes the files in the app.
- **How the page is read** (`ReaderSettings`) is the reader's: font, size, side, spacing. `PageStyle` turns it into text styles, and
  all words of a file go through it (`SpanText`), so nothing sets a size of its own. Brightness and warmth are a layer
  over the page (`NightLayer`); a sheet or a dialog is a window of its own and lays it over itself. While a slider is held its
  panel steps aside (`Aside`), and the value is saved when the finger lets go.
- **Pictures of screens** are compared in tests, without a phone: see `gradle/screenshots.gradle.kts`.

## The connection to the wiki

The app treats everything that arrives as if it could be hostile, also when it comes from the wiki itself.

- **Encrypted only.** `res/xml/network.xml` and `wikiHttp` both refuse plain HTTP, and TLS older than 1.2. Only test
  builds may read from the developer's own computer.
- **Certificates are Android's job.** Only the phone's own list counts, not certificates the user or a company added.
  There is no pinning: [Android advises against it](https://developer.android.com/privacy-and-security/security-ssl),
  and the app would stop working whenever the wiki renews its certificate with another authority.
- **One server.** Forwards are followed only to another page of the wiki. Links to other sites open inside the app, in
  the locked-down web screen (`OriginalScreen`); only `http` and `https` links do anything, and `http` becomes `https`.
- **Nothing about the reader is sent.** No cookies, no address of the previous page, no identifier. The wiki sees the
  app's name and version, and like every website the reader's internet address.
- **Limits.** 5 MB per page after unpacking, 30 seconds in total, 5 forwards, 40 levels of nesting. After an error the
  app leaves the wiki alone for 30 seconds, or as long as it asks, up to 10 minutes.
- **Pictures** have a connection of their own, so a slow one never holds up a page: 10 MB each, two at a time, 100 MB kept
  in the folder that Android may empty. A picture of the wiki is never forwarded to another server. Pictures on other
  servers load only after the reader asks for them, because those servers learn who reads. No picture is loaded from an
  address in the reader's own network.
- **Files are never run**, only read: scripts have nothing to run in. Only what the reader opens as a web page runs, in
  `OriginalScreen`; on a page of the wiki it may load nothing from other servers.

`WikiSecurityTest`, `PictureSecurityTest` and `HostilePageTest` try to break each of these.

## Versions

All versions are in `gradle/libs.versions.toml`. Kotlin, Gradle and the Android Gradle Plugin are updated together, within
[the ranges Kotlin supports](https://kotlinlang.org/docs/gradle-configure-project.html).

## Keeping it tidy

`tools/check-repo.sh` holds the rules the compiler can't check, and runs the formatter (ktlint through Spotless, set in
`.editorconfig`) and detekt (`config/detekt`). detekt's baseline lists long or tangled functions from before it came;
it may only shrink.
