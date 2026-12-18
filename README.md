# Mekanism 1.7.10 — серверный патч (9.1.1.1031-patch1)

Патч-оверлей поверх официального **Mekanism 1.7.10 v9.1.1 (build 1031)** для серверов:
содержит только изменённые классы, которые при сборке **перезаписывают** соответствующие
классы официального `Mekanism-1.7.10-9.1.1.1031.jar` (см. задачу `jar` в `build.gradle`).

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
  `TileEntityFactory`, `EntityRobit`), привязка personal chest к UID стака, ограничение
  `maxStackSize` при вставке (`InventoryUtils`).
* **Серверная блокировка shift-click/hotbar-переключений** в GUI Фабрики, Химического
  стирального аппарата и Жидкостного резервуара (`slotClick` mode 1/2) — теперь это не
  только клиентская заглушка, модифицированный клиент её обойти не может.
* **Числовые и NPE-гарды**: `EnergyNetwork`, `PartUniversalCable`, `UpdateProtocol`,
  `ChargeUtils`.
* **Конфиг EventHelper** (`config/Mekanism.cfg`): чёрные списки цифрового шахтёра и
  формульного сборщика, отключение GUI ремонта робита, `paranoidNetwork`.
* **Восстановлена Metallurgy-интеграция** (рецепты обогащения/дробления/комбинера для руд
  Metallurgy) — в исходниках патча она была потеряна; реализована через reflection, т.к.
  dev-джара MetallurgyCore в `lib/` нет. Работает только при установленном MetallurgyCore.

## Полный список зависимостей

### Обязательные для запуска (рантайм)

| Завершение | Версия | Примечание |
|---|---|---|
| Minecraft | 1.7.10 | |
| Minecraft Forge | 10.13.4.1614-1.7.10 | |
| Java (JDK/JRE) | 8 | 1.7.10-стек не работает на JDK 9+ |
| **EventHelper** | 1.7.10-1.11 | **Обязательно**, отдельным модом — в джар патча не входит; без него мод не загрузится (`required-after:EventHelper`) |
| Mekanism (патч) | 9.1.1.1031-patch1 | этот проект; содержит все классы официального Mekanism 9.1.1.1031 |

### Зависимости для сборки (`lib/`, flatDir)

| Джар | Назначение |
|---|---|
| `Mekanism-1.7.10-9.1.1.1031.jar` | официальный релиз — вливается в итоговый jar (zipTree) |
| `Mekanism-1.7.10-9.1.1.1031-dev.jar` (+ `-dev-sources.jar`) | компиляция против API/классов Mekanism |
| `MekanismGenerators-1.7.10-9.1.1.1031-dev.jar` | компиляция (компаньон-мод) |
| `MekanismTools-1.7.10-9.1.1.1031-dev.jar` | компиляция (компаньон-мод) |
| `EventHelper-1.7.10-1.11-dev.jar` (+ sources) | API патча (fake-игроки, конфиги, проверки событий) |
| `CodeChickenLib-1.7.10-1.1.3.140-dev.jar` | интеграция CodeChicken |
| `CodeChickenCore-1.7.10-1.0.4.29-dev.jar` | интеграция CodeChicken |
| `NotEnoughItems-1.7.10-1.0.3.74-dev.jar` | интеграция NEI |
| `ForgeMultipart-1.7.10-1.2.0.347-dev.jar` | микрочастицы (кабели) |
| `CoFHCore-[1.7.10]3.1.4-329-dev.jar` | RF-энергия (CoFH API) |
| `EJML-core-0.26.jar` | математика (Induction Matrix) |
| `industrialcraft-2-2.2.825-experimental-dev.jar` | интеграция IC2 (EU) |
| `appliedenergistics2-rv3-beta-6-dev.jar` | интеграция AE2 |
| `MineFactoryReloaded-[1.7.10]2.8.1-174-dev.jar` | интеграция MFR |
| `buildcraft-7.1.18-dev.jar` | интеграция BuildCraft |
| `MicdoodleCore-1.7-3.0.12.462-dev.jar` | Galacticraft API (`IEntityBreathable` для робита) |
| `InventoryTweaks-1.59-152-dev.jar` | интеграция Inventory Tweaks |

Также для сборки нужны: **JDK 8**, Gradle 2.0 (wrapper `./gradlew`), доступ к
`https://maven.minecraftforge.net` (ForgeGradle 1.2-SNAPSHOT) и `https://repo1.maven.org/maven2/`.

> Прежняя зависимость `GalacticraftCore-1.7-3.0.12.462-dev` из `lib/` отсутствовала и была
> удалена: нужный API (`micdoodle8.mods.galacticraft.api.entity.IEntityBreathable`) входит
> в MicdoodleCore.

### Опциональные интеграции (работают при наличии мода на сервере)

| Мод | Что даёт |
|---|---|
| IndustrialCraft 2 (experimental) | EU-энергия, `IMetaDelegate` для Port'а индукции |
| CoFH/Thermal Expansion (RF) | RF-энергия |
| Applied Energistics 2 | P2P-каналы, газы |
| MineFactoryReloaded | совместимость машин |
| BuildCraft (+ API) | трубопроводы, пилы |
| ComputerCraft | API компьютеров |
| Galacticraft (+ MicdoodleCore) | робит может дышать в космосе |
| Metallurgy (+ MetallurgyCore) | рецепты обогащения/дробления/комбинера для руд Metallurgy |
| CodeChickenLib / NotEnoughItems | JEI-подобный просмотр рецептов (1.7.10 — NEI) |
| Inventory Tweaks | сортировка инвентаря |
| ForgeMultipart / CodeChickenLib | мультичастицы (Universal Cable) |
| WorldGuard / GriefPrevention | защита регионов — через EventHelper |
| MekanismGenerators, MekanismTools | официальные компаньоны (отдельные джары) |

## Сборка

```bash
./gradlew jar        # требуется JDK 8
# результат: build/libs/Mekanism-1.7.10-9.1.1.1031-patch1.jar
```

Итоговый jar содержит все классы и ресурсы официального релиза, перезаписанные классами
из `src/`, плюс `mcmod.info` с версией `9.1.1.1031-patch1` — так сервер легко отличает
патч от официального мода.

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
* Исходники патча — переопределения классов официального 9.1.1.1031; Metallurgy-блок
  восстановлен через reflection (см. выше).
