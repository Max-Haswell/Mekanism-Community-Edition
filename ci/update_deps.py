#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Синхронизация джаров зависимостей в lib/ с версиями из lib/deps.json.

Обычный режим (по умолчанию):
    докачать джары, отсутствующие в lib/, за версии, записанные в deps.json.

--check-latest (режим релизной сборки):
    свериться с releases/latest каждого репозитория; при отличии от записанной
    версии — скачать новую версию и обновить lib/deps.json.

--dry-run:
    показать план (какие джары были бы скачаны/обновлены), ничего не менять.

После скачивания джар проверяется: mcmod.info (если есть) должен заявлять
mcversion 1.7.10; обязательные классы/пакеты из "require" должны присутствовать
(например, CodeChickenLib — внутри CodeChickenCore, MicdoodleCore API —
внутри Galacticraft).

Требуется авторизованный gh (в CI задаётся GH_TOKEN).
"""
import json
import os
import subprocess
import sys
import zipfile
import io

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEPS_PATH = os.path.join(ROOT, "lib", "deps.json")
LIB_DIR = os.path.join(ROOT, "lib")


def gh(args, binary=False):
    """Вызов gh api; при binary=True возвращает stdout байтами."""
    cmd = ["gh", "api"] + args
    env = os.environ.copy()
    r = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, env=env)
    if r.returncode != 0:
        sys.stderr.write(r.stderr.decode("utf-8", "replace"))
        raise RuntimeError("gh api " + " ".join(args[:3]) + " ... завершился с ошибкой")
    return r.stdout if binary else r.stdout.decode("utf-8", "replace").strip()


def latest_tag(repo):
    return gh(["repos/%s/releases/latest" % repo, "--jq", ".tag_name"])


def asset_id(repo, tag, name):
    out = gh([
        "repos/%s/releases/tags/%s" % (repo, tag),
        "--jq", '.assets[] | select(.name=="%s") | .id' % name,
    ])
    return int(out) if out else None


def download_asset(repo, tag, name):
    aid = asset_id(repo, tag, name)
    if aid is None:
        raise RuntimeError("в релизе %s@%s нет ассета %s" % (repo, tag, name))
    return gh(["repos/%s/releases/assets/%d" % (repo, aid),
               "-H", "Accept: application/octet-stream"], binary=True)


def validate(name, data, dep):
    """Проверка содержимого джара; кидает RuntimeError при проблеме."""
    try:
        zf = zipfile.ZipFile(io.BytesIO(data))
    except zipfile.BadZipFile:
        raise RuntimeError("%s: скачанный файл — не zip" % name)
    if zf.testzip() is not None:
        raise RuntimeError("%s: повреждённый zip" % name)
    names = zf.namelist()
    missing = [p for p in dep.get("require", [])
               if not any(n == p or n.startswith(p) for n in names)]
    if missing:
        raise RuntimeError("%s: в джаре нет обязательного содержимого: %s"
                           % (name, ", ".join(missing)))
    if "mcmod.info" in names:
        try:
            info = json.loads(zf.read("mcmod.info").decode("utf-8", "replace"))
            if isinstance(info, dict):
                info = [info]
            for m in info:
                mc = str(m.get("mcversion", ""))
                if mc and not mc.startswith("1.7.10"):
                    raise RuntimeError("%s: mcmod.info заявляет mcversion=%s (нужен 1.7.10)"
                                       % (name, mc))
        except ValueError:
            pass  # некорректный JSON mcmod.info — не критично, require уже прошёл


def save_deps(deps):
    with open(DEPS_PATH, "w", encoding="utf-8") as f:
        json.dump(deps, f, ensure_ascii=False, indent=2)
        f.write("\n")


def main():
    check_latest = "--check-latest" in sys.argv or os.environ.get("CHECK_LATEST") == "true"
    dry_run = "--dry-run" in sys.argv

    with open(DEPS_PATH, encoding="utf-8") as f:
        deps = json.load(f)

    actions = []  # (name, kind, detail)
    for name, dep in sorted(deps.items()):
        version = dep["version"]
        path = os.path.join(LIB_DIR, dep["file"])

        if check_latest:
            tag = latest_tag(dep["repo"])
            if tag != version:
                actions.append((name, "update", "%s → %s" % (version, tag)))
                version = tag

        missing = not os.path.isfile(path)
        if missing and not any(a[0] == name for a in actions):
            actions.append((name, "download", "нет файла, версия " + version))

    if not actions:
        mode = "check-latest" if check_latest else "bootstrap"
        print("Зависимости актуальны (%s), скачивание не требуется." % mode)
        return 0

    for name, kind, detail in actions:
        print("%s: %s — %s" % (kind.upper(), name, detail))

    if dry_run:
        print("--dry-run: ничего не скачиваем.")
        return 0

    errors = 0
    for name, kind, detail in actions:
        dep = deps[name]
        version = dep["version"] if kind == "download" else detail.split(" → ")[-1]
        asset_name = dep["asset"].format(version=version)
        try:
            data = download_asset(dep["repo"], version, asset_name)
            validate(name, data, dep)
            with open(os.path.join(LIB_DIR, dep["file"]), "wb") as f:
                f.write(data)
            # исходники — по возможности (у EventHelper их может не быть)
            src_tmpl = dep.get("sources")
            if src_tmpl:
                try:
                    src_name = src_tmpl.format(version=version)
                    src_data = download_asset(dep["repo"], version, src_name)
                    src_path = os.path.join(LIB_DIR, dep["file"].replace(".jar", "-sources.jar"))
                    with open(src_path, "wb") as f:
                        f.write(src_data)
                except Exception as e:
                    print("  sources для %s пропущены: %s" % (name, e))
            if dep["version"] != version:
                dep["version"] = version
            print("  OK: %s (%d КБ)" % (dep["file"], len(data) // 1024))
        except Exception as e:
            errors += 1
            print("  ОШИБКА %s: %s" % (name, e), file=sys.stderr)

    save_deps(deps)
    if errors:
        print("Синхронизация завершилась с ошибками: %d" % errors, file=sys.stderr)
        return 1
    print("Синхронизация завершена.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
