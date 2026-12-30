#!/usr/bin/env bash
#
# Smoke test for the Mekanism coremod (mekanism.coremod). CI runs it against the
# jars it has just built, because the game itself cannot be started there.
#
# It reproduces two crashes with the real launchwrapper class loader and checks
# that the coremod fixes the first and does not cause the second:
#  - NuclearCraft 1.9.269 carries an older copy of mekanism.api inside its own
#    coremod jar, that jar wins on the launch class loader, and Mekanism dies
#    with NoSuchFieldError: METHANE_BURN_TIME;
#  - a first version of the coremod threw away what Forge's transformers had
#    done to the classes of mekanism.api, and the game died with a
#    ClassCastException on the first event after Mekanism had registered.
# See Smoke.java.
#
# Usage: run.sh <jar that contains the coremod (Core or ALL)> [launchwrapper jar]
#
# Needs a JDK (javac, jar, java). The launchwrapper jar is taken from the Gradle
# cache, where the Minecraft build has put it; failing that it is downloaded from
# Mojang's library server.

set -euo pipefail

if [[ $# -lt 1 ]]; then
    echo "usage: $0 <Mekanism jar> [launchwrapper jar]" >&2
    exit 2
fi

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
mekanism_jar="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
launchwrapper="${2:-}"

if [[ ! -f "$mekanism_jar" ]]; then
    echo "Jar not found: $mekanism_jar" >&2
    exit 1
fi

work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT

if [[ -z "$launchwrapper" ]]; then
    gradle_home="${GRADLE_USER_HOME:-$HOME/.gradle}"
    if [[ -d "$gradle_home" ]]; then
        launchwrapper="$(find "$gradle_home" -type f -name 'launchwrapper-*.jar' ! -name '*-sources.jar' 2> /dev/null | sort | tail -n 1 || true)"
    fi
fi
if [[ -z "$launchwrapper" ]]; then
    launchwrapper="$work/launchwrapper-1.12.jar"
    echo "launchwrapper is not in the Gradle cache; downloading it from libraries.minecraft.net"
    curl -fsSL --retry 3 -o "$launchwrapper" \
        'https://libraries.minecraft.net/net/minecraft/launchwrapper/1.12/launchwrapper-1.12.jar'
fi
echo "launchwrapper: $launchwrapper"

# compile <output dir> <source dir> [extra javac arguments]
compile() {
    local out="$1" src="$2"
    shift 2
    local sources
    mkdir -p "$out"
    mapfile -t sources < <(find "$src" -name '*.java' | sort)
    javac -nowarn -d "$out" "$@" "${sources[@]}"
}

compile "$work/stubs" "$here/stubs"
compile "$work/shadow" "$here/shadow"
compile "$work/own" "$here/own"
compile "$work/support" "$here/support" -cp "$launchwrapper"
jar cf "$work/shadow.jar" -C "$work/shadow" .
jar cf "$work/own.jar" -C "$work/own" .
mkdir -p "$work/harness"
javac -nowarn -cp "$launchwrapper" -d "$work/harness" "$here/Smoke.java"

transcript="$work/transcript.txt"
status=0
java -cp "$work/harness:$launchwrapper" Smoke \
    "$mekanism_jar" "$work/shadow.jar" "$work/stubs" "$work/own.jar" "$work/support" "$work" 2>&1 \
    | tee "$transcript" || status="${PIPESTATUS[0]}"

# The job log of a run cannot be read through the GitHub API, an annotation can.
# An annotation holds about 4000 characters, so the transcript goes out in parts.
if [[ "${GITHUB_ACTIONS:-}" == 'true' ]]; then
    if [[ "$status" -eq 0 ]]; then
        level='notice'
        title='Coremod smoke test'
    else
        level='error'
        title='Coremod smoke test failed'
    fi

    parts=()
    chunk="Jar: $(basename "$mekanism_jar")"
    while IFS= read -r line || [[ -n "$line" ]]; do
        if (( ${#chunk} + ${#line} > 3000 )); then
            parts+=("$chunk")
            chunk=''
        fi
        chunk+="${chunk:+$'\n'}$line"
    done < "$transcript"
    parts+=("$chunk")

    index=0
    for chunk in "${parts[@]}"; do
        index=$((index + 1))
        text="${chunk//\%/%25}"
        text="${text//$'\r'/%0D}"
        text="${text//$'\n'/%0A}"
        echo "::${level} title=${title} (part ${index} of ${#parts[@]})::${text}"
    done
fi
exit "$status"
