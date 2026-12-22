# [REDACTED]

An open-source Android reader for the [SCP Wiki](https://scpwiki.com): calm to read, usable offline, and friendly to
people who are new to it.

**Status: early draft.** You can browse the ten series, search by number or title, and read articles. What you open stays on
the phone, and the app remembers where you stopped. The Orientation tab is still empty. Nothing is released yet.

This is an unofficial fan project. It is not affiliated with or endorsed by the SCP Wiki.

## Building

You need JDK 17 or newer and the Android SDK with platform 37.1.

```sh
./gradlew assembleDebug   # the app: app/build/outputs/apk/debug/
./gradlew test lint       # the checks CI runs
./gradlew spotlessApply   # formats the code (ktlint, settings in .editorconfig)
GRADLE=./gradlew tools/check-repo.sh   # the codebase's own rules, with the format and detekt
```

[docs/architecture.md](docs/architecture.md) explains how the code is organised.

## License

The app's code is licensed under the [GPL-3.0](LICENSE).

Text from the SCP Wiki is licensed under [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/) by its authors,
and pictures have their own licenses. No article text or pictures are part of this repository.

Two small lists made from the wiki are, in `core/data/src/main/resources/archive`, under CC BY-SA 3.0: `classes.txt`, the object
class of each number, from the tags of the wiki's pages; and `authors.tsv`, the authors of pages that don't name them, from the
wiki's [attribution list](https://scpwiki.com/attribution-metadata) and the accounts that created the pages.
