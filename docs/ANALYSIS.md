# Анализ: Mekanism Community Edition (Mek:CE) 1.7.10

| | |
|---|---|
| **Дата** | 2026-12-30 |
| **Объект** | чекаут `Max-Haswell/Mekanism-Community-Edition` (`origin`), коммит `78ad7b9` — это ровно голова `Thorfusion/Mekanism-Community-Edition@1.7.10` (проверено через `gh api`) |
| **Метод** | статический анализ исходников (tree-sitter-java, grep, чтение кода) + GitHub API (релизы, issues, PR, CI-запуски, ветка `release/9.10.54`, исходник FML 1.7.10) |
| **Чего нет** | сборки и запуска тестов (в песочнице нет JDK), динамической проверки находок, git-истории (клон shallow, один коммит) |

> **Публичная версия отчёта.** Из неё исключены подробности находок безопасности S1–S4: описания, оценки серьёзности, места в коде и таблица проверок по обработчикам. Они не раскрываются до исправления; полная версия хранится у владельца репозитория вне git. Остальное содержание сохранено, из соседних разделов убраны только пункты, которые пересказывают исключённые находки.

Условные обозначения: **[подтверждено]** — прочитано в коде, указан `файл:строка`; **[оценка]** — мой вывод или оценка трудозатрат. Размеры работ: S < 1 дня, M 1–3 дня, L > 3 дней.

---

## 1. Резюме

Mek:CE 1.7.10 — живой, активно развивающийся форк Mekanism: версия 9.10.53, релизы выходят нерегулярными пачками (в 2026 году — февраль, март, сентябрь, декабрь), в `release/9.10.54` уже лежит ещё 48 коммитов. Модульная архитектура и релизная автоматизация сделаны зрелее, чем у большинства модов 1.7.10. Новые модули (Ultimate, Nuclear, MekaSuit) написаны заметно чище унаследованного Core.

**Главные риски:**

1. **Безопасность серверной стороны (S1–S4).** Подробности в публичную версию не включены (см. примечание выше).
2. **Тесты не запускаются в CI.** Есть 2 файла и 6 тестов на ~186 тыс. SLOC. `fullBuild` не зависит от `test`, а `.gitignore` молча отбрасывает новые тесты.
3. **Технический долг в Core.** Один метод на 1001 строку (`Mekanism.addRecipes`, CC 111), метод с CC 146 (`CTM.getTexture`), 824 статических изменяемых поля. Ещё 73 пустых `catch` и 56 `printStackTrace`, почти все — в Core и DefenseTech.
4. **Документация, метаданные и локализации отстают.** `docs/Development.md` описывает Gradle 1.12 и три модуля. `Mekanism.txt` указывает 9.10.47 при текущей 9.10.53. Русский DefenseTech переведён на 48 %, а Ultimate, Nuclear и MekaSuit существуют только на en_US.
5. **Юридическая неоднозначность.** Лицензия слоистая (MIT, «all rights reserved» для DefenseTech, Commons Clause + EUPL). Артефакт DefenseTech при этом публикуется как обычный релиз. Репозиторий назван «open-source», хотя Commons Clause не соответствует определению OSI. Это не юридическое заключение, а пункт, который стоит проверить.

**Приоритеты** (без пунктов по безопасности сервера; подробности в разделе 10):

| # | Что | Размер |
|---|---|---|
| 1 | `test` в CI и релизный workflow, исправить правило `/src/test/` в `.gitignore` | S |
| 2 | Убрать чтение мира из фонового потока Digital Miner (по образцу `ThreadExplosion.advance()`) | M |
| 3 | Таймауты и асинхронность для загрузки плащей (DevCapes); UTF-8 в строках пакетов | S |
| 4 | Обновить `docs/Development.md` и `Mekanism.txt`, закрыть пробелы переводов, вынести `libs/` в зависимости | S–M |

---

## 2. Профиль проекта

| Параметр | Значение |
|---|---|
| Версия / платформа | анализировался код upstream 9.10.53 (во внутренней версии форка после анализа указано `1.0.0`, релиз `v1`), Minecraft 1.7.10, Forge 10.13.4.1614 |
| Сборка | Gradle 9.3.1 + RetroFuturaGradle 2.0.4, JDK 25 + Java 8 toolchain, `./gradlew fullBuild` → `output/` |
| Модули | **стабильные:** Core, Generators, Tools. **бета:** DefenseTech (только 1.7.10), Ultimate, Nuclear, MekaSuit. Плюс артефакты ALL, API, DEV, MDK |
| Размер | 3 250 файлов в git (3 202 в `src`); 1 386 Java-файлов, 223,7 тыс. строк, из них 186,3 тыс. SLOC без пустых и комментариев; 1 716 типов, 12 133 методов; 1 579 PNG |
| Ресурсы (МБ = 10⁶ байт) | `.ogg` 13,8 (85 файлов), `.png` 4,9, `.blend` 2,6 (4 файла; в jar не попадают, `build.gradle:154`), `.lang` 0,7 (26 файлов); `libs/` ≈ 19,4 |
| Активность (upstream) | 69 опубликованных релизов с 2020-08, выходят нерегулярными пачками. В 2026 году: февраль (2), март (2), сентябрь (5, с 09-16 по 09-26), декабрь (4, 12-10…12-11); между 09-26 и 12-10 почти 11 недель без релизов. На 1.7.10 последний релиз — 9.10.53. Всплеск коммитов 12-13…12-19 целиком лежит в `release/9.10.54` |
| Вклад | 18 из 20 последних слитых PR — от одного автора (`maggi373`). Bus factor ≈ 1–2 |
| Задачи (upstream) | 19 открытых issues, 1 открытый PR (#296, переводы). Самый старый issue — #31 (2022-09). Среди открытых: #144 (индукционная матрица «создаёт энергию из воздуха»), #267 (dupe), #200 (генератор теряет содержимое при смене режима редстоуна) |

В чекауте нет работ из `release/9.10.54`, это 48 коммитов и 242 файла. Среди них:
- hardening DefenseTech (проверка кликов designator на сервере, `2dabe71`);
- ограничение передач в сетях жидкостей и газов (`f221d7c`: `GasNetwork`, `FluidNetwork`, `DynamicFluidTank`, `TileEntityFluidTank`, `TileEntityFluidicPlenisher`; к сетевым пакетам не относится);
- новые API-модули;
- поддержка Angelica и NEI.

Дифф `release/9.10.54` просмотрен выборочно (по списку изменённых файлов), это не построчное ревью.

---

## 3. Архитектура

### 3.1. Зависимости модулей (скан импортов и FQN вне комментариев)

| Модуль | Зависит от | Характер связи |
|---|---|---|
| Core | — | — |
| Generators | Core | жёсткая: 543 строки в 70 файлах |
| Tools | Core | жёсткая: 25 строк в 8 файлах |
| Ultimate | Core | жёсткая: 381 строка в 57 файлах |
| Nuclear | Core, Ultimate, Generators | жёсткая. Core: 247 в 35, Ultimate: 51 в 11. Generators — всего две ссылки на `GeneratorsBlocks` (`MekanismNuclear.java:37`, `FissionReactorComponent.java:3`). MekaSuit — одна строка в рефлексивном мосте |
| MekaSuit | Core, Ultimate; Generators — опционально | Core: 105 в 31, Ultimate: 15 в 10. Generators — одна ссылка (`MekaSuitGeneratorsIntegration.java:11`), вызовы закрыты `Loader.isModLoaded("MekanismGenerators")` (`MekanismMekaSuit.java:83-86, 120-124`) |
| DefenseTech | Core; Nuclear — только мягко | Core: 223 в 105. Nuclear — 6 строк в 2 файлах (`DefenseTech.java:17`, `BlastRot.java:7`), см. ниже |

Числа — количество строк с обращением к пакетам другого модуля и число файлов.

**[подтверждено]** Ни один стабильный модуль не ссылается на бета-модуль. Границы продуманы:

- **MekaSuit → Generators** изолирована в отдельном классе `MekaSuitGeneratorsIntegration`. Его javadoc прямо говорит, зачем: чтобы стабильный Generators ничего не знал о бэкпорте.
- **Nuclear → MekaSuit** — рефлексивный мост `MekaSuitRadiationBridge` с `Loader.isModLoaded("mekanismmekasuit")` и перехватом `ReflectiveOperationException`.
- **DefenseTech → Nuclear:** `MekanismNuclear.MODID` — константа времени компиляции, поэтому класс в рантайме не грузится. Блоки берутся через `GameRegistry.findBlock` с запасным вариантом при `null` (`DefenseTech.java:287-288, 322, 340`). Fallout-логика закрыта `Loader.isModLoaded` и `@Optional.Method` (`BlastRot.java`, `doPostExplode` / `releaseFallout`). Вывод: **Nuclear для DefenseTech опционален в рантайме**, как и заявлено в `etc/defense/mcmod.info`.

Метаданные согласованы между `@Mod(dependencies)`, `etc/*/mcmod.info` и связями на Modrinth/CurseForge в `maven.yml` (Nuclear требует Core, Ultimate и Generators; MekaSuit требует Core и Ultimate, Generators опционален). Нюанс: Nuclear и MekaSuit требуют **точное** совпадение версии Core (`Mekanism@[GRADLE_MODVERSION]`), остальные модули — любую. Для бета-модулей это осознанная жёсткость, но она означает lock-step обновлений.

### 3.2. Аномалии

- **Каталог ≠ пакет в DefenseTech.** Все 247 файлов в `mekanism/defense/{common,client,api}` объявляют `package defense.*`. Остальные 1 139 файлов соответствуют каталогам. Компилятору это не мешает, но ломает соглашения IDE, рефакторинг и ожидания контрибьюторов. От этого же зависят `apiJar` (`include 'defense/api/**'`) и скрипт валидации.
- **Вшитый сторонний код:** `cofh/api` (21 файл, ~1,0 тыс. строк) и `com/jadarstudios` (DevCapes, 13 файлов, ~0,9 тыс.) компилируются в Core. Риск конфликтов классов с другими модами и вопрос лицензий — **[не проверено]**.
- **Core-монолит.** `mekanism.common` — 423 файла, 65,5 тыс. SLOC (из них `tile` 21,6 тыс., `item` 6,0 тыс.). Диспетчеризация GUI — огромные `switch` (`ClientProxy.getClientGui` CC 64, `CommonProxy.getServerGui` CC 63).
- **Устаревший код проверки обновлений.** `MekanismUtils.getHTML` не вызывается ниоткуда, `Mekanism.txt` не читается кодом (только фильтры путей в `gradle.yml`).

---

## 4. Безопасность и надёжность

> Все находки получены чтением кода и **динамически не воспроизводились**.
>
> **S1–S4 исключены из публичной версии.** Описания, серьёзность и места в коде не раскрываются до исправления. Нумерация сохранена, чтобы идентификаторы S5–S8 остались прежними.

### 4.1. Таблица находок

| ID | Серьёзность | Суть |
|---|---|---|
| S1–S4 | — | исключены из публичной версии |
| S5 | Низкая / средняя | Digital Miner читает мир из фонового потока (`ThreadMinerSearch`) |
| S6 | Средняя | `writeString` / `readString` без кодировки; `writeNBT` глотает исключения |
| S7 | Низкая / средняя | DevCapes: синхронный HTTP без таймаутов при старте клиента |
| S8 | Низкая | Мелкие баги и запахи (см. ниже) |

### 4.2. Подробности

**S5. Фоновый поток Digital Miner.**
- `ThreadMinerSearch extends Thread` (`mekanism/common/content/miner/ThreadMinerSearch.java:18`) в `run()` (`:37-135`) читает блоки и тайлы мира (`getTileEntity` `:74`, `getBlock` `:81`, `getBlockMetadata` `:82`, `isAirBlock` и `getBlockHardness` `:89`) и вызывает `MekanismUtils.saveChunk` (`:134`) не из потока сервера. Внутренний `catch(Exception e) {}` (`:128`) гасит любые сбои. Поток создаётся в `TileEntityDigitalMiner` (`:75, 637`).
- Чтение мира вне основного потока небезопасно из-за гонок с обновлением чанков. Типичные симптомы — редкие `ConcurrentModificationException` и неверные результаты поиска. **[оценка]**
- DefenseTech уже переведён на тик сервера: `ThreadExplosion.advance()` (`ThreadExplosion.java:35-36`) — комментарий в коде: «Advance on the server tick thread so modded block callbacks can safely read the world». Это готовый образец для переноса.

**Проверено и снято.** Гипотеза «обработчики сетевых сообщений выполняются в сетевом потоке и поэтому требуют переноса в основной поток, как в 1.12.2» для 1.7.10 **не подтверждается**. `FMLProxyPacket.processPacket` вызывает `onMessage` синхронно через `EmbeddedChannel` (MinecraftForge@1.7.10, `fml/.../FMLProxyPacket.java:68-77`) и не переопределяет `hasPriority` (проверено по исходнику). Дальше действует поведение ванильного `NetworkManager` 1.7.10: обычные пакеты кладутся в очередь, которую разбирает тик сервера **[по знанию движка: ванильные исходники в этой среде недоступны, а сервер и клиент не запускались]**. Отсутствие переноса задач в 1.7.10-ветке поэтому не дефект.

**S6. Кодировка и целостность потока.**
- `PacketHandler.java:225-234` пишет и читает строки через `getBytes()` и `new String(bytes)` без указания кодировки, то есть в кодировке платформы JVM.
- Названия частот, имена Робитов и строки фильтров на кириллице могут искажаться, если у клиента и сервера разные кодировки по умолчанию (например, Windows cp1251 и Linux с локалью POSIX). Для ASCII UTF-8 побайтово идентичен, так что переход на UTF-8 безопасен для текущих сообщений. Новые MekaSuit-пакеты уже используют `ByteBufUtils.readUTF8String`.
- `writeNBT` (`:275-283`) проглатывает исключение и ничего не пишет, поэтому поток рассинхронизируется. `readNBT` при ошибке возвращает `null`; размер NBT при чтении ограничен 2 МБ (`NBTSizeTracker(2097152L)`, `:291`), и это правильно.

**S7. DevCapes.**
- Цепочка вызовов: `Mekanism.init` (`Mekanism.java:1470`) → `ClientProxy.Cape()` (`:471-480`) → `DevCapes.registerConfig(URL)` (`DevCapes.java:130-151`) → `getStreamForURL` (`:46-58`). Загружается `https://raw.githubusercontent.com/maggi373/files/main/capes/cape.json` (`ClientProxy.java:475`).
- Вызов синхронный, в основном потоке клиента: `connect()` и `getInputStream()` без таймаутов. В пакете `com/jadarstudios` нет ни `setConnectTimeout`, ни `setReadTimeout`, ни собственных потоков (картинки плащей позже грузит штатный `ThreadDownloadImageData`).
- Если хост недоступен или тихо отбрасывает пакеты, старт клиента может зависнуть до системного тайм-аута TCP. Отключить загрузку конфигом нельзя, найдено только условие `!isThorfusionLoaded`.
- Конфигурация плащей лежит в личном репозитории: его владелец контролирует и список, и URL изображений, к которым обращается клиент.

**S8. Мелочи.**
- `SecurityUtils.java:23` разыменовывает `stack.getItem()` раньше проверки `stack == null` в `:30` — скрытый NPE. Вызывающих с `null` я не нашёл.
- `ClientPlayerTracker.java:15-17` вызывает `Set<String>.remove(EntityPlayer)`. Метод принимает `Object`, компилируется и ничего не удаляет. На сервере аналогичный код использует имя игрока и корректен.
- Статистика: 56 `printStackTrace`, 32 `System.out/err`, 73 пустых `catch` без комментария, 150 `catch (Exception)`, 13 `catch (Throwable)`.

### 4.3. Что сделано правильно

Новые модули показывают целевой паттерн серверной валидации:
- `ultimate/.../PacketDimensionalStabilizer.java:47-66`: открытый контейнер нужного типа (`:51-53`) → `canInteractWith` → `SecurityUtils.canAccess` (`:60`) → действие.
- `mekasuit/.../PacketModificationStationAction.java:100-116`: то же (контейнер, `canInteractWith`, `canAccess`). Индекс действия разбирается безопасно (`byIndex` с запасным значением, `:81-86`), `ResourceLocation` — в `try/catch` (`:49-56`), строки идут через `ByteBufUtils.readUTF8String`. Ограничение поля `value` 64 символами стоит на стороне отправителя (`:67-68`); явного лимита при чтении на сервере нет.
- `nuclear/.../PacketFissionReactorControl` проверяет открытый контейнер (по скану тела обработчика).

---

## 5. Качество кода

Метрики посчитаны парсером tree-sitter. Цикломатическая сложность (CC) ≈ 1 + `if`/`for`/`while`/`do`/`catch`/`?:`/`case`/`&&`/`||`, значения приблизительные. Все 1 386 файлов разобраны без ошибок.

### 5.1. Размер и сложность по модулям

| Модуль | Файлов | SLOC | Методов | Комментарии | Методов с CC > 20 |
|---|---:|---:|---:|---:|---:|
| Core (`api`, `client`, `common`, `cofh`, `com`) | 768 | 105 228 | 6 815 | 3,6 % | 130 |
| DefenseTech | 247 | 29 283 | 1 532 | 7,0 % | 12 |
| Ultimate | 125 | 15 062 | 1 117 | 1,2 % | 1 |
| Nuclear | 82 | 13 859 | 1 165 | 0,7 % | 2 |
| Generators | 82 | 11 511 | 795 | 1,3 % | 8 |
| MekaSuit | 68 | 10 039 | 653 | 1,1 % | 3 |
| Tools | 14 | 1 333 | 56 | 2,9 % | 1 |
| **Итого** | **1 386** | **186 315** | **12 133** | **3,4 %** | **157** |

Распределение: медиана CC равна 1, среднее 2,85; CC > 10 у 507 методов (4,2 %), CC > 20 у 157 (1,3 %), CC > 50 у 7. Методов длиннее 100 строк — 144, длиннее 200 — 30. Более 7 параметров у 132 методов, более 10 — у 38.

### 5.2. Очаги сложности

| CC | Строк | Метод |
|---:|---:|---|
| 146 | 301 | `client/render/CTM.getTexture` (вложенность 15) |
| 111 | 1 001 | `common/Mekanism.addRecipes` — самый длинный метод в проекте |
| 98 | 392 | `common/integration/OreDictManager.init` |
| 64 / 63 | 153 / 149 | `ClientProxy.getClientGui` / `CommonProxy.getServerGui` |
| 57 | 227 | `client/ClientTickHandler.tickStart` |
| 54 | 424 | `ItemRenderingHandler.renderItem` (вложенность 20) |
| 50 | 177 | `multiblock/UpdateProtocol.updateNode` |

Самые большие файлы: `ModelRendererTurbo` (1 489 SLOC), `Mekanism.java` (1 350), `TileEntityDigitalMiner` (1 299), `BlockMachine` (1 297), `BlockBasic` (1 043), `MekanismUtils` (1 002). Из шести файлов более 1 000 SLOC один — вспомогательная библиотека моделей DefenseTech (`ModelRendererTurbo`, TMT), остальные пять — ядро Core.

Конструкторы моделей `ModelLauncherRailT1` (593 строки), `ModelAttractiveMissile` (487) и подобные — это табличные данные с CC 1, это не проблема.

### 5.3. Запахи кода

| Показатель | Core | Defense | Остальные модули | Всего |
|---|---:|---:|---:|---:|
| `printStackTrace` | 36 | 18 | Generators 2 | 56 |
| пустой `catch` без комментария | 57 | 16 | 0 | 73 |
| `System.out/err` | 25 | 5 | Generators 2 | 32 |
| `TODO/FIXME` | 15 | 15 | 0 | 30 |
| статические изменяемые поля | 494 | 98 | Tools 89, Generators 25, Nuclear 49, MekaSuit 46, Ultimate 23 | 824 |
| статические изменяемые коллекции | 52 | 2 | Generators 3 | 57 (60 по более широкому критерию, который учитывает `BitSet`, `EnumSet` и подобные) |
| `synchronized`-методы | 7 | 0 | Ultimate 26, Nuclear 16, MekaSuit 6 | 55 |

**Вывод:** в Ultimate, Nuclear, MekaSuit и Tools нет ни `printStackTrace`, ни пустых `catch`, ни `TODO`. Новый код чище унаследованного Core и DefenseTech: почти все такие запахи сосредоточены в Core и DefenseTech.

Глобальное состояние в Core: `Mekanism.activeVibrators`, менеджеры частот, `PathfinderCache`, `TransporterManager.flowingStacks`. Жизненный цикл есть: `serverStopping` вызывает `reset()` у менеджеров (`Mekanism.java:1361-1381`), клиентский `reset()` чистит наборы. Часть статических полей — конфиг (в Tools их 89), это нормально для Forge-модов.

---

## 6. Сборка, CI и релизы

### 6.1. Сильные стороны

- **Валидация релиза:** `.github/scripts/validate-release-artifacts.sh` перед публикацией проверяет наличие каждого jar, размер не менее 512 байт и содержимое (`jar tf`: главный класс модуля, для API и MDK — файлы API, для DEV — исходник `Mekanism.java`; `mcmod.info` — у Generators, Tools, Ultimate, Nuclear и MekaSuit; в Core не должно быть классов остальных модулей и `defense`). Скрипт запускается и в dev-, и в релизном workflow.
- **Контроль версии:** тег релиза обязан совпасть с `mod_version` (`maven.yml:167-171`).
- **Секреты и окружение:** релиз идёт в `environment: release`; на верхнем уровне `gradle.yml` стоит `permissions: contents: read`.
- **Pinning:** `Kira-NT/mc-publish` закреплён по SHA (v3.3.1); остальные действия — мажорные теги, и все они актуальны на сегодня (`checkout@v7`, `setup-java@v6`, `setup-gradle@v6`, `upload-artifact@v7`, `download-artifact@v8`).
- **Релизные каналы по модулям** (`*_release_type`) и корректные зависимости на Modrinth/CurseForge (см. 3.1).
- **Публикация:** Reposilite Maven + GitHub Releases + Modrinth + CurseForge, параллельные задания через матрицу.

### 6.2. Риски

**C1. Тесты не запускаются.** `fullBuild` зависит только от jar-задач (`build.gradle:325-329`). В CI выполняются `clean fullBuild` и `compileJava` (`gradle.yml:99, 166-179`; `maven.yml:87, 182`). JUnit объявлен (`build.gradle:99`), но ни один шаг `test` не вызывается. Регрессии в телепортёрах и транспортёрах не ловятся.

**C2. `pull_request_target` и секреты публикации.** PR доверенных авторов (`OWNER`, `MEMBER`, `COLLABORATOR`; условия в `gradle.yml:31-33, 41-46`) идут через `pull_request_target`: workflow из базовой ветки **выкачивает и собирает код PR** (репозиторий и SHA головы PR, `:58-63`), запускает `./gradlew clean fullBuild` (`:172`), а затем `./gradlew publish` с переменными `MAVEN_URL`, `MAVEN_USERNAME`, `MAVEN_PASSWORD`, `MAVEN_REPO` из секретов (шаг `:192-203`, условие `event_name != 'pull_request'` — `:193`). То есть `build.gradle` из PR исполняется там, где доступны данные для публикации в Maven. Смягчающие меры в workflow есть: `persist-credentials: false`, `permissions: contents: read`, проверка обёртки Gradle (`validate-wrappers`), доверие только по `author_association`, внешние PR идут через `pull_request` без секретов на GitHub-hosted runner. Остаточный риск: компрометация аккаунта соавтора или недостаточно внимательное ревью дают доступ к секретам, а код PR выполняется ещё и на self-hosted runner, если он выбран. Это известный компромисс; публикацию dev-сборок разумнее оставить только на `push` в защищённые ветки.

**C3. CI для внешних PR фактически не работает.** Для PR #296 (2026-12-20) обе проверки не дошли до заданий: `pull_request` → `action_required` (ожидает одобрения), `pull_request_target` → `startup_failure`. Среди последних 100 запусков 7 завершились `startup_failure` на `pull_request_target`. Причину по API установить не удалось (у запуска 0 заданий, логов нет). Нужно смотреть страницу запуска в Actions.

**C4. Шум проб runner'а.** 38 из последних 100 запусков — `Self-hosted runner probe` (`workflow_dispatch`), и все 38 отменены (судя по схеме, самим селектором). Четыре из них (2026-12-10, 12-11, 12-15, 12-19) завершились ровно через 1 440 минут, то есть через сутки, — похоже, ждали недоступный self-hosted runner до автоотмены; остальные — не дольше минуты. Схема выбора self-hosted runner с `actions: write` усложняет пайплайн и расширяет права.

**C5. Пробелы валидации релиза.** Скрипт не проверяет утечку классов Core в jar модулей, не сверяет версию внутри `mcmod.info` с тегом и не делает smoke-запуска.

**C6. Мелочи.** `mc-publish` отстаёт на один патч (v3.3.2 с 2026-10-22). Dependabot для GitHub Actions в репозитории не настроен.

Воспроизводимость сборки локально я **не проверял**: нужны JDK 25 и toolchain Java 8, декомпиляция Minecraft RetroFuturaGradle и сеть.

---

## 7. Тесты

| Показатель | Значение |
|---|---|
| Файлов / тестов | 2 / 6 (`TransmitterStorageTest` — 2 теста, `TeleporterRoutingTest` — 4) |
| Объём | 150 строк на 186 тыс. SLOC (≈ 0,08 %) |
| Что покрыто | хранение газа и энергии в смешанных сетях передатчиков (`GasNetwork`, `PartPressurizedTube`, `PartUniversalCable`); маршрутизация телепортов (`TeleporterUtils`, `Coord4D`): предзаполненный список, приоритет ближних площадок, цена перехода между измерениями |
| В CI | не запускаются (см. C1) |

Судя по импортам и названиям, это юнит-тесты на чистой логике Core без запуска Minecraft (сами я их не запускал). Значит, такой подход применим и к остальному коду.

**Ловушка в `.gitignore`.** Правило `/src/test/` перекрывает `!src/**`. Оба существующих файла в git есть (их, видимо, добавили через `git add -f`), а любой новый тест будет молча проигнорирован. Комментарий в файле объясняет, что тесты «не распространяются», но для этого достаточно исключения из jar-артефактов, а не из git.

**Что стоит покрыть первым:** `PacketHandler.writeString/readString` (кириллица), `Version.get/comparedState`, мосты Nuclear ↔ MekaSuit.

---

## 8. Документация, локализация, репозиторий

### 8.1. Документация

- `docs/Development.md` устарел: Gradle 1.12, только Core/Generators/Tools, каталог `/src/api`. Реальный процесс описан только в README.
- `Mekanism.txt` содержит `1.7.10:9.10.47` и `1.12.2:9.12.13`. Актуальные версии 9.10.53 и 9.12.18. Файл не читается кодом.
- В `release/9.10.54` уже есть `docs/ModuleAPI.md`, `RadiationAPI.md`, `ComputerIntegration.md`, `RotaryCondensentrator.md`; в этом чекауте их нет.
- Комментариев в новых модулях ≈ 1 % строк (в DefenseTech 7 %); javadoc на публичных API-пакетах стоит проверить отдельно.
- В git нет `CONTRIBUTING.md`, `SECURITY.md`, `CODE_OF_CONDUCT.md`, `CODEOWNERS`, шаблона PR и `dependabot.yml` (проверено `git ls-files`). Нет и политики раскрытия уязвимостей — это заметно, учитывая находки раздела 4.

### 8.2. Локализации (ключи относительно `en_US`)

| Набор | Язык | Ключей в файле | Не хватает | Охват |
|---|---|---:|---:|---:|
| Core (972 ключа) | zh_CN | 960 | 12 | 99 % |
| | ru_RU | 946 | 32 | 97 % |
| | de_DE, cs_CZ, pt_BR/PT, ja_JP, fr_FR, da_DK | 898–906 | 69–92 | 91–93 % |
| | it_IT | 783 | 223 | 77 % |
| | zh_TW, no_NO | 732 | 289 | 70 % |
| | ko_KR, pl_PL | 591 / 427 | 427 / 591 | 56 % / 39 % |
| | en_GB, en_ZA | 18 / 15 | 954 / 958 | заглушки |
| DefenseTech (222) | de_DE, zh_CN | 212 | 10 | 95 % |
| | ru_RU, pt_BR | 242 / 235 | 115 / 116 | ≈ 48 % (135 / 129 лишних ключей) |
| | es_ES | 105 | 221 | ≈ 0 % (104 ключа не совпадают с `en_US`) |
| Ultimate / Nuclear / MekaSuit | — | 48 / 128 / 240 | — | только `en_US` |

Для русскоязычных игроков: Core переведён почти полностью, DefenseTech — наполовину (и с 135 лишними ключами), три новых модуля — только на английском. Относительно ключей: «лишние» ключи в `ru_RU` и `pt_BR` — это, вероятно, переименованные или удалённые строки, нужна сверка.

### 8.3. Гигиена репозитория

- `libs/` — 7 сторонних jar и один `.jar.disabled` (CoFHLib), всего ≈ 19,4 МБ; крупнейшие — GalacticraftCore (9,3 МБ) и etfuturum (4,8 МБ). Лежат прямо в git и подключаются как `compileOnly fileTree`. Раздувает клон и поднимает вопрос о правах распространения; лучше внешние Maven-координаты.
- Два `.xcf` (0,13 МБ) попадают в jar (исключается только `.blend`, `build.gradle:154`). Мелочь.
- `.gitignore` по принципу whitelist (`*` + исключения): удобно против мусора, но в сочетании с `/src/test/` даёт ловушку (раздел 7).

---

## 9. Лицензирование (не юридическая консультация)

- Слои (`LICENSE.md`): оригинальный Mekanism — MIT (© 2016 Aidan Brady); модуль DefenTech — «ALL RIGHTS RESERVED UNTIL FURTHER NOTICE», распространение запрещено (использование в сборках разрешено); изменения форка — Commons Clause v1.0 поверх EUPL-1.2 (ПО) и CC BY-NC-SA 4.0 (не-ПО). POM в `build.gradle` указывает только EUPL-1.2. GitHub определяет лицензию как «Other».
- **Что стоит проверить:**
  1. Артефакт DefenseTech публикуется как обычный релиз на GitHub, Modrinth, CurseForge и Maven, а его исходники открыты в этом репозитории. Согласуется ли это с оговоркой «распространение запрещено»?
  2. Описание репозитория называет проект «Open-source fork», тогда как Commons Clause ограничивает продажу и по определению OSI не является открытой лицензией. Точнее называть проект «source-available».
  3. POM заявляет EUPL-1.2 без упоминания Commons Clause.
  4. Права на `libs/*.jar`, вшитый `cofh/api` и DevCapes **не проверялись**.

---

## 10. Рекомендации

Пункты по безопасности сервера (S1–S4) в публичную версию не включены.

### Сделать сейчас

| # | Действие | Размер [оценка] |
|---|---|---|
| 1 | Включить `./gradlew test` в `gradle.yml` и `maven.yml` (перед `fullBuild`); заменить `/src/test/` на исключение из артефактов (`!src/test/**` в `.gitignore`). Сначала убедиться, что задача проходит локально и в CI: я её не запускал | S |
| 2 | DevCapes: таймауты 3–5 с, асинхронный запуск, флаг отключения в конфиге | S |
| 3 | `PacketHandler.writeString/readString` → UTF-8; `writeNBT` логирует ошибку вместо тихого проглатывания | S |

### Дальше

| # | Действие | Размер |
|---|---|---|
| 4 | Перенести поиск Digital Miner на тик сервера по образцу `ThreadExplosion.advance()` или читать снимок чанков | M |
| 5 | Заменить `printStackTrace`, `System.out` и пустые `catch` на логгер (начать с `network/` и `PacketHandler`) | S–M |
| 6 | `Mekanism.addRecipes` (1 001 строка) разбить на классы рецептов по темам; GUI-диспетчер заменить реестром | M–L |
| 7 | Публиковать dev-сборки только с `push` в защищённые ветки, не из `pull_request_target`; найти причину `startup_failure` | S–M |
| 8 | Dependabot для Actions; `mc-publish` → v3.3.2 (SHA) | S |
| 9 | Обновить или удалить `docs/Development.md` и `Mekanism.txt`; убрать мёртвый код проверки обновлений; добавить `SECURITY.md` и `CONTRIBUTING.md` | S |
| 10 | Переводы: `ru_RU` DefenseTech (115 ключей), `en_US` → ru для Ultimate / Nuclear / MekaSuit; убрать устаревшие ключи | M |

### Позже

| # | Действие | Размер |
|---|---|---|
| 11 | Привести каталоги DefenseTech к `mekanism/defense/**` и `package mekanism.defense.*` (247 файлов, механический рефакторинг + совместимость сохранённых миров, если имена классов есть в NBT) | M–L |
| 12 | Вынести `libs/` в зависимости; проверить лицензии вшитого `cofh/api` и DevCapes | M |
| 13 | Привести лицензионный слой к однозначному виду (DefenseTech, формулировка «open-source», POM) | S (юридически — по ситуации) |
| 14 | Постепенно выносить глобальное состояние Core в объекты, привязанные к миру | L |

---

## 11. Методология и ограничения

**Что сделано:**
1. Инвентаризация репозитория: структура, `build.gradle`, `gradle.properties`, `settings.gradle`, все 4 workflow, скрипт валидации, `LICENSE.md`, `mcmod.info`, шаблоны issues, README и `docs/`.
2. Статические метрики по 1 386 файлам через tree-sitter-java: SLOC, методы, CC, вложенность, паттерны (`printStackTrace`, пустые `catch`, статика, синхронизация, рефлексия, потоки).
3. Скан зависимостей модулей (импорты, полные имена, строки вне комментариев) и сверка каталога с `package`.
4. Ручной разбор сетевого слоя и серверной логики (результаты по S1–S4 не публикуются), сравнение с ветками 1.12.2 и `release/9.10.54`.
5. GitHub API: релизы, ветки, 48 коммитов `release/9.10.54`, issues, PR, запуски CI, актуальные версии Actions.
6. Охват локализаций: сравнение ключей `.lang` с `en_US`.

**Ограничения:**
- Сборка и тесты не запускались (нет JDK). Все находки безопасности — по коду, не воспроизводились.
- Клон shallow: нет истории, churn, blame, статистики по авторам из git. Для активности использован GitHub API.
- CC и SLOC — приближённые; скан зависимостей видит только буквальные имена (строковые имена классов могут быть пропущены).
- Не проверялись: версии и уязвимости бинарных зависимостей в `libs/`, лицензии вшитых библиотек, производительность, клиентский рендеринг, взаимодействие с другими модами.
- Не читались целиком: `PacketConfigSync` (448 строк), большая часть `PacketPortableTeleporter`, `MekanismConfig` и `CommonProxy.loadConfiguration`. Дифф `release/9.10.54` просмотрен выборочно.
- Часть первоначальных гипотез при перепроверке отброшена или изменена: например, гипотеза об обязательном переносе обработчиков пакетов в основной поток (S5, «Проверено и снято»).
- Вывод о том, что обработчики пакетов 1.7.10 выполняются в основном потоке, опирается на исходник FML (`FMLProxyPacket`) и на знание ванильного `NetworkManager`; игру и сервер я не запускал.

---

## Приложение A. Указатель доказательств (`src/main/java/…`)

| Утверждение | Место |
|---|---|
| Строки без кодировки, `writeNBT`, `readNBT` | `PacketHandler.java:225-234, 275-295` |
| Фоновый поток | `common/content/miner/ThreadMinerSearch.java:18, 37-135` (пустой `catch` `:128`), `TileEntityDigitalMiner.java:75, 637` |
| Взрыв в тике сервера | `defense/common/explosive/thread/ThreadExplosion.java:35-36` |
| Образец валидации | `ultimate/common/network/PacketDimensionalStabilizer.java:47-66`, `mekasuit/common/network/PacketModificationStationAction.java:44-59, 81-86, 100-116` |
| Порядок проверок | `common/util/SecurityUtils.java:23, 30` |
| Нет-оп `remove` | `client/ClientPlayerTracker.java:15-17` |
| DevCapes | `common/Mekanism.java:1470`, `client/ClientProxy.java:471-480`, `com/jadarstudios/developercapes/DevCapes.java:46-58, 130-151` |
| Мягкие связи модулей | `mekasuit/common/MekanismMekaSuit.java:83-86, 120-124`; `defense/common/DefenseTech.java:287-288, 322, 340`; `defense/.../blast/BlastRot.java` |
| CI | `.github/workflows/gradle.yml:17, 25-26, 31-33, 41-46, 52-63, 99, 166-179, 192-203`; `maven.yml:87, 167-171, 182, 191` |
| Тесты и артефакты | `build.gradle:99, 154, 311-329`; `.gitignore:25` |
| Потоки обработчиков в FML 1.7.10 | `MinecraftForge@1.7.10: fml/src/main/java/cpw/mods/fml/common/network/internal/FMLProxyPacket.java:68-77` |
