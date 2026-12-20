#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Синхронизация джаров зависимостей в lib/ с версиями из lib/deps.json.

Имена файлов версионные. Для релизов, где имя ассета не выводится из тега
(например Max-Haswell/Thermal-Mods: тег v2 → CoFHCore-v3.1.4-330-server.jar),
задаётся поле "asset_regex" — имя ассета подбирается регулярным выражением
по списку ассетов релиза.

Обычный режим (по умолчанию):
    докачать джары, отсутствующие в lib/, за версии, записанные в deps.json.

--check-latest (режим релизной сборки):
    свериться с releases/latest каждого репозитория; при отличии от записанной
    версии — скачать новую версию, удалить старый файл, обновить deps.json
    и build.gradle.

--dry-run: показать план, ничего не менять.

После скачивания джар проверяется: mcmod.info (если есть) должен заявлять
mcversion 1.7.10; обязательные классы/пакеты из "require" должны присутствовать.

Требуется авторизованный gh (в CI задаётся GH_TOKEN).
"""
import json
import os
import glob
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


def release_asset_names(repo, tag):
    out = gh(["repos/%s/releases/tags/%s" % (repo, tag), "--jq", ".assets[].name"])
    return [l for l in out.splitlines() if l]


def download_asset(repo, tag, name):
    out = gh(["repos/%s/releases/tags/%s" % (repo, tag),
              "--jq", '.assets[] | select(.name=="%s") | .id' % name])
    if not out:
        raise RuntimeError("в релизе %s@%s нет ассета %s" % (repo, tag, name))
    aid = int(out.splitlines()[0])
    return gh(["repos/%s/releases/assets/%d" % (repo, aid),
               "-H", "Accept: application/octet-stream"], binary=True)


def expected_name(dep, version):
    """Ожидаемое имя файла (шаблон); None — если только asset_regex."""
    if "asset" in dep:
        return dep["asset"].format(version=version)
    return None


def local_files(dep):
    """Файлы этой зависимости, уже лежащие в lib/."""
    if "asset_regex" in dep:
        pat = re.compile(dep["asset_regex"])
        return [os.path.basename(p) for p in sorted(glob.glob(os.path.join(LIB_DIR, "*.jar")))
                if pat.fullmatch(os.path.basename(p))]
    name = expected_name(dep, dep["version"])
    return [name] if name and os.path.isfile(os.path.join(LIB_DIR, name)) else []


def resolve_asset(dep, tag):
    """Имя ассета для скачивания: шаблон или подбор по asset_regex."""
    if "asset" in dep:
        return dep["asset"].format(version=tag)
    pat = re.compile(dep["asset_regex"])
    for n in release_asset_names(dep["repo"], tag):
        if pat.fullmatch(n):
            return n
    raise RuntimeError("%s@%s: нет ассета, подходящего под %s"
                       % (dep["repo"], tag, dep["asset_regex"]))


def sources_name(dep, version):
    if "sources" not in dep:
        return None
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


def strip_jar(path, prefixes):
    """Вырезает из джара записи с указанными префиксами (strip в deps.json).

    Например, CoFHCore-server содержит классы net/minecraft/, которые в
    classpath затеняют forgeBin — javac не находит поля MCP-имён. MC-типы
    он берёт из forgeBin, поэтому вырезание безопасно.
    """
    if not prefixes or not os.path.isfile(path):
        return 0
    try:
        zin = zipfile.ZipFile(path)
    except Exception:
        return 0
    with zin:
        names = zin.namelist()
        drop = {n for n in names if any(n.startswith(p) for p in prefixes)}
        if not drop:
            return 0

        def is_sig(n):
            u = n.upper()
            return u.startswith("META-INF/") and u.endswith((".SF", ".RSA", ".DSA"))

        tmp = path + ".strip-tmp"
        with zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zout:
            for info in zin.infolist():
                n = info.filename
                if n in drop or is_sig(n):
                    continue
                zout.writestr(info, zin.read(n))
        os.replace(tmp, path)
    print("  strip %s: удалено записей %d" % (os.path.basename(path), len(drop)))
    return len(drop)


def sync_gradle(dep, filename):
    """Гарантирует в build.gradle строку compile name: '<имя без .jar>'."""
    with open(GRADLE_PATH, encoding="utf-8") as f:
        text = f.read()
    base = filename[:-len(".jar")] if filename.endswith(".jar") else filename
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
        have = local_files(dep)

        if check_latest:
            tag = latest_tag(dep["repo"])
            if tag != version:
                actions.append((name, "update", "%s → %s" % (version, tag), tag))
                continue

        if not have:
            actions.append((name, "download", "нет файла, версия " + version, version))

    if not actions:
        mode = "check-latest" if check_latest else "bootstrap"
        print("Зависимости актуальны (%s), скачивание не требуется." % mode)

    for name, kind, detail, _ in actions:
        print("%s: %s — %s" % (kind.upper(), name, detail))

    if dry_run:
        print("--dry-run: ничего не скачиваем.")
        return 0

    errors = 0
    downloaded = {}  # name → filename
    for name, kind, detail, new_version in actions:
        dep = deps[name]
        old_version = dep["version"]
        try:
            fname = resolve_asset(dep, new_version)
            data = download_asset(dep["repo"], new_version, fname)
            validate(name, data, dep)
            # удаляем файлы старой версии (для regex — все прежние совпадения)
            for old in local_files(dep):
                if old != fname:
                    os.remove(os.path.join(LIB_DIR, old))
                    old_src = os.path.join(LIB_DIR, old[:-len(".jar")] + "-sources.jar")
                    if os.path.isfile(old_src):
                        os.remove(old_src)
            with open(os.path.join(LIB_DIR, fname), "wb") as f:
                f.write(data)
            strip_jar(os.path.join(LIB_DIR, fname), dep.get("strip"))
            # исходники — по возможности (могут отсутствовать у релиза)
            src = sources_name(dep, new_version)
            if src:
                try:
                    src_data = download_asset(dep["repo"], new_version, src)
                    with open(os.path.join(LIB_DIR, src), "wb") as f:
                        f.write(src_data)
                except Exception as e:
                    print("  sources для %s пропущены: %s" % (name, e))
            if dep["version"] != new_version:
                dep["version"] = new_version
            downloaded[name] = fname
            print("  OK: %s (%d КБ)" % (fname, len(data) // 1024))
        except Exception as e:
            errors += 1
            print("  ОШИБКА %s: %s" % (name, e), file=sys.stderr)

    # синхронизация build.gradle для всех зависимостей с разрешимым именем файла
    gradle_changed = False
    for name, dep in sorted(deps.items()):
        try:
            if name in downloaded:
                fname = downloaded[name]
            else:
                have = local_files(dep)
                fname = have[0] if have else expected_name(dep, dep["version"])
            if fname and sync_gradle(dep, fname):
                gradle_changed = True
            # идемпотентный strip для уже лежащих в репозитории джаров
            if fname:
                strip_jar(os.path.join(LIB_DIR, fname), dep.get("strip"))
        except Exception as e:
            errors += 1
            print("  ОШИБКА build.gradle %s: %s" % (name, e), file=sys.stderr)

    save_deps(deps)
    if errors:
        print("Синхронизация завершилась с ошибками: %d" % errors, file=sys.stderr)
        return 1
    print("Синхронизация завершена." + (" build.gradle обновлён." if gradle_changed else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main())
