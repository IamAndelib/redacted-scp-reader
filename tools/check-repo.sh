#!/bin/bash
# Checks rules about the codebase that the compiler can't. Exit code 1 if any is broken.
cd "$(dirname "$0")/.." || exit 1
failed=0
# fail_if_found <what is wrong> <grep arguments...>
fail_if_found() {
  local message=$1 found
  shift
  found=$(grep -rnE --exclude-dir=build "$@" 2>/dev/null) || return 0
  printf 'FAIL  %s\n%s\n\n' "$message" "$found"
  failed=1
}

fail_if_found "core:model and core:parser must stay free of Android code" '^import (android|androidx)\.' core/model/src core/parser/src
fail_if_found "Google Play services, Firebase and trackers are not allowed" \
  'com\.google\.(android\.gms|firebase)|crashlytics|analytics' gradle/libs.versions.toml app/build.gradle.kts core/*/build.gradle.kts
fail_if_found "Colors belong in core:designsystem" 'Color\(0x' app/src core/data/src
fail_if_found "Colors belong in core:designsystem, also black, white and the colors of pages" \
  'Color\.(White|Black|Red|Green|Blue|Gray|DarkGray|LightGray|Yellow|Cyan|Magenta)\b|[^&]#([0-9A-Fa-f]{3}){1,2}\b' --include='*.kt' app/src/main core/data/src/main
fail_if_found "Text on screen belongs in strings.xml" 'Text\((text *= *)?"[A-Za-z]' --include='*.kt' app/src/main
fail_if_found "Connections stay encrypted, and only Android decides which certificates are good" \
  'TrustManager|HostnameVerifier|hostnameVerifier|sslSocketFactory|CertificatePinner|cleartextTrafficPermitted="true"|certificates src="user"|usesCleartextTraffic="true"' \
  app/src/main app/src/release core/data/src/main
fail_if_found "Pictures load through core:data only, where the limits are" 'ImageLoader\.Builder|ImageLoader\(|OkHttpClient' app/src/main core/designsystem/src/main
fail_if_found "Web pages run only in the locked-down screens of the original and of videos" 'android\.webkit' --include='*.kt' --exclude-dir=original app/src/main core/data/src/main core/designsystem/src/main
fail_if_found "Pages get no way into the app" 'addJavascriptInterface|setAllowFileAccess\(true|allowFileAccess = true|setJavaScriptInterface' app/src core/data/src core/designsystem/src
fail_if_found "Nothing opens the browser outside the app" 'ACTION_VIEW|openInBrowser|CustomTabsIntent' app/src/main core/data/src/main core/designsystem/src/main
fail_if_found "Versions belong in gradle/libs.versions.toml" '([iI]mplementation|api|ksp)\("' --include='*.gradle.kts' app core
fail_if_found "Actions must be pinned to a full commit" 'uses: [^@]*(@.{0,39}$|@[0-9a-f]{0,39}[^0-9a-f])' .github/workflows

large=$(find app core docs tools -type f -size +500k -not -path '*/build/*')
[[ -n $large ]] && { printf 'FAIL  Files over 500 KB\n%s\n\n' "$large"; failed=1; }
keys=$(find . -regextype posix-extended -regex '.*\.(jks|keystore|p12)' -not -path './.gradle-home/*' -not -path '*/build/*')
[[ -n $keys ]] && { printf 'FAIL  Signing keys in the project\n%s\n\n' "$keys"; failed=1; }
# Words on screen are few: a stamp or one short sentence, never more than 12 words.
wordy=$(python3 -I - app/src/main/res/values*/strings.xml <<'PY'
import html, re, sys
for path in sys.argv[1:]:
    for m in re.finditer(r'<(string|item)\b([^>]*)>(.*?)</\1>', open(path, encoding='utf-8').read(), re.S):
        words = html.unescape(re.sub(r'<[^>]+>', '', m.group(3))).split()
        if len(words) > 12:
            print(f"{path}: {len(words)} words: {' '.join(words)[:80]}")
PY
)
[[ -n $wordy ]] && { printf 'FAIL  Strings over 12 words\n%s\n\n' "$wordy"; failed=1; }

# Imports nothing uses (ktlint no longer looks). A name counts as used anywhere outside imports and // comments; the
# delegate operators count wherever something is delegated with `by`.
unused=$(git ls-files '*.kt' | python3 -I -c '
import re, sys
implicit = {"getValue", "setValue", "provideDelegate"}
for path in sys.stdin.read().split():
    lines = open(path, encoding="utf-8").read().split("\n")
    body = re.sub(r"//.*", "", "\n".join(l for l in lines if not l.startswith("import ")))
    for number, line in enumerate(lines, 1):
        m = re.match(r"import ([\w.`]+)(?: as (\w+))?$", line)
        if not m:
            continue
        name = m.group(2) or m.group(1).split(".")[-1]
        if name != "*" and not (name in implicit and re.search(r"\bby\b", body)) and not re.search(r"\b%s\b" % re.escape(name), body):
            print(f"{path}:{number}: {line}")
')
[[ -n $unused ]] && { printf 'FAIL  Imports nothing uses\n%s\n\n' "$unused"; failed=1; }

# One format for all code (ktlint, set in .editorconfig). GRADLE says how to run Gradle here, such as ./gradlew in CI.
if [[ -z ${GRADLE:-} ]]; then
  printf 'FAIL  Format not checked: set GRADLE to the command that runs Gradle\n\n'
  failed=1
elif ! unformatted=$($GRADLE -q spotlessCheck 2>&1); then
  printf 'FAIL  Code not formatted: run spotlessApply\n%s\n\n' "$(grep -E '^\s+\S+\.kts?$|ktlint|wrong' <<<"$unformatted" | head -20)"
  failed=1
fi
# Long or tangled functions (detekt; config/detekt). The baseline holds the ones from before, and nothing new joins it.
if [[ -n ${GRADLE:-} ]] && ! tangled=$($GRADLE -q detekt 2>&1); then
  printf 'FAIL  detekt\n%s\n\n' "$(grep -E '^\S+\.kt:[0-9]+|\.kt:[0-9]+:[0-9]+|wrong' <<<"$tangled" | head -20)"
  failed=1
fi

[[ $failed == 0 ]] && echo "Codebase rules: all passed"
exit "$failed"
