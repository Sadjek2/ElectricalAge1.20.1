# Архитектура ElectricalAge (Minecraft 1.20.1 Forge Port)

Документ описывает целевую архитектуру проекта и кода для порта мода **Electrical Age** ([age-series/ElectricalAge](https://github.com/age-series/ElectricalAge), референсный коммит `23a0d986` в локальной папке `reference/eln-1.7.10/`) на **Minecraft 1.20.1 (Forge, Java 17)**.

---

## 1. Технологический стек и ключевые решения
- **Язык реализации — чистая Java 17:**
  - В оригинале 1.7.10 содержится 476 Java-файлов (~46.6k строк) и 332 Kotlin-файла (~49.1k строк), однако анализ показал, что большая часть Kotlin-кода получена автоконвертацией из Java (J2K) без использования корутин, `reified` или сложного DSL.
  - Ядро симуляции (`sim/`) в оригинале почти полностью написано на Java (72 Java-файла против 12 Kotlin-файлов).
  - Переписывание оставшихся Kotlin-модулей на современную **Java 17** (`record`, `switch`-выражения, `var`) позволяет избавиться от внешней рантайм-зависимости **Kotlin for Forge** и упростить сборку.
- **Платформа:** Minecraft `1.20.1`, **Minecraft Forge**, **ForgeGradle**.
- **Тестирование:** **JUnit 5** (быстрые модульные тесты ядра симуляции без запуска клиента) и Forge GameTests.

---

## 2. Архитектурные принципы
1. **Строгая изоляция симулятора (`sim/`, `solver/`):**
   - Математическое ядро расчёта электрических цепей (MNA — Modified Nodal Analysis), тепловых процессов, батарей и решателя уравнений **не должно зависеть** от классов `net.minecraft.*` и `net.minecraftforge.*`.
   - Зависимости от `NBTTagCompound` / `World` из 1.7.10 заменяются на чистые Java-интерфейсы или DTO/адаптеры на границе слоя `world/` / `blockentities/`.
2. **Отказ от устаревших паттернов 1.7.10:**
   - Вместо статической регистрации и `CraftingRecipes.kt` — `DeferredRegister` + **Forge Data Generation** (`DataGenerator`) для JSON-рецептов, таблиц лута, моделей, блокстейтов и тегов.
   - Вместо `S3FPacketCustomPayload` + `DataInputStream` — типизированные пакеты через `SimpleChannel`.
   - Вместо `IInventory` + `GuiHandler` — `IItemHandler` (Forge Capabilities), `AbstractContainerMenu` (`MenuType`) и `AbstractContainerScreen`.
   - Вместо прямого `GL11` и самописного `Obj3D` — `BlockEntityRenderer` с `PoseStack` и стандартные JSON/OBJ-модели Forge (`"loader": "forge:obj"`, автоматический перенос из 1.7.10 через `scripts/port_obj_model.py`).

---

## 3. Маппинг подсистем (1.7.10 -> 1.20.1)

| Подсистема в `reference/eln-1.7.10` | Назначение в оригинале | Реализация в порте 1.20.1 (`src/main/java/mods/eln/`) |
|---|---|---|
| `sim/` (`mna/`, `process/`, `Simulator`, `ElectricalLoad`, `ThermalLoad`) | Решатель цепей MNA, тепловая физика, процессы | `sim/` — чистое Java 17 ядро (без Minecraft API), покрытое JUnit 5 |
| `solver/` (`Equation` и др.) | Парсер и вычислитель математических выражений | `solver/` — чистый Java 17 модуль без Minecraft API |
| `node/` (`NodeBase`, `SixNode`, `TransparentNode`, `SimpleNode`, `GridNode`) | Базовая абстракция узлов в мире (6-сторонние настенные, прозрачные, блочные, ЛЭП) | `node/` + `blocks/` — постоянный `Simulator` (`RootSystem`) на каждый `ServerLevel` в `WorldCircuitManager` через контракт `IElnElectricalNode` (развязка от `ElnNodeBlockEntity`/`ElnNodeKind`), визуальные стыки через `IElnConnectable` |
| `sixnode/` (241 файл), `transparentnode/` (124 файла), `simplenode/` (16 файлов) | Конкретные устройства, кабели, реле, генераторы, лампы, машины | Модульные пакеты устройств (`blocks/`, `blockentities/`) с поэтапным вертикальным переносом |
| `mechanical/` (`Clutch`, `ShaftNetwork`) | Механическая передача и крутящий момент | `mechanical/` — расчёт сети валов + `BlockEntity` |
| `item/` | Инструменты (мультиметр, гаечный ключ, осциллограф), компоненты, электроинструмент | `items/` — `Item`, Forge Energy / внутренняя энергия в `ItemStack` |
| `packets/`, `PacketHandler` | Сетевой обмен клиент <-> сервер | `network/` — `SimpleChannel` и отдельные классы пакетов |
| `gui/`, `GuiHandler` | Контейнеры и экраны устройств | `menu/` (`AbstractContainerMenu`) + `client/screen/` (`AbstractContainerScreen`) |
| `client/`, `cable/CableRender` | Рендер кабелей, 3D-модели, HUD | `client/render/` (`BlockEntityRenderer`, `BakedModel`), `client/hud/` |
| `registration/`, `craft/`, `config/` | Регистрация блоков/предметов, рецепты, конфиг | `core/` (`ModRegistries`, `ModConfig`) + `datagen/` |

---

## 4. Целевая структура пакетов (`src/main/java/mods/eln/`)

```text
src/
├── main/java/mods/eln/
│   ├── ElnMod.java              # Точка входа мода (@Mod), подписка на шины событий
│   ├── core/                    # DeferredRegister (блоки, предметы, BE, MenuType, вкладки), конфиг
│   ├── sim/                     # Чистое ядро симуляции (MNA, тепло, процессы, батареи) — без MC API
│   ├── solver/                  # Чистый решатель уравнений — без MC API
│   ├── node/                    # Связь симулятора с миром Minecraft (графы узлов, тики, NBT-сериализация)
│   ├── blocks/                  # Реализации Block (кабели, машины, генераторы, лампы)
│   ├── blockentities/           # Реализации BlockEntity и тикеры синхронизации с sim/
│   ├── items/                   # Инструменты и компоненты
│   ├── menu/                    # Контейнеры (AbstractContainerMenu)
│   ├── network/                 # Сетевые пакеты SimpleChannel
│   ├── client/                  # Экраны (Screen), BlockEntityRenderer, HUD, модели
│   └── datagen/                 # Генерация JSON (рецепты, модели, блокстейты, лут, теги)
└── test/java/mods/eln/
    ├── sim/                     # Unit-тесты MNA, тепловых и электрических цепей (JUnit 5)
    └── solver/                  # Unit-тесты решателя уравнений
```

### Фактически реализованные модульные пакеты (изолированные `*Registries`, подключаются одной строкой в `ElnMod.java`)
`advanced/` (дуговая печь 800В, фабрикатор 200В, автошахтёр, инкубатор, сборщик смолы, турель 800В, телепортер 800В, прожекторы и праздничное освещение), `battery/`, `breaker/`, `cable/` (ВВ-кабели 200/800/3200В и спецкабели `signal`, `ground`, `rs485`, `current`), `capacitor/`, `cooling/`, `entity/` (`Replicator`), `fluid/` (5 жидкостей, `FluidTank`, `FluidPipe`, `FuelRegistry`, `PreciseFluidTank`), `furnace/`, `fuse/`, `gametest/` (`WorldCircuitGameTests`), `ghost/` (мультиблочные ghost-прокси), `gridnode/` (высоковольтные опоры ЛЭП и воздушные линии), `integration/` (`FeConverter` ELN <-> FE, JEI, Jade), `largemachines/` (разъединитель/трансформатор ЛЭП, крупные паровая/газовая/ветровая турбины, радиальный и 800В вальный моторы), `lighting/` (7 корпусов `LampSocket`, 6 типов ламп, `LampSupply`), `logic/` (10 логических элементов и `signal_trimmer`), `machines/`, `mechanical/` (сеть валов, ручной вал, динамо, муфта, маховик, электродвигатель 200В, тахометр, прокатный станок, ветрогенератор 200В, водяная турбина 50В), `mqtt/` (чистый клиент MQTT v3.1.1, счётчик энергии и 4-канальный контроллер сигналов), `ore/`, `passives/` (хаб, розетка, резистор, реостат, термистор, индуктивности, силовые/токовые реле, ВВ-разъединители 200/800В, творческие источники), `perf/` (`TickPerformanceMonitor`, `/eln perf`), `railroad/` (подрельсовое питание, контактная сеть, электро-вагонетка), `redstoneio/`, `relaydiode/`, `sensors/` (электрические, тепловые и световые датчики 0–5В), `solar/`, `sound/` (43 звука, затухание, зацикленные звуки), `storagebattery/`, `thermal/` (каменный теплогенератор, медный тепловой кабель, тепловые турбины 50В/200В, теплообменник), `transformer/` (силовой трансформатор с GUI), `wiki/` (полевое руководство на 43 статьи) + `client/ponder/` (16 3D-сцен Create Ponder); общий конфиг симуляции и MQTT — `core/ElnConfig` (`config/eln-common.toml`).

---

## 5. Дорожная карта портирования (Roadmap)
1. **Инициализация ForgeGradle 1.20.1:** настройка `build.gradle`, `gradle.properties`, `mods.toml`, `ElnMod.java`, `ModRegistries` и `JUnit 5`.
2. **Ядро симуляции (`sim/`, `solver/`):** перенос `PhysicalConstant`, `Simulator`, `mna/`, `ElectricalLoad`, `ThermalLoad`, базовых процессов и покрытие unit-тестами JUnit 5.
3. **Базовая инфраструктура мира:** узловая модель `node/`, базовые кабели (проводник + рендер), `BlockEntity`, мультиметр для измерения напряжения/тока/температуры.
4. **Источники и хранение энергии:** генераторы (угольный/тепловой), аккумуляторы, трансформаторы, реле и защита от перегрузок.
5. **Потребители, автоматика и UI:** освещение, машины, логические элементы, экраны настройки (`MenuType` + `Screen`) и сетевая синхронизация.
   *Статус на 2027-01-01: этапы 1–5 и базовая часть этапа 6 выполнены (`sim/`, `solver/`, `node/`, `fluid/`, `mechanical/`, `gridnode/`, `lighting/`, `logic/`, `railroad/`, `advanced/`, `passives/`, `largemachines/`, `integration/`, `mqtt/`, `datagen/`, `perf/`, `gametest/`, 21 тематический GUI, 16 сцен Ponder, 43 статьи Wiki). Остаются инструменты игрока (`items/`, Issue #30) и расширенные датчики/аналоговая математика/радиосвязь (Issue #29). Актуальный список — GitHub Issues и [PORTING_STATUS.md](PORTING_STATUS.md).*
6. **Оптимизация и полировка:** профилирование TPS, `datagen` (рецепты/модели/лут), локализация (`ru_ru`, `en_us`), подготовка релиза.
