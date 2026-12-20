#!/usr/bin/env python3
"""Проверка релизного джара Mekanism-патча.

Использование: verify_jar.py <путь-к-джару> --client|--server

Проверяет:
  * в джаре есть все классы CE-базы (zipTree сработал) и патченные классы из src/;
  * reobf применился (по нашим классам распределены SRG-имена func_*/field_*);
  * манифест НЕ объявляет coremod (FMLCorePlugin): в CE нет класса
    mekanism.common.asm.LoadingHook, и объявление вызывало бы ошибку
    ClassNotFound при загрузке сервера;
  * вариант соответствует флагу: заглушки EventHelper / mcmod.info / @Mod dependencies.
"""
import glob
import json
import sys
import zipfile

def main():
    if len(sys.argv) != 3 or sys.argv[2] not in ("--client", "--server"):
        print(__doc__)
        return 2
    paths = glob.glob(sys.argv[1])
    if len(paths) != 1:
        print(f"FAIL: ожидался один файл по шаблону {sys.argv[1]!r}, найдено: {paths}")
        return 1
    path = paths[0]
    variant = sys.argv[2]
    errors = []

    z = zipfile.ZipFile(path)
    names = set(z.namelist())

    def need(cond, msg):
        if not cond:
            errors.append(msg)

    # база CE склеилась с патчем
    need("mekanism/common/Mekanism.class" in names, "нет Mekanism.class")
    need(
        "mekanism/common/tile/TileEntityChemicalWasher.class" in names,
        "нет классов CE-базы (zipTree не сработал)",
    )
    # патченные нами классы присутствуют
    need(
        "com/gamerforea/mekanism/EventConfig.class" in names,
        "нет EventConfig.class (патч из src/ не попал в джар)",
    )

    # reobf: наши классы должны содержать SRG-имена
    func_count = 0
    for n in names:
        if n.startswith("mekanism/") and n.endswith(".class"):
            func_count += z.read(n).count(b"func_")
    need(func_count > 20, f"reobf не применился: func_-имён в наших классах всего {func_count}")

    # манифест не должен объявлять coremod: класса LoadingHook в CE нет,
    # иначе FML падает с ClassNotFoundException при старте (лог сервера)
    need("META-INF/MANIFEST.MF" in names, "в джаре нет META-INF/MANIFEST.MF")
    if "META-INF/MANIFEST.MF" in names:
        mf = z.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
        need(
            "FMLCorePlugin" not in mf,
            "манифест объявляет coremod (FMLCorePlugin), но класс "
            "mekanism.common.asm.LoadingHook в джаре отсутствует",
        )
        need(
            "LoadingHook" not in mf,
            "манифест ссылается на LoadingHook, которого нет в джаре",
        )

    mcmod = z.read("mcmod.info").decode("utf-8")
    mod_class = z.read("mekanism/common/Mekanism.class")
    stub_present = "com/gamerforea/eventhelper/fake/FakePlayerContainer.class" in names

    # версия обязана быть ровно 9.10.53: суб-моды CE (MekaSuit, Nuclear) объявляют
    # required-after:Mekanism@[9.10.53] — точный диапазон; суффикс вроде -patch1
    # даёт MissingModsException при старте клиента и сервера
    try:
        meta_version = json.loads(mcmod)[0].get("version")
    except Exception as exc:
        meta_version = None
        errors.append(f"mcmod.info не разобрался: {exc}")
    need(
        meta_version == "9.10.53",
        f"mcmod.info version={meta_version!r}, а суб-моды CE требуют Mekanism@[9.10.53] точно",
    )
    need(
        b"9.10.53-patch1" not in mod_class,
        "@Mod version содержит 9.10.53-patch1 — суб-моды CE требуют Mekanism@[9.10.53] точно",
    )

    if variant == "--client":
        need(stub_present, "нет заглушек EventHelper (src/stub) в клиентском джаре")
        need(
            '"dependencies": []' in mcmod or '"dependencies":[]' in mcmod,
            "mcmod.info клиентского джара всё ещё содержит зависимость EventHelper",
        )
        need(
            b"required-after:EventHelper;" not in mod_class,
            "@Mod dependencies клиентского джара всё ещё required-after:EventHelper",
        )
        need(
            b"after:EventHelper;" in mod_class,
            "@Mod dependencies клиентского джара: константа after:EventHelper не найдена",
        )
    else:
        need(not stub_present, "в серверном джаре присутствуют заглушки EventHelper")
        need('"EventHelper"' in mcmod, "в mcmod.info серверного джара нет зависимости EventHelper")
        need(
            b"required-after:EventHelper;" in mod_class,
            "@Mod dependencies серверного джара: required-after:EventHelper потерян",
        )
        need(
            b"after:EventHelper;" not in mod_class.replace(b"required-after:EventHelper;", b""),
            "у серверного джара обнаружена клиентская строка @Mod dependencies",
        )

    if errors:
        print(f"FAIL: {path} ({variant})")
        for e in errors:
            print("  -", e)
        return 1
    print(f"OK: {path} ({variant}), func_-имён: {func_count}")
    return 0

if __name__ == "__main__":
    sys.exit(main())
