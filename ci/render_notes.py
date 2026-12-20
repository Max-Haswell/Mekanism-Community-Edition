#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Генерация заметок релиза из шаблона и lib/deps.json.

Использование: RELEASE_TAG=vN python3 ci/render_notes.py <шаблон.md> <выход.md>
{{TAG}} заменяется на выпускаемую версию из окружения RELEASE_TAG;
{{Ключ}} — на deps.json[Ключ].version (без ведущей 'v').
Если в шаблоне остаются неподставленные {{...}} — выход с ошибкой.
"""
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def main():
    if len(sys.argv) != 3:
        print(__doc__, file=sys.stderr)
        return 2
    tpl_path, out_path = sys.argv[1], sys.argv[2]
    tag = os.environ.get("RELEASE_TAG", "")

    with open(os.path.join(ROOT, "lib", "deps.json"), encoding="utf-8") as f:
        deps = json.load(f)
    with open(os.path.join(ROOT, tpl_path) if not os.path.isabs(tpl_path) else tpl_path,
              encoding="utf-8") as f:
        text = f.read()

    def subst(m):
        key = m.group(1)
        if key == "TAG":
            if not tag:
                raise KeyError("{{TAG}} в шаблоне, но окружение RELEASE_TAG не задано")
            return tag
        if key not in deps:
            raise KeyError("нет ключа %r в lib/deps.json" % key)
        return deps[key]["version"].lstrip("v")

    try:
        text = re.sub(r"\{\{(\w+)\}\}", subst, text)
    except KeyError as e:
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
