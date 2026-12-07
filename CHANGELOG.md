# Changelog

Все заметные изменения в этом проекте документируются в этом файле.
Формат основан на [Keep a Changelog](https://keepachangelog.com/ru/1.1.0/),
и проект придерживается [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Fixed
- Исправлен знак поворота по оси X в [copper_cable.json](src/main/resources/assets/eln/blockstates/copper_cable.json) (`fix/cable-wall-rotation`): настенные провода (`north`/`south`/`east`/`west`) теперь рендерятся на правильной грани, вплотную к стене, а не на противоположной стороне блока.
- Исправлен угловой подъём провода со стены на пол (`fix/cable-wall-corner`):
  - В [CopperCableBlock.java](src/main/java/mods/eln/blocks/CopperCableBlock.java) добавлено свойство `UP_ALIGN` и геометрия [copper_cable_wall_up.json](src/main/resources/assets/eln/models/block/copper_cable_wall_up.json): при переходе напольного кабеля к настенному сегменту сверху провод идёт по полу до стены и поднимается вплотную по стене, а не по центру блока.
  - Белая клемма [copper_cable_cap.json](src/main/resources/assets/eln/models/block/copper_cable_cap.json) уменьшена до `2.5×1.5×2.5 px` для пропорционального вида.

### Changed
- Переработаны провода под стиль оригинального ElectricalAge 1.7.10 (`feat/cable-surface-mounting` + `feat/cable-3d-model`):
  - [CopperCableBlock.java](src/main/java/mods/eln/blocks/CopperCableBlock.java) теперь крепится к любой из 6 поверхностей (`FACING`: пол, потолок, стены) с тонким тёмным профилем 2×1.25 px ([copper_cable_core.json](src/main/resources/assets/eln/models/block/copper_cable_core.json), [copper_cable_arm.json](src/main/resources/assets/eln/models/block/copper_cable_arm.json), [copper_cable_arm_east.json](src/main/resources/assets/eln/models/block/copper_cable_arm_east.json), [copper_cable_up.json](src/main/resources/assets/eln/models/block/copper_cable_up.json)) и белыми керамическими клеммами-наконечниками ([copper_cable_cap.json](src/main/resources/assets/eln/models/block/copper_cable_cap.json), свойство `TERMINAL`).
  - В [IElnConnectable.java](src/main/java/mods/eln/blocks/IElnConnectable.java) добавлен общий хелпер горизонтальных соединений (`CONN_NORTH/SOUTH/EAST/WEST`), а устройства [SwitchBlock.java](src/main/java/mods/eln/blocks/SwitchBlock.java), [LampBlock.java](src/main/java/mods/eln/blocks/LampBlock.java), [DcGeneratorBlock.java](src/main/java/mods/eln/blocks/DcGeneratorBlock.java) и [FuelGeneratorBlock.java](src/main/java/mods/eln/blocks/FuelGeneratorBlock.java) дополнены `multipart`-ответвлениями [copper_cable_stub.json](src/main/resources/assets/eln/models/block/copper_cable_stub.json) для бесшовного стыка с проводами без зазоров, а также компактными `VoxelShape`.

### Added
- Добавлено пакетное отложенное разрушение узлов в конце тика (`feat/deferred-destruct-queue`, аналог `destructableSet` в `Simulator.java` 1.7.10):
  - Добавлен [DestructionQueue.java](src/main/java/mods/eln/sim/destruct/DestructionQueue.java) и интегрирован в [WorldCircuitManager.java](src/main/java/mods/eln/node/WorldCircuitManager.java) (`queueDestruction`, `tickQueue.flush()` в конце `onLevelTick`) и [ElnNodeBlockEntity.java](src/main/java/mods/eln/node/ElnNodeBlockEntity.java): все кабели/устройства, чьи `ThermalWatchdog` или `VoltageWatchdog` сработали в текущем тике, сначала собираются в очередь, а затем взрываются одновременно в конце тика, а не по одному внутри цикла.
  - Добавлен unit-тест `destructionQueueBatchesAllTrippedCablesUntilEndOfTick` в [WatchdogAndPhysicsTest.java](src/test/java/mods/eln/sim/WatchdogAndPhysicsTest.java).
- Портированы недостающие физические правила, защиты от перегрева/перенапряжения и механики для уже перенесённых узлов (`feat/watchdog-and-thermal-rules`):
  - Чистые Java 17 классы в `sim/destruct/`: [IDestructible.java](src/main/java/mods/eln/sim/destruct/IDestructible.java), [ValueWatchdog.java](src/main/java/mods/eln/sim/destruct/ValueWatchdog.java) (интегратор перегруза с однотиковым гистерезисом `joker`), [ThermalWatchdog.java](src/main/java/mods/eln/sim/destruct/ThermalWatchdog.java) и [VoltageWatchdog.java](src/main/java/mods/eln/sim/destruct/VoltageWatchdog.java) (`±1.3 × nominalVoltage`), а также физика лампы [LampPhysics.java](src/main/java/mods/eln/sim/LampPhysics.java) (пропорциональный свет `0..15` и старение/перегорание нити).
  - Расширены [ThermalModel.java](src/main/java/mods/eln/sim/ThermalModel.java) (межблочная теплопроводность `stepWithConduction` и ограничитель теплового спайка `maxSelfHeatingRateCPerS`), [FuelGeneratorLogic.java](src/main/java/mods/eln/sim/FuelGeneratorLogic.java) (`getMaxCurrent()`) и [CircuitNetwork.java](src/main/java/mods/eln/sim/CircuitNetwork.java) (кусочно-линейное ограничение выходного тока источников).
  - Добавлен [WorldExplosion.java](src/main/java/mods/eln/node/WorldExplosion.java) (`cableExplosion` / `machineExplosion`) и интегрированы защиты в [ElnNodeKind.java](src/main/java/mods/eln/node/ElnNodeKind.java), [ElnNodeBlockEntity.java](src/main/java/mods/eln/node/ElnNodeBlockEntity.java), [FuelGeneratorBlockEntity.java](src/main/java/mods/eln/node/FuelGeneratorBlockEntity.java), [WorldCircuitManager.java](src/main/java/mods/eln/node/WorldCircuitManager.java), [LampBlock.java](src/main/java/mods/eln/blocks/LampBlock.java) (`LIGHT_LEVEL` 0..15), [MultimeterItem.java](src/main/java/mods/eln/items/MultimeterItem.java) (ресурс/перегорание лампы) и локализацию `en_us.json` / `ru_ru.json`:
    - Кабели взрываются при перегреве (`> 100 °C`) или перенапряжении (`> 1.3 × 50 В`), тепло передаётся между соседними узлами.
    - Рубильник отслеживает перенапряжение на клеммах даже в разомкнутом состоянии.
    - Топливный генератор подключается только по оси `FACING` / `FACING.opposite`, ограничивает ток (`nominalPower * 5 / maxVoltage`) и не имеет ложного перегрева корпуса.
    - Лампа выдаёт свет `0..15` пропорционально напряжению и перегорает при сильном перенапряжении (размыкая нагрузку со звуком разбитого стекла).
  - Добавлены unit-тесты JUnit 5 [WatchdogAndPhysicsTest.java](src/test/java/mods/eln/sim/WatchdogAndPhysicsTest.java).
- Реализована подсистема GUI (`menu/`, `client/screen/`, `network/`) для существующих генераторов (`feat/gui-port`):
  - Добавлены пакеты синхронизации [ToggleFuelGeneratorPacket.java](src/main/java/mods/eln/network/ToggleFuelGeneratorPacket.java) и [UpdateDcGeneratorPacket.java](src/main/java/mods/eln/network/UpdateDcGeneratorPacket.java) в [ElnNetwork.java](src/main/java/mods/eln/network/ElnNetwork.java), а также регистрация `MenuType` (`FUEL_GENERATOR_MENU`, `DC_GENERATOR_MENU`) в [ModRegistries.java](src/main/java/mods/eln/core/ModRegistries.java).
  - Добавлены контейнеры [FuelGeneratorMenu.java](src/main/java/mods/eln/menu/FuelGeneratorMenu.java) и [DcGeneratorMenu.java](src/main/java/mods/eln/menu/DcGeneratorMenu.java) с синхронизацией телеметрии (`U`, `I`, `P`, `T`, уровень бака, состояние ВКЛ/ВЫКЛ) через `ContainerData`.
  - Реализованы экраны [ElnGuiWidgets.java](src/main/java/mods/eln/client/screen/ElnGuiWidgets.java) (общие ELN-панели, слоты и вертикальные индикаторы), [FuelGeneratorScreen.java](src/main/java/mods/eln/client/screen/FuelGeneratorScreen.java) (слот топлива с авто-заправкой, шкалы бака/напряжения/мощности, кнопка ВКЛ/ВЫКЛ), [DcGeneratorScreen.java](src/main/java/mods/eln/client/screen/DcGeneratorScreen.java) (ввод произвольного напряжения `0..1000 В`, пресеты `12V`/`50V`/`200V`, кнопка ВКЛ/ВЫКЛ) и регистрация экранов в [ClientModEvents.java](src/main/java/mods/eln/client/ClientModEvents.java).
  - Обновлены [FuelGeneratorBlockEntity.java](src/main/java/mods/eln/node/FuelGeneratorBlockEntity.java), [FuelGeneratorBlock.java](src/main/java/mods/eln/blocks/FuelGeneratorBlock.java), [ElnNodeBlockEntity.java](src/main/java/mods/eln/node/ElnNodeBlockEntity.java), [DcGeneratorBlock.java](src/main/java/mods/eln/blocks/DcGeneratorBlock.java) и локализация `en_us.json` / `ru_ru.json`: обычный ПКМ открывает GUI, `Shift + ПКМ` быстро переключает питание.
- Портированы оригинальные 3D-модели (`.obj`, `.mtl`, `.png`) из референса 1.7.10 на загрузчик `forge:obj` (`feat/port-3d-models`):
  - Скрипт-конвертер [port_obj_model.py](scripts/port_obj_model.py) для очистки вспомогательных кубов `Minecraft_*`, переиндексации, трансформации координат в пространство блока 1.20.1, поворота подвижных частей (рукоятки рубильника), переписывания `.mtl` на `eln:block/*` и генерации JSON-обёрток с `"flip_v": true`.
  - Перенесены 3D-модели и текстуры для `fuel_generator_50v` (`FuelGenerator50V`), `fuel_generator_200v` (`FuelGenerator200V`), `dc_generator` (`voltagesource`), `switch_block` (`LowVoltageSwitch` в состояниях `open`/`closed` с углом рукоятки `±20°`) и `lamp` (`SimpleLamp` с переключением видимости `socket_unlightable` / `socket_lightable`).
  - Добавлен `.noOcclusion()` для `dc_generator`, `switch_block` и `lamp` в [ModRegistries.java](src/main/java/mods/eln/core/ModRegistries.java).
- Портирован полноценный топливный генератор из оригинала 1.7.10 (`FuelGenerator.kt` -> Java 17, задача [#17](https://github.com/Sadjek2/ElectricalAge1.20.1/issues/17)):
  - Чистая логика [FuelGeneratorLogic.java](src/main/java/mods/eln/sim/FuelGeneratorLogic.java) (`50V / 1200W` и `200V / 6000W`, бак на 2 ведра, таблица КПД `efficiencyFactorVsLoadFactor`, минимальный расход 10% на холостом ходу, защита от просадки напряжения `< 50% maxVoltage` после 1.0 с стабилизации) и unit-тесты [FuelGeneratorLogicTest.java](src/test/java/mods/eln/sim/FuelGeneratorLogicTest.java).
  - Блок [FuelGeneratorBlock.java](src/main/java/mods/eln/blocks/FuelGeneratorBlock.java) (`eln:fuel_generator_50v`, `eln:fuel_generator_200v`) с поворотом по сторонам света, заправкой ведром лавы (50%) или углём (10%), тултипами и [FuelGeneratorBlockEntity.java](src/main/java/mods/eln/node/FuelGeneratorBlockEntity.java) с подключением к `WorldCircuitManager` и мультиметру.
  - 3D-модели генераторов (`fuel_generator_base.json`, варианты `50v`/`200v`, состояния `on`/`off`), оригинальный звук `fuel_generator.ogg` + `sounds.json` и локализация `ru_ru` / `en_us`.
- Реализован играбельный вертикальный срез электрической цепи (`feat/minimal-circuit-slice`, задача [#16](https://github.com/Sadjek2/ElectricalAge1.20.1/issues/16)):
  - Чистый Java 17 DC-решатель узловых потенциалов [CircuitNetwork.java](src/main/java/mods/eln/sim/CircuitNetwork.java) и тепловая модель [ThermalModel.java](src/main/java/mods/eln/sim/ThermalModel.java) с unit-тестами JUnit 5 [CircuitNetworkTest.java](src/test/java/mods/eln/sim/CircuitNetworkTest.java).
  - Менеджер мировых цепей [WorldCircuitManager.java](src/main/java/mods/eln/node/WorldCircuitManager.java) и расширенный [ElnNodeBlockEntity.java](src/main/java/mods/eln/node/ElnNodeBlockEntity.java) с расчётом `U / I / P / T` каждый серверный тик.
  - 4 рабочих блока: генератор 50 В [DcGeneratorBlock.java](src/main/java/mods/eln/blocks/DcGeneratorBlock.java), 3D-кабель с автосоединением по 6 сторонам [CopperCableBlock.java](src/main/java/mods/eln/blocks/CopperCableBlock.java), рубильник [SwitchBlock.java](src/main/java/mods/eln/blocks/SwitchBlock.java) и лампа 50 В [LampBlock.java](src/main/java/mods/eln/blocks/LampBlock.java), а также обновлённый [MultimeterItem.java](src/main/java/mods/eln/items/MultimeterItem.java).
  - Непрозрачные 16×16 текстуры, `multipart`-модель 3D-кабеля, blockstates и переводы `en_us.json` / `ru_ru.json`.
- Сформирован первый запускаемый тестовый билд **0.1.0-alpha** (`build/libs/eln-1.20.1-0.1.0.jar`, задача [#16](https://github.com/Sadjek2/ElectricalAge1.20.1/issues/16)):
  - Реализованы каркас регистрации [ModRegistries.java](src/main/java/mods/eln/core/ModRegistries.java) (`BLOCKS`, `ITEMS`, `BLOCK_ENTITIES`, творческая вкладка `ElectricalAge`), сетевой канал [ElnNetwork.java](src/main/java/mods/eln/network/ElnNetwork.java) (`SimpleChannel`) и игровая команда [ElnCommand.java](src/main/java/mods/eln/core/ElnCommand.java) (`/eln info`, `/eln eval <expr>` поверх `mods.eln.solver.Equation`).
  - Добавлены базовый узел [ElnNodeBlockEntity.java](src/main/java/mods/eln/node/ElnNodeBlockEntity.java) (с сохранением параметров в NBT), тестовый блок узла [TestCableBlock.java](src/main/java/mods/eln/blocks/TestCableBlock.java) (`eln:test_cable`) и инструмент [MultimeterItem.java](src/main/java/mods/eln/items/MultimeterItem.java) (`eln:multimeter`).
  - Добавлены модели, blockstate, текстуры из оригинала 1.7.10 (`multimeter.png`, `test_cable.png`) и локализация `en_us.json` / `ru_ru.json`.
- Добавлен единый справочный документ [CODE_ANALYSIS.md](docs/CODE_ANALYSIS.md) с полным разбором каждой функции текущего порта 1.20.1 (`src/`, `scripts/`), подробным описанием подсистемы предметов 1.7.10 (`item/`, `ItemRegistration.kt`) и полным индексом всех 808 файлов, 1201 класса и 6628 функций референсного проекта.
- Добавлены скрипты настройки окружения [setup.ps1](scripts/setup.ps1) (Windows) и [setup.sh](scripts/setup.sh) (Linux/macOS) для быстрой проверки и установки Git, JDK 17, Python 3, `gh`, клонирования референса 1.7.10 и запуска тестов.
- Портирован модуль решателя уравнений `mods.eln.solver` на чистую Java 17 без зависимостей от Minecraft/Forge (`Equation`, `Constant`, `ConstSymbole`, `IValue`, `ISymbole`, `IOperator`, `IOperatorMapper`, `OperatorAB`, `OperatorMapperA`, `OperatorMapperAB`, `OperatorMapperBracket`, `OperatorMapperFunc`, а также чистые интерфейсы состояния и тиков `ISolverProcess` и `ISolverState`).
- Добавлены модульные тесты JUnit 5 для `mods.eln.solver` в [EquationTest.java](src/test/java/mods/eln/solver/EquationTest.java).
- Настроено окружение сборки **Minecraft 1.20.1 + Forge 47.3.0** (Gradle 8.8 Wrapper, `build.gradle`, `gradle.properties`, `settings.gradle`, Java 17 toolchain, JUnit 5).
- Добавлен базовый класс мода [ElnMod.java](src/main/java/mods/eln/ElnMod.java), дескриптор [mods.toml](src/main/resources/META-INF/mods.toml), [pack.mcmeta](src/main/resources/pack.mcmeta) и дымовой тест [SmokeTest.java](src/test/java/mods/eln/SmokeTest.java).

### Added
- Добавлена чистая референсная копия исходников и ресурсов оригинального **ElectricalAge** (1.7.10) на коммите `23a0d986` (`2025-12-27`, последний коммит до внедрения ИИ-правок) в каталог `reference/eln-1.7.10/`.

### Fixed
- Исправлена сборка референсного модуля `reference/eln-1.7.10/` на 1.7.10: обновлён URL `GTNH Maven` на `https://nexus.gtnewhorizons.com/repository/public/`, версия `retrofuturagradle` обновлена до `1.4.9`, добавлен приоритет `mavenLocal()` и проверка `calculateArgs` в [build.gradle](reference/eln-1.7.10/build.gradle).

### Changed
- Обновлён [README.md](README.md): добавлены команды сборки и запуска (`./gradlew test`, `build`, `runClient`, `runServer`), актуальная структура проекта и схема ветвления (`main` — только проверенный код, `dev` — разработка порта).
- Обновлена документация архитектуры в [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) на основе анализа исходников 1.7.10 (`reference/eln-1.7.10`): зафиксирован выбор чистой Java 17 (отказ от Kotlin for Forge), добавлен маппинг подсистем 1.7.10 -> 1.20.1, структура пакетов и обновлённая дорожная карта.
- В [.gitignore](.gitignore) добавлена папка `reference/` (локальные исходники оригинального ELN 1.7.10 для справки при портировании).
- В [README.md](README.md) добавлен явный раздел со ссылками на оригинальный репозиторий **ElectricalAge** (`age-series/ElectricalAge`) и репозиторий порта (`Sadjek2/ElectricalAge1.20.1`).

## [0.1.0] - 2026-12-01

### Added
- Инициализирован Git-репозиторий для порта **ElectricalAge** на **Minecraft 1.20.1** (Forge, Java 17, Gradle).
- Оформлены [README.md](README.md) и [PROJECT_IDEA.md](PROJECT_IDEA.md) с описанием сути проекта и технологического стека.
- Создан [AGENTS.md](AGENTS.md) с правилами работы AI-агента (онбординг, навигация по графу, ветка на задачу, коммиты на подзадачи, слияние в `main`, обязательный `CHANGELOG.md` и документация в `docs/`).
- Настроен [.gitignore](.gitignore) под Gradle, Java, Forge/Minecraft (`run/`, `build/`, `.gradle/`), IDE, ОС и секреты.
- Создана базовая архитектурная документация в [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- Подключены локальные скиллы агента в `.agents/skills/` (`project-onboarding`, `codebase-graph`, `git-feature-changelog`).
