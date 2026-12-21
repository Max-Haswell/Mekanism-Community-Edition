#!/usr/bin/env python3
"""Проверка релизного джара Mekanism-патча.

Использование: verify_jar.py <путь-к-джару> --client|--server

Проверяет:
  * в джаре есть все классы CE-базы (zipTree сработал) и патченные классы из src/;
  * reobf применился (по нашим классам распределены SRG-имена func_*/field_*);
  * манифест объявляет coremod (FMLCorePlugin: mekanism.common.asm.LoadingHook),
    и классы LoadingHook/ApiForceTransformer в джаре есть: трансформер отдаёт
    mekanism.api.* из нашего jar (NuclearCraft врезает старую копию API без
    METHANE_BURN_TIME → NoSuchFieldError в CommonProxy);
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

    # coremod обязателен: ApiForceTransformer заставляет mekanism.api.* грузиться
    # из нашего jar (NuclearCraft врезает старую копию API без METHANE_BURN_TIME →
    # NoSuchFieldError в CommonProxy). Манифест обязан объявлять класс, иначе FML
    # его не загрузит, а классы обязаны быть в джаре, иначе будет ClassNotFound.
    need("META-INF/MANIFEST.MF" in names, "в джаре нет META-INF/MANIFEST.MF")
    if "META-INF/MANIFEST.MF" in names:
        mf = z.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
        need(
            "FMLCorePlugin: mekanism.common.asm.LoadingHook" in mf,
            "манифест не объявляет FMLCorePlugin: mekanism.common.asm.LoadingHook",
        )
        need(
            "FMLCorePluginContainsFMLMod" in mf,
            "в манифесте нет FMLCorePluginContainsFMLMod — FML не найдёт @Mod-классы "
            "в jar, объявляющем coremod, и мод не загрузится",
        )
    need(
        "mekanism/common/asm/LoadingHook.class" in names,
        "нет mekanism/common/asm/LoadingHook.class (манифест ссылается на отсутствующий класс)",
    )
    need(
        "mekanism/common/asm/ApiForceTransformer.class" in names,
        "нет mekanism/common/asm/ApiForceTransformer.class",
    )
    need(
        "mekanism/api/MekanismConfig$general.class" in names,
        "нет mekanism/api/MekanismConfig$general.class (zipTree не скопировал API)",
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
        # каждая заглушка обязана быть в джаре: отсутствующую классу заменит
        # чужая копия EventHelper без конструктора по умолчанию (NoSuchMethodError)
        import pathlib
        stub_src = pathlib.Path(__file__).resolve().parent.parent / "src" / "stub" / "java"
        missing_stubs = [
            str(java.relative_to(stub_src)).replace(".java", ".class")
            for java in sorted(stub_src.rglob("*.java"))
            if str(java.relative_to(stub_src)).replace(".java", ".class") not in names
        ]
        need(
            not missing_stubs,
            f"в клиентском джаре отсутствуют заглушки: {missing_stubs}",
        )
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
