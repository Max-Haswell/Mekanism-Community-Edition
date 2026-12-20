#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Генерация заметок релиза из шаблона и lib/deps.json.

Использование:
    RELEASE_TAG=vN RELEASE_PREV_TAG=vN-1 python3 ci/render_notes.py <шаблон.md> <выход.md>

Подстановки:
  {{TAG}}     — выпускаемая версия из окружения RELEASE_TAG;
  {{COMMITS}} — строки таблицы «Внесённые изменения»: коммиты диапазона
                RELEASE_PREV_TAG...GITHUB_SHA (GitHub Compare API, `gh`);
                если RELEASE_PREV_TAG пуст — «Первая публикация релиза»;
  {{Ключ}}    — deps.json[Ключ].version (без ведущей 'v').

Если в шаблоне остаются неподставленные {{...}} — выход с ошибкой.
"""
import json
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REPO_FALLBACK = "Max-Haswell/Mekanism-Community-Edition"
MAX_ROWS = 40
HEADER = "| # | Описание изменения | Коммит |\n|---|---|---|"
NO_CHANGES = "Только описание релиза — изменений кода нет."


def commits_table(prev, repo, head):
    """Таблица коммитов от prev до head через GitHub Compare API."""
    if not prev:
        return HEADER + "\n| 1 | Первая публикация релиза | — |"
    jq = '.commits | map({sha: .sha[0:7], msg: (.commit.message | split("\\n")[0])})'
    try:
        out = subprocess.run(
            ["gh", "api", "repos/%s/compare/%s...%s" % (repo, prev, head), "--jq", jq],
            check=True, capture_output=True, text=True,
        ).stdout
        commits = json.loads(out)
    except (OSError, subprocess.CalledProcessError, json.JSONDecodeError) as e:
        raise RuntimeError("не удалось получить коммиты %s...%s: %s" % (prev, head, e))

    # служебные коммиты (синхронизация зависимостей, правки самих заметок) не выводятся
    kept = [
        c for c in commits
        if not (c.get("msg") or "").strip().startswith(
            ("ci: синхронизация", "Релизные заметки:")
        )
    ]
    if not kept:
        return HEADER + "\n| 1 | Изменений нет | — |"
    rows = []
    for i, c in enumerate(kept[:MAX_ROWS], 1):
        msg = (c.get("msg") or "").strip() or "(пустое сообщение)"
        if len(msg) > 160:
            msg = msg[:157] + "…"
        # сообщение коммита не должно ронять проверку неподставленных {{...}}
        msg = msg.replace("{{", "{\u200b").replace("}}", "\u200b}")
        msg = msg.replace("|", "\\|")
        rows.append(
            "| %d | %s | [%s](https://github.com/%s/commit/%s) |"
            % (i, msg, c["sha"], repo, c["sha"])
        )
    if len(kept) > MAX_ROWS:
        rows.append("| — | … и ещё %d коммитов | — |" % (len(kept) - MAX_ROWS))
    return HEADER + "\n" + "\n".join(rows)


def main():
    if len(sys.argv) != 3:
        print(__doc__, file=sys.stderr)
        return 2
    tpl_path, out_path = sys.argv[1], sys.argv[2]
    tag = os.environ.get("RELEASE_TAG", "")
    prev = os.environ.get("RELEASE_PREV_TAG", "")
    repo = os.environ.get("GITHUB_REPOSITORY", REPO_FALLBACK)
    head = os.environ.get("GITHUB_SHA", "")
    if not head:
        head = subprocess.run(
            ["git", "rev-parse", "HEAD"], cwd=ROOT,
            capture_output=True, text=True, check=True,
        ).stdout.strip()

    with open(os.path.join(ROOT, "lib", "deps.json"), encoding="utf-8") as f:
        deps = json.load(f)
    with open(os.path.join(ROOT, tpl_path) if not os.path.isabs(tpl_path) else tpl_path,
              encoding="utf-8") as f:
        text = f.read()

    cache = {}

    def subst(m):
        key = m.group(1)
        if key == "TAG":
            if not tag:
                raise KeyError("{{TAG}} в шаблоне, но окружение RELEASE_TAG не задано")
            return tag
        if key == "COMMITS":
            if "commits" not in cache:
                cache["commits"] = commits_table(prev, repo, head)
            return cache["commits"]
        if key not in deps:
            raise KeyError("нет ключа %r в lib/deps.json" % key)
        return deps[key]["version"].lstrip("v")

    try:
        text = re.sub(r"\{\{(\w+)\}\}", subst, text)
    except (KeyError, RuntimeError) as e:
        print(str(e), file=sys.stderr)
        return 1

    left = re.findall(r"\{\{\w+\}\}", text)
    if left:
        print("не подставлены: %s" % ", ".join(sorted(set(left))), file=sys.stderr)
        return 1

    out = out_path if os.path.isabs(out_path) else os.path.join(ROOT, out_path)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "w", encoding="utf-8") as f:
        f.write(text)
    print("заметки записаны: %s" % out)
    return 0


if __name__ == "__main__":
    sys.exit(main())
