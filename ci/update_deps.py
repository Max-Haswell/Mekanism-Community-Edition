#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Синхронизация джаров зависимостей в lib/ с версиями из lib/deps.json.

Имена файлов версионные (asset-шаблон из deps.json, например
buildcraft-7.2.2-dev.jar); строка `compile name:` в build.gradle
синхронизируется автоматически через "prefix".

Обычный режим (по умолчанию):
    докачать джары, отсутствующие в lib/, за версии, записанные в deps.json.

--check-latest (режим релизной сборки):
    свериться с releases/latest каждого репозитория; при отличии от записанной
    версии — скачать новую версию, удалить старый файл, обновить deps.json
    и build.gradle.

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
import re
import subprocess
import sys
import zipfile
import io

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEPS_PATH = os.path.join(ROOT, "lib", "deps.json")
LIB_DIR = os.path.join(ROOT, "lib")
GRADLE_PATH = os.path.join(ROOT, "build.gradle")


def gh(args, binary=False):
    """Вызов gh api; при binary=True возвращает stdout байтами."""
    cmd = ["gh", "api"] + args
    r = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                       env=os.environ.copy())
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


def jar_name(dep, version):
    return dep["asset"].format(version=version)


def sources_name(dep, version):
    return dep["sources"].format(version=version)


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


def sync_gradle(dep, version):
    """Гарантирует в build.gradle строку compile name: '<версионное имя>'."""
    with open(GRADLE_PATH, encoding="utf-8") as f:
        text = f.read()
    base = jar_name(dep, version)[:-len(".jar")]
    pat = re.compile(r"(compile name: ')%s-[^']*(')" % re.escape(dep["prefix"]))
    new_text, n = pat.subn(lambda m: m.group(1) + base + m.group(2), text)
    if n != 1:
        raise RuntimeError("build.gradle: не найдена ровно одна строка compile name: '%s-...' (найдено %d)"
                           % (dep["prefix"], n))
    if new_text != text:
        with open(GRADLE_PATH, "w", encoding="utf-8") as f:
            f.write(new_text)
        print("  build.gradle: %s → %s" % (dep["prefix"], base))
        return True
    return False


def save_deps(deps):
    with open(DEPS_PATH, "w", encoding="utf-8") as f:
        json.dump(deps, f, ensure_ascii=False, indent=2)
        f.write("\n")


def main():
    check_latest = "--check-latest" in sys.argv or os.environ.get("CHECK_LATEST") == "true"
    dry_run = "--dry-run" in sys.argv

    with open(DEPS_PATH, encoding="utf-8") as f:
        deps = json.load(f)

    actions = []  # (name, kind, detail, new_version)
    for name, dep in sorted(deps.items()):
        version = dep["version"]
        path = os.path.join(LIB_DIR, jar_name(dep, version))

        if check_latest:
            tag = latest_tag(dep["repo"])
            if tag != version:
                actions.append((name, "update", "%s → %s" % (version, tag), tag))
                continue

        if not os.path.isfile(path):
            actions.append((name, "download", "нет файла, версия " + version, version))

    if not actions:
        mode = "check-latest" if check_latest else "bootstrap"
        print("Зависимости актуальны (%s), скачивание не требуется." % mode)
        # синхронизация build.gradle всё равно проверяется
        if not dry_run:
            for name, dep in sorted(deps.items()):
                sync_gradle(dep, dep["version"])
        return 0

    for name, kind, detail, _ in actions:
        print("%s: %s — %s" % (kind.upper(), name, detail))

    if dry_run:
        print("--dry-run: ничего не скачиваем.")
        return 0

    errors = 0
    gradle_changed = False
    for name, kind, detail, new_version in actions:
        dep = deps[name]
        old_version = dep["version"]
        try:
            fname = jar_name(dep, new_version)
            data = download_asset(dep["repo"], new_version, fname)
            validate(name, data, dep)
            # удаляем файл старой версии (если обновлялись и он был)
            if kind == "update":
                old_file = os.path.join(LIB_DIR, jar_name(dep, old_version))
                if os.path.isfile(old_file):
                    os.remove(old_file)
                old_src = os.path.join(LIB_DIR, sources_name(dep, old_version))
                if os.path.isfile(old_src):
                    os.remove(old_src)
            with open(os.path.join(LIB_DIR, fname), "wb") as f:
                f.write(data)
            # исходники — по возможности (у EventHelper их может не быть)
            try:
                src = sources_name(dep, new_version)
                src_data = download_asset(dep["repo"], new_version, src)
                with open(os.path.join(LIB_DIR, src), "wb") as f:
                    f.write(src_data)
            except Exception as e:
                print("  sources для %s пропущены: %s" % (name, e))
            if dep["version"] != new_version:
                dep["version"] = new_version
            if sync_gradle(dep, new_version):
                gradle_changed = True
            print("  OK: %s (%d КБ)" % (fname, len(data) // 1024))
        except Exception as e:
            errors += 1
            print("  ОШИБКА %s: %s" % (name, e), file=sys.stderr)

    save_deps(deps)
    if errors:
        print("Синхронизация завершилась с ошибками: %d" % errors, file=sys.stderr)
        return 1
    print("Синхронизация завершена." + (" build.gradle обновлён." if gradle_changed else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main())
