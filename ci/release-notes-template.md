## Внесённые изменения

| # | Описание изменения | Коммит |
|---|---|---|
| 1 | База обновлена с Mekanism 9.1.1.1031 до Mekanism Community Edition 9.10.53 | [b483f75](https://github.com/Max-Haswell/Mekanism-Community-Edition/commit/b483f75) |
| 2 | Патч перенесён на CE: fill-фикс стаков контейнеров (FluidTank/DynamicTank), cantBreak вместо BreakEvent в цифровом шахтёре, профиль безопасности Robit с NBT-персистентностью, player-пламбинг LaserManager поверх CE-диссипации | [60585ab](https://github.com/Max-Haswell/Mekanism-Community-Edition/commit/60585ab) |
| 3 | Серверная блокировка shift-click/hotbar в контейнерах Factory/ChemicalWasher/FluidTank (раньше защита была только клиентской) и обход иерархии классов в ModUtils.getOpenedTile | [cb374e4](https://github.com/Max-Haswell/Mekanism-Community-Edition/commit/cb374e4) |
| 4 | Две версии сборки: клиентская не требует EventHelper (заглушки встроены в джар), серверная требует EventHelper; сборка и проверка обоих джаров в GitHub Actions | [39c6723](https://github.com/Max-Haswell/Mekanism-Community-Edition/commit/39c6723) |

## Зависимости

**Обязательные:**

| Компонент | Версия |
|---|---|
| Minecraft | 1.7.10 |
| Minecraft Forge | 10.13.4.1614-1.7.10 |
| EventHelper | {{EventHelper}} — только для серверной сборки; клиентская сборка не требует EventHelper |

**Опциональные** (мод загрузится и без них; версии — те, под которые собран и проверен мод):

| Мод | Версия |
|---|---|
| ForgeMultipart | {{ForgeMultipart}} |
| BuildCraft (+ BuildCraft API) | {{BuildCraft}} |
| IndustrialCraft 2 (experimental) | 2.2.825-experimental |
| CoFHCore (RF-энергия) | 1.7.10-3.1.4-329 |
| Galacticraft (GTNH; включает API MicdoodleCore) | {{Galacticraft}} |
| ComputerCraft | версия не ограничена (интеграция через API) |
| MineTweaker 3 | версия не ограничена (интеграция через API) |
| Et Futurum | версия не ограничена (интеграция через API) |

**Интеграции при наличии модов:**

| Мод | Версия |
|---|---|
| Applied Energistics 2 | {{appliedenergistics2}} |
| MineFactoryReloaded | 1.7.10-2.8.1-174 |
| NotEnoughItems | 1.7.10-1.0.3.74 |
| CodeChickenCore (включает CodeChickenLib) | {{CodeChickenCore}} |
| Inventory Tweaks | 1.59-152 |
| WorldGuard / GriefPrevention | через EventHelper {{EventHelper}} |

## Установка

1. Установите Minecraft 1.7.10 и совместимый Forge (сборка использует Forge 10.13.4.1614).
2. На клиент поместите `Mekanism.Community.Edition-v1-client.jar` в папку `mods`.
3. На сервер поместите `Mekanism.Community.Edition-v1-server.jar` в папку `mods` вместо клиентского JAR.
4. Установите на сервер [EventHelper](https://github.com/Max-Haswell/EventHelper) версии {{EventHelper}}. Клиентская сборка не требует EventHelper.
5. Удалите предыдущие версии Mekanism на клиенте и сервере, если они есть.
