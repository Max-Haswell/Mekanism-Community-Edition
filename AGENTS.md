# Rules for AI coding agents

Standing instructions from the owner of this fork (Max-Haswell). They apply to every session: follow them without asking again.

## 1. Every change gets a new release, automatically

The owner's words (2026-12-30): «делать релиз новой версии с последними изменениями автоматически всегда, а не только один раз» and «в конце пиши какой релиз сделал».

After any change that lands in this repository (code, workflows, docs), do all of this without being asked:

1. Commit and push to the session branch and open a pull request from it into the base branch named in the session's branch note (`gh pr create --base <that branch>`).
2. Wait for the `Fork release` check on the pull request (job `Build and validate`: it compiles everything and validates the jars). It is the only release gate. `gradle.yml` ("Build and publish development artifacts") fails at its publish step because the fork has no Reposilite credentials; that is not caused by a change.
3. Merge the pull request: `gh pr merge <n> --merge --repo Max-Haswell/Mekanism-Community-Edition`.
4. Start the release build on the branch the pull request was merged into, always with an explicit `--ref`: `gh workflow run fork-release.yml --repo Max-Haswell/Mekanism-Community-Edition --ref <that branch> --json` with `{"tag": "vN", "changes": "...", "notes": "..."}` on stdin. Do not rely on the default branch: the platform moves it to the current session branch (it did on 2026-12-30), and a run without `--ref` then builds the session branch instead of the merged state. Check `head_branch` and `head_sha` of the new run (`gh api repos/<repo>/actions/runs/<id>`) before waiting for it.
5. Wait for the run and check the release: title, notes, all 11 files named `Mekanism.Community.Edition-vN-<X>` (for example `Mekanism.Community.Edition-v2-ALL.jar`), and the tag on the merge commit of that branch.

Details:

- File names are the owner's choice: `Mekanism.Community.Edition-<tag>-<X>` with dots between the words and no Minecraft version (`ALL.jar`, `API.jar`, `Core.jar`, `DEV.jar`, `DefenseTech.jar`, `Generators.jar`, `MDK.zip`, `MekaSuit.jar`, `Nuclear.jar`, `Tools.jar`, `Ultimate.jar`). The scheme is in `.github/scripts/prepare-release.py`; keep the files and the notes of older releases in line with it.
- `tag` is the next number after the latest release (`gh release list`): v1, v2, v3, ... The workflow refuses an existing tag. Never reuse one.
- `changes`: Russian, one change per line, `**Категория**: описание | commit hashes`, only what is new since the previous release. `notes`: an optional Russian paragraph; say so when a change has not been tried in the game.
- Do not change `mod_version` in `gradle.properties` (1.0.0). The release number lives in the tag and the file names. The addon jars require exactly that Mekanism version, and a client normally needs the same mod version as its server. (Decision of the agent, not a rule of the owner: change it only if the owner asks.)

## 2. End every reply with the release that was made

The last line of every reply names the release: `Релиз: v2 — <link>`. If no release was made (nothing changed, or it failed), say so and why: `Релиз: не делался — <причина>`.

## Other conventions

- Talk to the owner in Russian. Commit messages and pull request text are in English, release notes in Russian.
- The upstream repository (Thorfusion/Mekanism-Community-Edition) is read-only.
- `.gitignore` is a whitelist: new top-level files have to be whitelisted there.
