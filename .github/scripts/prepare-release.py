#!/usr/bin/env python3
"""Prepare the GitHub release files and notes for fork-release.yml.

1. Renames the built artifacts to the scheme Mekanism.Community.Edition-<tag>-<X>,
   so the release tag is part of the file name and the Minecraft version is not:
   Mekanism-Community-Edition-1.7.10-1.0.0-ALL.jar
   -> Mekanism.Community.Edition-v1-ALL.jar
   The version inside the jars is not touched.
2. Writes the release notes in Russian, in the layout used for this account's
   releases: a table of changes followed by installation steps.

All input comes from environment variables, so nothing typed into the workflow
form is ever interpolated into a shell script.

Environment:
  TAG                release tag; empty for runs that publish nothing ("preview" is used)
  PREFIX             artifact prefix, for example Mekanism-Community-Edition-1.7.10-1.0.0
  MC_VERSION         for example 1.7.10
  FORGE_VERSION      for example 10.13.4.1614-1.7.10
  MOD_VERSION        internal mod version, for example 1.0.0
  CHANGES            one change per line: "description | commit hashes" (hashes optional);
                     in the web form lines can be separated with " ;; "
  EXTRA_NOTES        optional paragraph shown under the changes table
  GITHUB_REPOSITORY  owner/name, used for commit links
  SRC_DIR, DST_DIR, NOTES_FILE   default: output, release, release-notes.md
"""
import os
import re
import shutil
import sys
from pathlib import Path

# Start of every release file name: <this>-<tag>-<X>, for example Mekanism.Community.Edition-v1-ALL.jar.
RELEASE_FILE_PREFIX = 'Mekanism.Community.Edition'
OPTIONAL_MODS = [
    'BuildCraft', 'IC2', 'CoFHCore', 'ComputerCraft', 'Galacticraft', 'MineTweaker3', 'Et Futurum Requiem',
]
COMMIT_LIST = re.compile(r'^[0-9a-f]{7,40}(?:[\s,]+[0-9a-f]{7,40})*$', re.IGNORECASE)
LIST_MARKER = re.compile(r'^(?:[-*]\s+|\d+[.)]\s+)')


def fail(message):
    print('::error::' + message)
    sys.exit(1)


def env(name, default='', required=False):
    value = os.environ.get(name, default).strip()
    if required and not value:
        fail('Environment variable %s is required.' % name)
    return value


def parse_changes(text):
    """Return [(description, [commit hashes])] from the CHANGES input."""
    rows = []
    for raw in re.split(r'\r?\n| ;; ', text):
        line = LIST_MARKER.sub('', raw.strip())
        if not line:
            continue
        head, separator, tail = line.rpartition(' | ')
        if separator and COMMIT_LIST.match(tail.strip()):
            description = head.strip()
            commits = re.findall(r'[0-9a-f]{7,40}', tail, re.IGNORECASE)
        else:
            description = line
            commits = []
        rows.append((description.replace('|', r'\|'), commits))
    return rows


def changes_section(rows, repository):
    lines = ['## Внесённые изменения', '']
    if not rows:
        lines.append('Список изменений не указан.')
        return '\n'.join(lines)
    lines += ['| # | Описание изменений | Коммит |', '| --- | --- | --- |']
    for number, (description, commits) in enumerate(rows, 1):
        links = ', '.join(
            '[%s](https://github.com/%s/commit/%s)' % (commit[:7], repository, commit) for commit in commits
        ) or '—'
        lines.append('| %d | %s | %s |' % (number, description, links))
    return '\n'.join(lines)


def install_section(all_name, mc_version, forge_version, mod_version, tag):
    forge = forge_version.split('-')[0]
    optional = ', '.join('**%s**' % name for name in OPTIONAL_MODS[:-1]) + ' и **%s**' % OPTIONAL_MODS[-1]
    warning = ''
    major = mod_version.split('.')[0]
    if major.isdigit() and int(major) < 9:
        warning = (' Внутренняя версия мода — %s, поэтому аддоны, которым нужен Mekanism версии 9.x и выше, '
                   'могут не загрузиться.' % mod_version)
    return '\n'.join([
        '## Установка',
        '',
        '1. Скачайте `%s` (раздел Assets ниже): все модули в одном файле. Файлы `API`, `MDK` и `DEV` нужны '
        'только разработчикам модов.' % all_name,
        '2. Поместите jar-файл в папку `mods` вашего Minecraft %s.' % mc_version,
        '3. Нужен **Minecraft Forge %s**. По README мода сборка для %s должна включать **ForgeMultipart** и '
        'подходящие библиотеки **CodeChicken**. Моды %s не обязательны: при их наличии подключаются '
        'интеграции.%s' % (forge, mc_version, optional, warning),
        '4. Вместо ALL можно взять **Core** и нужные дополнения. Все модули должны быть одной версии (%s). '
        '**Nuclear** требует Core, Generators и Ultimate; **MekaSuit** — Core и Ultimate; **DefenseTech** — Core.' % tag,
        '5. Запустите игру — мод активируется автоматически.',
    ])


def rename_files(src, dst, prefix, new_prefix):
    dst.mkdir(parents=True, exist_ok=True)
    names = []
    for path in sorted(src.iterdir()):
        if path.is_file() and path.name.startswith(prefix + '-'):
            target = dst / (new_prefix + path.name[len(prefix):])
            shutil.move(str(path), str(target))
            names.append(target.name)
    if not names:
        fail('No artifacts named %s-* found in %s.' % (prefix, src))
    return names


def escape_command_data(value):
    return value.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A')


def main():
    if hasattr(sys.stdout, 'reconfigure'):
        sys.stdout.reconfigure(encoding='utf-8')
    tag = env('TAG') or 'preview'
    prefix = env('PREFIX', required=True)
    mc_version = env('MC_VERSION', required=True)
    forge_version = env('FORGE_VERSION', required=True)
    mod_version = env('MOD_VERSION', required=True)
    repository = env('GITHUB_REPOSITORY', required=True)
    src = Path(env('SRC_DIR', 'output'))
    dst = Path(env('DST_DIR', 'release'))
    notes_file = Path(env('NOTES_FILE', 'release-notes.md'))

    if not prefix.endswith('-' + mod_version):
        fail('Artifact prefix %r does not end with the mod version %r.' % (prefix, mod_version))
    new_prefix = '%s-%s' % (RELEASE_FILE_PREFIX, tag)

    names = rename_files(src, dst, prefix, new_prefix)
    all_name = next((name for name in names if name.endswith('-ALL.jar')), new_prefix + '-ALL.jar')

    sections = [changes_section(parse_changes(env('CHANGES')), repository)]
    extra = env('EXTRA_NOTES')
    if extra:
        sections.append(extra)
    sections.append(install_section(all_name, mc_version, forge_version, mod_version, tag))
    sections.append('Лицензии модулей — в `LICENSE.md`.')
    notes = '\n\n'.join(sections) + '\n'
    notes_file.write_text(notes, encoding='utf-8')

    listing = '\n'.join(names)
    print('Release files (%d):\n%s\n\nRelease notes:\n%s' % (len(names), listing, notes))
    print('::notice title=Release files::' + escape_command_data(listing))
    print('::notice title=Release notes preview::' + escape_command_data(notes))
    summary = os.environ.get('GITHUB_STEP_SUMMARY')
    if summary:
        with open(summary, 'a', encoding='utf-8') as handle:
            handle.write('### Release preview: %s\n\n%s\n\nFiles:\n\n```\n%s\n```\n' % (tag, notes, listing))


if __name__ == '__main__':
    main()
