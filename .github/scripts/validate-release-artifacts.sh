#!/usr/bin/env bash

set -euo pipefail

artifact_dir="${1:-output}"
artifact_prefix="${2:-}"
repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
minecraft_version="$(sed -n 's/^minecraft_version=//p' "$repo_root/gradle.properties" | tr -d '\r' | tail -n 1)"
mod_version="$(sed -n 's/^mod_version=//p' "$repo_root/gradle.properties" | tr -d '\r' | tail -n 1)"

if [[ ! -d "$artifact_dir" ]]; then
    echo "Artifact directory does not exist: $artifact_dir" >&2
    exit 1
fi

if [[ -z "$minecraft_version" || -z "$mod_version" ]]; then
    echo "Could not determine artifact versions from gradle.properties." >&2
    exit 1
fi

# The lowest pack_format that the pack.mcmeta of every mod jar (1.7.10) has to say, see
# require_pack_format. 0 only reports the value: verify-release.yml sets it, because it also
# looks at releases from before that rule.
min_pack_format="${MIN_PACK_FORMAT:-4}"
pack_format_report=''

if [[ -z "$artifact_prefix" ]]; then
    artifact_prefix="Mekanism-Community-Edition-${minecraft_version}-${mod_version}"

    if [[ -n "${BUILD_VER:-}" ]]; then
        artifact_prefix="${artifact_prefix}-${BUILD_VER}"
    fi
fi

case "$minecraft_version" in
    1.7.10)
        expected=(ALL:jar API:jar Core:jar DEV:jar DefenseTech:jar Generators:jar MDK:zip Tools:jar Ultimate:jar)
        ;;
    1.12.2)
        expected=(ALL:jar API:jar Core:jar Generators:jar Tools:jar Ultimate:jar)
        ;;
    *)
        echo "Unsupported Minecraft version: $minecraft_version" >&2
        exit 1
        ;;
esac

has_nuclear=false
if [[ -f "$repo_root/src/main/java/mekanism/nuclear/common/MekanismNuclear.java" ]]; then
    expected+=(Nuclear:jar)
    has_nuclear=true
fi
has_mekasuit=false
if [[ -f "$repo_root/src/main/java/mekanism/mekasuit/common/MekanismMekaSuit.java" ]]; then
    expected+=(MekaSuit:jar)
    has_mekasuit=true
fi

listing="$(mktemp)"
listing_sorted="$(mktemp)"
expected_assets="$(mktemp)"
trap 'rm -f -- "$listing" "$listing_sorted" "$expected_assets"' EXIT

# Every resource file of the source tree that the build packages. processResources
# drops mcmod.info (each jar gets its own) and *.blend*; the file names are relative
# to src/main/resources, like the entries of a jar.
if [[ -d "$repo_root/src/main/resources/assets" ]]; then
    (cd "$repo_root/src/main/resources" && find assets -type f ! -name '*.blend*' | LC_ALL=C sort) > "$expected_assets"
fi

# Prints a message as a workflow annotation: the log of a run cannot always be
# read afterwards, an annotation can. Does nothing outside GitHub Actions.
annotate() {
    local level="$1"
    local title="$2"
    local text="$3"
    if [[ "${GITHUB_ACTIONS:-}" == 'true' ]]; then
        text="${text//\%/%25}"
        text="${text//$'\r'/%0D}"
        text="${text//$'\n'/%0A}"
        echo "::${level} title=${title}::${text}"
    fi
}

require_exact_entry() {
    local entry="$1"
    local artifact="$2"
    if ! grep -Fqx "$entry" "$listing"; then
        echo "Required entry '$entry' is missing from $artifact" >&2
        exit 1
    fi
}

require_matching_entry() {
    local pattern="$1"
    local description="$2"
    local artifact="$3"
    if ! grep -Eq "$pattern" "$listing"; then
        echo "Required $description is missing from $artifact" >&2
        exit 1
    fi
}

reject_matching_entry() {
    local pattern="$1"
    local description="$2"
    local artifact="$3"
    if grep -Eq "$pattern" "$listing"; then
        echo "Unexpected $description was packaged in $artifact" >&2
        exit 1
    fi
}

# Prints one text file of a jar.
read_jar_entry() {
    local artifact="$1"
    local entry="$2"
    if command -v unzip > /dev/null 2>&1; then
        unzip -p "$artifact" "$entry" | tr -d '\r'
        return
    fi
    local scratch absolute
    scratch="$(mktemp -d)"
    absolute="$(cd "$(dirname "$artifact")" && pwd)/$(basename "$artifact")"
    (cd "$scratch" && jar xf "$absolute" "$entry")
    tr -d '\r' < "$scratch/$entry"
    rm -rf -- "$scratch"
}

# Prints META-INF/MANIFEST.MF of a jar.
read_manifest() {
    read_jar_entry "$1" META-INF/MANIFEST.MF
}

require_manifest_attribute() {
    local name="$1"
    local value="$2"
    local artifact="$3"
    local manifest
    manifest="$(read_manifest "$artifact")" || {
        echo "Could not read META-INF/MANIFEST.MF from $artifact" >&2
        exit 1
    }
    if ! grep -Fqx "$name: $value" <<< "$manifest"; then
        echo "Manifest entry '$name: $value' is missing from $artifact" >&2
        exit 1
    fi
}

# The jars that contain mekanism/api must load the Mekanism coremod, which
# keeps an older copy of that API inside another mod (NuclearCraft) from
# winning on the launch class loader. See mekanism.coremod.MekanismCorePlugin.
require_coremod() {
    local artifact="$1"
    require_exact_entry 'mekanism/coremod/MekanismCorePlugin.class' "$artifact"
    require_exact_entry 'mekanism/coremod/MekanismApiTransformer.class' "$artifact"
    require_manifest_attribute 'FMLCorePlugin' 'mekanism.coremod.MekanismCorePlugin' "$artifact"
    require_manifest_attribute 'FMLCorePluginContainsFMLMod' 'true' "$artifact"
}

# The game logs "Unable to load legacy block model ..." for a model file that is
# not in the jar. So check that every resource file of the source tree is in the
# jar that is meant to carry it: ALL and DEV take everything, a module jar takes
# the assets of its own domain and Core keeps the rest.
#   $2: pattern of the paths that the jar must contain
#   $3: pattern of the paths to leave out of that (optional)
require_assets() {
    local artifact="$1"
    local include="$2"
    local exclude="${3:-^$}"
    local wanted missing total models

    # The layout of the 1.12.2 branch is different; this check is for 1.7.10.
    if [[ "$minecraft_version" != '1.7.10' || ! -s "$expected_assets" ]]; then
        return 0
    fi

    wanted="$(grep -E "$include" "$expected_assets" | grep -Ev "$exclude" || true)"
    if [[ -z "$wanted" ]]; then
        return 0
    fi
    total="$(printf '%s\n' "$wanted" | wc -l | tr -d ' ')"
    models="$(printf '%s\n' "$wanted" | grep -c '/models/' || true)"

    LC_ALL=C sort -u "$listing" > "$listing_sorted"
    missing="$(LC_ALL=C comm -23 <(printf '%s\n' "$wanted") "$listing_sorted")"
    if [[ -n "$missing" ]]; then
        local count
        count="$(printf '%s\n' "$missing" | wc -l | tr -d ' ')"
        echo "$count of $total resource files of the source tree are missing from $artifact:" >&2
        printf '%s\n' "$missing" | head -40 >&2
        annotate error "Resource files missing from $(basename "$artifact")" \
            "$count of $total resource files of the source tree are not in the jar. First ones:"$'\n'"$(printf '%s\n' "$missing" | head -25)"
        exit 1
    fi
    echo "All $total resource files ($models of them under models/) are in $artifact"
    annotate notice "Resource files in $(basename "$artifact")" \
        "All $total resource files of the source tree that belong in this jar are in it ($models of them under models/)."
}

# GTNHLib (and the forks of it that are in use) refuses to hand out assets/<domain>/models/*.json
# and blockstates/*.json from a jar whose pack.mcmeta says a pack_format below 4, or that has no
# pack.mcmeta at all (FML then supplies a dummy one that says 1). The legacy JSON block models are
# opened through the resource manager, and the game log of v9 (pack_format 1) showed all 16 of them
# refused: "ResourcePackFileNotFoundException" for files that the jar contains. So every mod jar
# needs a pack.mcmeta with a pack_format of at least $min_pack_format.
require_pack_format() {
    local artifact="$1"
    local name mcmeta format level
    name="$(basename "$artifact")"

    # The layout of the 1.12.2 branch is different; this check is for 1.7.10.
    if [[ "$minecraft_version" != '1.7.10' ]]; then
        return 0
    fi

    level=warning
    if (( min_pack_format > 0 )); then
        level=error
    fi

    if ! grep -Fqx 'pack.mcmeta' "$listing"; then
        echo "pack.mcmeta is missing from $artifact" >&2
        annotate "$level" "pack.mcmeta missing from $name" \
            "The jar has no pack.mcmeta, so FML supplies one that says pack_format 1 and GTNHLib refuses the JSON models of the jar."
        if (( min_pack_format > 0 )); then
            exit 1
        fi
        return 0
    fi

    mcmeta="$(read_jar_entry "$artifact" pack.mcmeta)" || {
        echo "Could not read pack.mcmeta from $artifact" >&2
        exit 1
    }
    format="$(printf '%s' "$mcmeta" | tr -d '\n' \
        | sed -n 's/.*"pack_format"[[:space:]]*:[[:space:]]*\([0-9][0-9]*\).*/\1/p')"
    if [[ -z "$format" ]]; then
        echo "pack.mcmeta of $artifact has no numeric pack_format" >&2
        annotate "$level" "pack_format missing in $name" "pack.mcmeta has no numeric pack.pack_format."
        if (( min_pack_format > 0 )); then
            exit 1
        fi
        return 0
    fi

    echo "pack.mcmeta of $artifact says pack_format $format"
    if (( format < min_pack_format )); then
        echo "pack_format $format of $artifact is below $min_pack_format: GTNHLib refuses the JSON models of such a jar" >&2
        annotate error "pack_format too low in $name" \
            "pack.mcmeta says pack_format $format; at least $min_pack_format is needed, or GTNHLib refuses models/*.json of the jar."
        exit 1
    fi
    pack_format_report+="${name#"$artifact_prefix"-}=$format "
}

for spec in "${expected[@]}"; do
    classifier="${spec%%:*}"
    extension="${spec##*:}"
    artifact="$artifact_dir/$artifact_prefix-$classifier.$extension"

    if [[ ! -f "$artifact" ]]; then
        echo "Expected artifact is missing: $artifact" >&2
        exit 1
    fi

    if (( $(wc -c < "$artifact") < 512 )); then
        echo "Artifact is unexpectedly small: $artifact" >&2
        exit 1
    fi

    jar tf "$artifact" | tr -d '\r' > "$listing"
    if [[ ! -s "$listing" ]]; then
        echo "Artifact is empty or unreadable: $artifact" >&2
        exit 1
    fi

    case "$classifier" in
        API|MDK)
            ;;
        *)
            require_pack_format "$artifact"
            ;;
    esac

    case "$classifier" in
        Core)
            require_exact_entry 'mekanism/common/Mekanism.class' "$artifact"
            reject_matching_entry '^(mekanism/(generators|tools|ultimate|nuclear|mekasuit)/|defense/)' 'module class' "$artifact"

            if [[ "$minecraft_version" == '1.12.2' ]]; then
                reject_matching_entry '^assets/mekanism(generators|tools|ultimate|nuclear|mekasuit)/' 'module asset' "$artifact"
            fi
            if [[ "$minecraft_version" == '1.7.10' ]]; then
                require_coremod "$artifact"
            fi
            require_assets "$artifact" '^assets/' '^assets/(mekanismgenerators|mekanismultimate|mekanismnuclear|mekanismmekasuit|defense)/'
            ;;
        ALL)
            require_exact_entry 'mekanism/common/Mekanism.class' "$artifact"
            require_exact_entry 'mekanism/generators/common/MekanismGenerators.class' "$artifact"
            require_exact_entry 'mekanism/tools/common/MekanismTools.class' "$artifact"
            require_exact_entry 'mekanism/ultimate/common/MekanismUltimate.class' "$artifact"
            if [[ "$has_nuclear" == true ]]; then
                require_exact_entry 'mekanism/nuclear/common/MekanismNuclear.class' "$artifact"
            fi
            if [[ "$has_mekasuit" == true ]]; then
                require_exact_entry 'mekanism/mekasuit/common/MekanismMekaSuit.class' "$artifact"
            fi

            if [[ "$minecraft_version" == '1.7.10' ]]; then
                require_exact_entry 'defense/common/DefenseTech.class' "$artifact"
                require_coremod "$artifact"
            fi
            require_assets "$artifact" '^assets/'
            ;;
        API)
            require_matching_entry '^mekanism/api/.*\.class$' 'compiled Mekanism API class' "$artifact"

            if [[ "$minecraft_version" == '1.12.2' ]]; then
                require_matching_entry '^mekanism/api/.*\.java$' 'Mekanism API source' "$artifact"
            fi
            ;;
        DEV)
            require_exact_entry 'mekanism/common/Mekanism.class' "$artifact"
            require_exact_entry 'mekanism/common/Mekanism.java' "$artifact"
            require_assets "$artifact" '^assets/'
            ;;
        DefenseTech)
            require_exact_entry 'defense/common/DefenseTech.class' "$artifact"
            require_assets "$artifact" '^assets/defense/'
            ;;
        Generators)
            require_exact_entry 'mcmod.info' "$artifact"
            require_exact_entry 'mekanism/generators/common/MekanismGenerators.class' "$artifact"
            require_assets "$artifact" '^assets/mekanismgenerators/'
            ;;
        MDK)
            require_matching_entry '^mekanism/api/.*\.java$' 'Mekanism API source' "$artifact"
            ;;
        Tools)
            require_exact_entry 'mcmod.info' "$artifact"
            require_exact_entry 'mekanism/tools/common/MekanismTools.class' "$artifact"
            ;;
        Ultimate)
            require_exact_entry 'mcmod.info' "$artifact"
            require_exact_entry 'mekanism/ultimate/common/MekanismUltimate.class' "$artifact"
            require_assets "$artifact" '^assets/mekanismultimate/'
            ;;
        Nuclear)
            require_exact_entry 'mcmod.info' "$artifact"
            require_exact_entry 'mekanism/nuclear/common/MekanismNuclear.class' "$artifact"
            require_assets "$artifact" '^assets/mekanismnuclear/'
            ;;
        MekaSuit)
            require_exact_entry 'mcmod.info' "$artifact"
            require_exact_entry 'mekanism/mekasuit/common/MekanismMekaSuit.class' "$artifact"
            require_assets "$artifact" '^assets/mekanismmekasuit/'
            ;;
    esac

    echo "Validated $artifact"
done

# One annotation for all jars: GitHub shows at most 10 notices per step and the resource check above
# already writes one per jar.
if [[ -n "$pack_format_report" ]]; then
    annotate notice "pack_format of the mod jars" \
        "${pack_format_report}(GTNHLib refuses models/*.json of a jar below 4)"
fi
