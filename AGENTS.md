# Rules for AI coding agents

Standing instructions from the owner of this fork (Max-Haswell). They apply to every session: follow them without asking again.

## 1. Every change gets a new release, automatically

The owner's words (2026-12-30): «делать релиз новой версии с последними изменениями автоматически всегда, а не только один раз» and «в конце пиши какой релиз сделал».

After any change that lands in this repository (code, workflows, docs), do all of this without being asked:

1. Commit and push to the session branch and open a pull request from it into the base branch named in the session's branch note (`gh pr create --base <that branch>`).
2. Wait for the `Fork release` check on the pull request (job `Build and validate`: it compiles everything, validates the jars - classes, manifest entries and that every resource file of `src/main/resources/assets` is in the jar that should carry it - and runs the coremod smoke test). It is the only release gate. `gradle.yml` ("Build and publish development artifacts", the stock workflow of the upstream project) also runs on every push and should be green: its publication to the Reposilite server of the upstream project is skipped when the secret `MAVEN_URL` is not set (before that check every run failed at that step with `MAVEN_URL is required when MAVEN_PUBLISH=true`), so a red run now means a real failure. `maven.yml` ("Publish release") has the same publication step and was left as it is: it starts only when someone publishes a release by hand, and the `Fork release` workflow publishes with `GITHUB_TOKEN`, whose events start no other workflow. Known and unexplained: the `pull_request_target` run of `gradle.yml` ends in `startup_failure` on pull requests (the API gives no reason), and `Self-hosted runner probe` runs end cancelled (the fork has no self-hosted runner).
3. Merge the pull request: `gh pr merge <n> --merge --repo Max-Haswell/Mekanism-Community-Edition`.
4. Start the release build on the branch the pull request was merged into, always with an explicit `--ref`: `gh workflow run fork-release.yml --repo Max-Haswell/Mekanism-Community-Edition --ref <that branch> --json` with `{"tag": "vN", "changes": "...", "notes": "..."}` on stdin. Do not rely on the default branch: on 2026-12-30 the default branch of this fork was changed to the session branch (by whom or what is not known), and a run without `--ref` then builds that branch instead of the merged state. Check `head_branch` and `head_sha` of the new run (`gh api repos/<repo>/actions/runs/<id>`) before waiting for it.
5. Wait for the run and check the release: title, notes, all 11 files named `Mekanism.Community.Edition-vN-<X>` (for example `Mekanism.Community.Edition-v2-ALL.jar`), and the tag on the merge commit of that branch.

Details:

- File names are the owner's choice: `Mekanism.Community.Edition-<tag>-<X>` with dots between the words and no Minecraft version (`ALL.jar`, `API.jar`, `Core.jar`, `DEV.jar`, `DefenseTech.jar`, `Generators.jar`, `MDK.zip`, `MekaSuit.jar`, `Nuclear.jar`, `Tools.jar`, `Ultimate.jar`). The scheme is in `.github/scripts/prepare-release.py`; keep the files and the notes of older releases in line with it.
- `tag` is the next number after the latest release (`gh release list`): v1, v2, v3, ... The workflow refuses an existing tag. Never reuse one.
- `changes`: Russian, one change per line, `**Категория**: описание | commit hashes`, only what is new since the previous release. `notes`: an optional Russian paragraph; say so when a change has not been tried in the game.
- Do not change `mod_version` in `gradle.properties` (1.0.0). The release number lives in the tag and the file names. The addon jars require exactly that Mekanism version, and a client normally needs the same mod version as its server. (Decision of the agent, not a rule of the owner: change it only if the owner asks.)
- What is inside the file a user downloaded: `gh workflow run verify-release.yml --repo Max-Haswell/Mekanism-Community-Edition --ref <a branch that has the file> -f tag=vN`. It downloads the published assets, prints size and SHA-256 of each and runs `validate-release-artifacts.sh` on them against the source tree at the tag (annotations of the job; the token is read-only). Use it before blaming a user's file or the build. GitHub also shows the SHA-256 of every asset (`digest` in `gh api repos/<repo>/releases/tags/vN`).

## 2. End every reply with the release that was made

The last line of every reply names the release: `Релиз: v2 — <link>`. If no release was made (nothing changed, or it failed), say so and why: `Релиз: не делался — <причина>`.

## Other conventions

- Talk to the owner in Russian. Commit messages and pull request text are in English, release notes in Russian.
- The upstream repository (Thorfusion/Mekanism-Community-Edition) is read-only.
- `.gitignore` is a whitelist: new top-level files have to be whitelisted there.
- `Core.jar` and `ALL.jar` are coremods (manifest entries `FMLCorePlugin` and `FMLCorePluginContainsFMLMod` in `build.gradle`; code in `src/main/java/mekanism/coremod`). Reason: NuclearCraft carries an older copy of `mekanism.api` in its own jar, and without the coremod that copy wins on the launch class loader and Mekanism stops with `NoSuchFieldError: METHANE_BURN_TIME`. The coremod runs before Minecraft exists: its classes must not refer to Minecraft or to other `mekanism` classes. Two rules for the class transformer, learned from `v4`, which broke the game: it must be registered before every other transformer (`@SortingIndex` below 0 on the plugin; FML and Forge use 0), and it must never replace a class that another transformer has already changed. Forge's transformers rewrite the classes of `mekanism.api` on the way (every event class gets its listener list there); `v4` replaced them with the bytes from the jar, a handler for one event then received every event on the Forge bus, and the game stopped with a `ClassCastException`. CI checks the manifest and the classes (`validate-release-artifacts.sh`) and reproduces the crash with the real launchwrapper class loader (`.github/scripts/coremod-smoke`). The game itself is not started in CI.
- The legacy JSON block models (`src/main/java/mekanism/ultimate/client/render`) are opened through `LegacyModelResources.open`: the resource manager first (so a resource pack can replace a model), then the class path, then the mod file of the domain itself. Reason: in a game log of `v6` the resource manager answered "not found" for 7 models that the published jar does contain (the SHA-256 of the owner's file matched the release, and CI listed every file); the cause has not been found. The first failed read writes the packs and files involved to `latest.log` (`Details of the first model file the resource manager could not read`), and every start logs `Legacy block models loaded: N of M`. It is a workaround, not a fix of the cause.
