# Mekanism 1.7.10 — серверный патч поверх Community Edition (9.10.53-patch1)

Патч-оверлей поверх **Mekanism Community Edition 1.7.10 v9.10.53** для серверов:
содержит только изменённые классы, которые при сборке **перезаписывают** соответствующие
классы `Mekanism.Community.Edition-v9.10.53-ALL.jar` (см. задачу `jar` в `build.gradle`).

Авторы патчей: **gamerforea** (основной, маркеры `TODO gamerforEA`, библиотека EventHelper),
**Pa4ok**, **radioegor146**.

## Что патчит

* **Анти-эксплойты сетевых пакетов** (`paranoidNetwork=true` по умолчанию):
  `PacketTileEntity`, `PacketSimpleGui`, `PacketDigitalMinerGui` — пакеты GUI действий
  принимаются только если у игрока реально открыт нужный тайл; `PacketRobit` — только для
  открытого робота; `PacketPersonalChest` — удалённое открытие сундука отключено;
  `PacketJetpackData` — сервер валидирует состояние джетпака.
* **Защита регионов через EventHelper**: у каждого тайла есть `fake`-игрок с профилем
  владельца (сохраняется в NBT), лазер/огнемёт/робот/цифровой шахтёр/пленишер проверяют
  `cantBreak`/`cantDamage` — машины не обходят приватки (WorldGuard/GriefPrevention).
* **Анти-дюп**: фикс заполнения жидкостных контейнеров из стака (`TileEntityFluidTank`,
  `TileEntityDynamicTank`), запрет смешивания стаков с разным NBT (`StackSearcher`,
  `EntityRobit`), привязка personal chest к UID стака, ограничение
  `maxStackSize` при вставке (`InventoryUtils`). NBT-сортировка в `TileEntityFactory`
  уже входит в сам Community Edition.
* **Серверная блокировка shift-click/hotbar-переключений** в GUI Фабрики, Химического
  стирального аппарата и Жидкостного резервуара (`slotClick` mode 1/2) — теперь это не
  только клиентская заглушка, модифицированный клиент её обойти не может.
* **Числовые и NPE-гарды**: `EnergyNetwork`, `PartUniversalCable`, `UpdateProtocol`
  (в `ChargeUtils` аналогичные условия уже есть в CE).
* **Конфиг EventHelper** (`config/Mekanism.cfg`): чёрные списки цифрового шахтёра и
  формульного сборщика, отключение GUI ремонта робита, `paranoidNetwork`.
* **База — Mekanism Community Edition 9.10.53**: голосовой сервер и Metallurgy-хуки
  в CE отсутствуют — соответствующие правки из патча исключены; собственные
  анти-дюп-фиксы CE (personal chest, стиральная машина, фабрика, сортировка стеков)
  сохранены и не откатываются.

## Полный список зависимостей

### Обязательные для запуска (рантайм)

| Завершение | Версия | Примечание |
|---|---|---|
| Minecraft | 1.7.10 | |
| Minecraft Forge | 10.13.4.1614-1.7.10 | |
| Java (JDK/JRE) | 8 | 1.7.10-стек не работает на JDK 9+ |
| **EventHelper** | см. `lib/deps.json` (релизы [Max-Haswell/EventHelper](https://github.com/Max-Haswell/EventHelper)) | **Обязательно**, отдельным модом — в джар патча не входит; без него мод не загрузится (`required-after:EventHelper`) |
| Mekanism (патч) | 9.10.53 | этот проект; содержит все классы Mekanism Community Edition 9.10.53. Суффиксы в версии запрещены: суб-моды CE требуют `Mekanism@[9.10.53]` точно |

### Зависимости для сборки (`lib/`, flatDir)

| Джар | Назначение |
|---|---|
| `Mekanism.Community.Edition-v9.10.53-ALL.jar` | релиз Mekanism Community Edition — вливается в итоговый jar (zipTree) |
| `Mekanism.Community.Edition-v9.10.53-DEV.jar` | компиляция против классов CE (внутри — встроенные исходники CE для IDE) |
| `EventHelper-v1.13.12-dev.jar` | API патча (fake-игроки, конфиги, проверки событий) |
| `CodeChickenCore-1.5.3-dev.jar` | интеграция CodeChicken (GTNH); **включает CodeChickenLib** |
| `NotEnoughItems-2.9.35-GTNH-dev.jar` | интеграция NEI (GTNH) |
| `ForgeMultipart-2.0.1-dev.jar` | микрочастицы (кабели); GTNH |
| `CoFHCore-v3.1.4-330-server.jar` | RF-энергия (CoFH API); форк [Max-Haswell/Thermal-Mods](https://github.com/Max-Haswell/Thermal-Mods) |
| `EJML-core-0.26.jar` | математика (Induction Matrix) |
| `Industrial.Craft.2-v2.2.945-dev.jar` | интеграция IC2 (EU); форк [Max-Haswell/Industrial-Craft-2](https://github.com/Max-Haswell/Industrial-Craft-2) |
| `appliedenergistics2-rv3-beta-1108-GTNH-dev.jar` | интеграция AE2; GTNH |
| `MineFactoryReloaded-[1.7.10]2.8.1-174-dev.jar` | интеграция MFR |
| `buildcraft-7.2.2-dev.jar` | интеграция BuildCraft; GTNH |
| `Galacticraft-3.5.7-GTNH-dev.jar` | API Galacticraft (`IEntityBreathable` для робита); GTNH, **включает MicdoodleCore API** |
| `InventoryTweaks-1.59-152-dev.jar` | интеграция Inventory Tweaks |

Девять зависимостей синхронизирует `python3 ci/update_deps.py` (нужен
авторизованный `gh`): EventHelper, Applied Energistics 2, CodeChickenCore,
ForgeMultipart, BuildCraft, Galacticraft, CoFHCore (форк Max-Haswell/Thermal-Mods),
NotEnoughItems (GTNH) и IndustrialCraft 2 (форк Max-Haswell/Industrial-Craft-2).
Недостающие джары скачиваются за версии из `lib/deps.json`, имя файла всегда
содержит версию (например `buildcraft-7.2.2-dev.jar`). CI выполняет эту
команду перед каждой сборкой и всегда запускает `--check-latest` — перед
сборкой проверяются последние версии перечисленных модов, при наличии
обновлений они скачиваются (старый файл удаляется, версия в `build.gradle` и
`deps.json` обновляются) и попадают в релиз. Каждая успешная сборка
автоматически публикует новый релиз: номер увеличивается на один относительно
последнего (`v1`, `v2`, …), ассеты — `Mekanism.Community.Edition-vN-{client,server}.jar`.
После успешной сборки CI коммитит
изменённые джары, `deps.json` и `build.gradle` обратно, чтобы репозиторий
всегда содержал актуальные зависимости.

Также для сборки нужны: **JDK 8**, Gradle 4.4.1+ (в wrapper'е — Gradle 5.6.4), доступ к
`https://maven.minecraftforge.net` и `https://repo1.maven.org/maven2/` (используется форк
ForgeGradle 1.2 — `com.anatawa12.forge:ForgeGradle`; официальный `1.2-SNAPSHOT` больше
не скачивается).

> `MicdoodleCore` и `CodeChickenLib` удалены из `lib/`: API MicdoodleCore
> (`IEntityBreathable` и др.) входит в джар Galacticraft GTNH, а CodeChickenLib —
> в джар CodeChickenCore GTNH (проверяется при скачивании, см. `require` в
> `lib/deps.json`).

> При обновлении на Community Edition все джары Mekanism 9.1.1.1031 удалены из `lib/`
> (релизный, dev, dev-sources, Generators/Tools): их классы полностью заменены парой
> `ALL` + `DEV` от CE 9.10.53.

### Опциональные интеграции (работают при наличии мода на сервере)

| Мод | Что даёт |
|---|---|
| IndustrialCraft 2 (experimental) | EU-энергия, `IMetaDelegate` для Port'а индукции |
| CoFH/Thermal Expansion (RF) | RF-энергия |
| Applied Energistics 2 | P2P-каналы, газы |
| MineFactoryReloaded | совместимость машин |
| BuildCraft (+ API) | трубопроводы, пилы |
| ComputerCraft | API компьютеров |
| Galacticraft (GTNH) | робит может дышать в космосе |
| CodeChickenCore (+ встроенный CodeChickenLib) / NotEnoughItems | JEI-подобный просмотр рецептов (1.7.10 — NEI) |
| Inventory Tweaks | сортировка инвентаря |
| ForgeMultipart / CodeChickenLib (входит в CodeChickenCore) | мультичастицы (Universal Cable) |
| WorldGuard / GriefPrevention | защита регионов — через EventHelper |
| MekanismGenerators, MekanismTools | входят в состав CE ALL — отдельные джары не нужны |

## Сборка

Собираются **две версии мода** (одинаковые классы, разные требования к EventHelper):

```bash
# серверная — ТРЕБУЕТ EventHelper (на ней работают все фиксы):
./gradlew build
# результат: build/libs/Mekanism-1.7.10-9.10.53-patch1-server.jar

# клиентская — EventHelper НЕ требуется (заглушки, проверки отключены):
./gradlew build -Pclient
# результат: build/libs/Mekanism-1.7.10-9.10.53-patch1-client.jar
```

Требуется JDK 8. Между вариантами без `clean` можно не чистить — имена файлов
разные, каждый джар собирается заново.

Клиентская версия отличается от серверной только метаданными и встроенными
заглушками `com.gamerforea.eventhelper.*`: `mcmod.info` без зависимости
EventHelper, `@Mod(dependencies)` переведён в `after:EventHelper`. На клиенте
отключены проверки защиты регионов (`cantBreak`/`cantDamage` = false) и чёрные
списки пусты — серверная логика всё равно выполняется на сервере, где стоит
настоящий EventHelper. **Не устанавливайте настоящий EventHelper вместе с
клиентской версией** (дублирование классов `com.gamerforea.eventhelper.*`).

Итоговый jar содержит все классы и ресурсы Mekanism Community Edition 9.10.53,
перезаписанные классами из `src/`, плюс `mcmod.info` с версией `9.10.53` —
суффиксы вроде `-patch1` нельзя: суб-моды CE (MekaSuit, Nuclear) объявляют
`required-after:Mekanism@[9.10.53]` точно, и FML падает с MissingModsException.
Патч отличается по описанию в `mcmod.info` и имени файла релиза.

## Конфигурация патча (`config/Mekanism.cfg`, категория EventHelper)

* `blacklists.digitalMiner` — чёрный список блоков цифрового шахтёра
* `blacklists.formulaicAssemblicator` — чёрный список формульного сборщика
* `other.robitRepairGui` — включить GUI наковальни робита (по умолчанию включён)
* `other.paranoidNetwork` — расширенные проверки сетевых пакетов (по умолчанию включён;
  выключение возвращает исходное, уязвимое поведение)

## Ограничения

* В GUI Фабрики/Стирального аппарата/Резервуара shift-click, Q и hotbar-клавиши отключены
  намеренно (анти-дюп) — это поведение, а не регрессия.
* Маркеры `TODO gamerforEA` отмечают все правки патча — их нужно переносить при обновлении
  базовой версии Mekanism.
* Исходники патча — переопределения классов Mekanism Community Edition 9.10.53
  (голосовой сервер и Metallurgy-интеграция в CE отсутствуют — эти правки исключены);
  маркеры `TODO gamerforEA` отмечают все перенесённые блоки.
