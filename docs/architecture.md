# Architecture

| Module | Kind | Holds |
|---|---|---|
| `app` | Android app | The activity, the tabs, and one package per screen |
| `core:designsystem` | Android library | Colors, themes and shared pieces such as the object class badge |
| `core:data` | Android library | What is saved on the phone; later also downloads |
| `core:parser` | Plain Kotlin | Wikidot HTML → blocks |
| `core:model` | Plain Kotlin | Articles, blocks, settings |

`core:model` and `core:parser` use no Android code, so the job that prepares articles can run them on a server, and their
tests run without a phone.

## How an article is shown

The wiki's HTML is turned into a list of **blocks** (heading, paragraph, quote, collapsible, picture…), and the app draws
the blocks. This is what lets the reader change fonts and colors, split text into pages and work offline.

- A part that can't be converted becomes `Block.Unsupported`. It is never dropped silently, and the reader offers the
  original page instead.
- Articles are stored as JSON (`ArticleJson`). An older app reads a block type it doesn't know as `Unsupported`, so new
  types can be added without breaking installed apps.
- An article keeps its credits, source and license with it, because showing them is a condition of using it.

## Versions

All versions are in `gradle/libs.versions.toml`. Kotlin, Gradle and the Android Gradle Plugin are updated together, within
[the ranges Kotlin supports](https://kotlinlang.org/docs/gradle-configure-project.html).
