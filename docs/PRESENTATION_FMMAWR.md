# Полная шпаргалка по проекту: ElectricalAge 1.20.1 (`FMMAWR`)

> Подробное техническое и презентационное руководство для защиты проекта: для чего создан мод, почему выбрана чистая Java 17, как устроены физика, крафты, 3D-модели и перенос с Minecraft 1.7.10 на 1.20.1, за что отвечает каждый из 43 пакетов и как проходит демонстрация на `/eln showcase`.

---

## 1. Вступительная речь (1–2 минуты)

> **Суть в одном предложении:**  
> *ElectricalAge 1.20.1* — это порт классического индустриально-образовательного мода *Electrical Age (ELN)* с Minecraft 1.7.10 на современную платформу **Minecraft 1.20.1 (Forge 47.3.0, Java 17)** с честной физической симуляцией электрических, тепловых, механических и жидкостных процессов.

### Зачем этот проект и в чём его отличие от обычных техномодов
- В большинстве индустриальных модов энергия (`FE` / `RF`) — это просто **условный счётчик**, который переливается по трубам без потерь напряжения, без сопротивления и без нагрева.
- В **ElectricalAge** расчёт ведётся в реальной **системе СИ**:
  - Напряжение $U$ (Вольт), сила тока $I$ (Ампер), сопротивление $R$ (Ом), мощность $P = U \cdot I$ (Ватт), энергия $E$ (Джоуль), температура $T$ (°C), угловая скорость $\omega$ (рад/с).
  - У каждого провода есть сопротивление — на длинной линии возникает **падение напряжения** (лампочка в конце длинного кабеля светит тусклее).
  - По закону Джоуля — Ленца ($P = I^2 R$) провода и приборы **нагреваются**, охлаждаются в окружающую среду, а при превышении тока или напряжения (`~1.3 × U_nom` или `>150 °C`) срабатывают предохранители, автоматы или разрушается сам блок.
  - Чтобы передавать большие мощности на расстояние, нужно повышать напряжение трансформаторами (`50 В -> 200 В -> 800 В -> 51.2 кВ` на ЛЭП) и понижать обратно у потребителя.

---

## 2. Технический разбор: Java 17, крафты и перенос с 1.7.10 на 1.20.1

### 2.1. Почему проект написан на чистой Java 17 (без Kotlin)
В оригинальном `ElectricalAge 1.7.10` код был смешан: **476** Java-файлов (~46.6k строк) и **332** Kotlin-файла (~49.1k строк). Перед началом портирования мы проанализировали исходники (`docs/ARCHITECTURE.md`) и приняли осознанное инженерное решение перенести всё на **чистую Java 17**:
1. **Отсутствие реальной привязки к Kotlin:** большая часть Kotlin-кода в 1.7.10 появилась из-за автоматической конвертации Java-to-Kotlin (J2K) — там не использовались корутины, `reified`-дженерики или сложный DSL, а всё математическое ядро симуляции (`sim/`) уже почти целиком было на Java (72 Java-файла против 12 Kotlin-файлов).
2. **Отказ от лишней рантайм-зависимости:** для работы Kotlin-мода на Forge 1.20.1 игрокам и серверу пришлось бы отдельно ставить **Kotlin for Forge**. Чистая Java 17 убрала эту зависимость и сделала `.jar` автономным.
3. **Современный синтаксис Java 17 и скорость сборки:** конструкции Java 17 (`record` для DTO и моделей вроде `WikiPage` / `MachineRecipe`, `switch`-выражения, `EnumMap`, `var`) позволили писать компактный и строгий код без накладных расходов компиляции смешанного Java+Kotlin проекта в Gradle.

### 2.2. Как реализованы крафты, теги добычи и рецепты станков
В 1.7.10 все рецепты регистрировались императивно в коде (`CraftingRecipes.kt`). В 1.20.1 мы перешли на **декларативную систему Forge Data Generation** + собственные рецепты станков:
1. **Forge DataGenerator (`mods.eln.datagen`, `./gradlew runData`):**
   - `ElnDataGenerators` подписывается на `GatherDataEvent` и запускает 3 генератора:
     - `ElnRecipeProvider` — генерирует JSON-рецепты выживания (верстак и печь) для кабелей, генераторов, трансформаторов, станков, светильников, тепловых турбин, ЛЭП, логических элементов, ЖД и апгрейдов печи.
     - `ElnBlockTagsProvider` — автоматически собирает теги `eln:machines`, `eln:ores` и подключает их к ванильному `minecraft:mineable/pickaxe` (чтобы все блоки корректно добывались киркой).
     - `ElnLootTableProvider` — генерирует таблицы лута (выпадение блоков при разрушении).
   - Итог генерации: **221** готовый JSON-файл в `src/generated/resources/` (подключаются как ресурсный слой в `build.gradle`).
2. **Рецепты промышленных станков (`MachineRecipes`, `MachineRecipe`):**
   - Отдельный слой переработки для 4 типов механизмов: `MACERATOR` (дробитель, удвоение руд), `COMPRESSOR` (компрессор), `PLATE_MACHINE` (прокатный станок — используется и электрическими станками 50/200 В, и механическим вальным станком `RollingShaftMachine`), `MAGNETIZER` (намагничиватель).
   - Все рецепты `MachineRecipes` автоматически экспортируются в **JEI** (`ElnJeiPlugin`, `ElnMachineRecipeCategory`) с отображением катализаторов.

### 2.3. Как происходил перенос с Minecraft 1.7.10 на 1.20.1 (таблица миграции)
Между 1.7.10 и 1.20.1 изменились практически все API Minecraft/Forge, поэтому перенос выполнялся не механическим копированием, а **вертикальными срезами с полной заменой устаревших подсистем**:

| Подсистема | Как было в 1.7.10 | Как реализовано в порте 1.20.1 |
|---|---|---|
| **Регистрация** | Статические поля + `GameRegistry` | Модульные `DeferredRegister` (`*Registries.java`), подключаемые одной строкой в `ElnMod.java` (изоляция от merge-конфликтов) |
| **Сетевой обмен** | `S3FPacketCustomPayload` + `DataInputStream` | Типизированный `SimpleChannel` (`ElnNetwork` + доменные пакеты для экранов и настроек) |
| **Инвентари и GUI** | `IInventory` + `GuiHandler` | Forge Capabilities (`IItemHandler`), `AbstractContainerMenu` (`MenuType`) и `AbstractContainerScreen` |
| **Жидкости и энергия** | Собственные обёртки 1.7.10 | Forge Fluid API (`IFluidHandler`, 5 жидкостей, `PreciseFluidTank` с дробным аккумулятором) + `ForgeCapabilities.ENERGY` (`FeConverter`) |
| **3D-модели и рендер** | Прямые вызовы `GL11` и самописный парсер `Obj3D` | Стандартные JSON/OBJ-модели Forge (`"loader": "forge:obj"`), перенос через Python-конвертер `scripts/port_obj_model.py` (центровка на хитбокс, `.mtl`, отображение в руке/GUI) + `BlockEntityRenderer` с `PoseStack` (провисание проводов ЛЭП по катенарии, вращение валов) |
| **Узлы мира** | Монолитная иерархия `NodeBase` / `SixNode` | Контракт `IElnElectricalNode` + постоянный `Simulator` на каждый `ServerLevel` в `WorldCircuitManager` |
| **Сборка и моды-библиотеки** | Отдельные `.jar`-зависимости | Gradle 8.8 + ForgeGradle 6 + `jarJar` (упаковка `Ponder` и `Flywheel` внутрь `eln-1.20.1-0.1.0-all.jar`) |

---

## 3. Архитектура и карта всех 43 пакетов `mods.eln`

Ключевой архитектурный принцип: **математическое ядро симулятора полностью изолировано от API Minecraft и Forge** — его можно запускать и тестировать в чистом Java-окружении за миллисекунды.

- **Слой 1 — Чистое математическое и физическое ядро (без `net.minecraft.*`):**
  - `sim/mna/` — модифицированный метод узловых потенциалов (**MNA**): `RootSystem`, `SubSystem`, компоненты `Resistor`, `ResistorSwitch`, `VoltageSource`, `CurrentSource`, `PowerSource` (эквивалент Тевенина), `Capacitor`, `Inductor`, `Delay`, `Transformer`.
  - `sim/` — оркестратор `Simulator`, `ElectricalLoad`, `ThermalLoad`, `ElectricalConnection`, `ThermalConnection`, защиты `ValueWatchdog` (`VoltageWatchdog`, `ThermalWatchdog`), `DestructionQueue`.
  - `solver/` — парсер и вычислитель выражений `Equation` (операторы, тригонометрия, ПИД-регулятор, RC-фильтр, RS-триггер, интегратор, кривая заряда батареи).
- **Слой 2 — Мост с миром Minecraft:**
  - `node/` (`WorldCircuitManager`, `IElnElectricalNode`, `ElnNodeBlockEntity`), `core/` (`ElnMod`, `ModRegistries`, `ElnConfig`, `ElnCommand`, `ElnShowcaseBuilder`), `network/`, `menu/`.
- **Слой 3 — Игровые модули (`*Registries.java`):**
  - **Кабели, коммутация и защита:** `cable/`, `blocks/`, `breaker/`, `fuse/`, `relaydiode/`, `passives/`, `transformer/`, `gridnode/`.
  - **Генерация и хранение:** `solar/`, `capacitor/`, `battery/`, `storagebattery/`, `thermal/`, `cooling/`.
  - **Механика и жидкости:** `mechanical/`, `largemachines/`, `fluid/`.
  - **Производство, освещение, ЖД:** `ore/`, `furnace/`, `machines/`, `advanced/`, `lighting/`, `railroad/`, `ghost/`, `entity/`.
  - **Автоматика, интеграции и UI:** `redstoneio/`, `sensors/`, `logic/`, `integration/` (JEI, Jade, FE), `mqtt/`, `items/`, `sound/`, `client/`, `client/ponder/` (15 3D-сцен), `wiki/` (42 статьи).
  - **Инфраструктура качества:** `datagen/`, `perf/` (`/eln perf`), `gametest/` (`WorldCircuitGameTests`).

---

## 4. Как устроена физика внутри (главные формулы и решения)

1. **Один шаг симулятора за тик мира (`0.05` с = 20 TPS):**
   - `WorldCircuitManager` в `TickEvent.LevelTickEvent (END)` вызывает `preSimulatorStep(dt)` → `simulator.step()` (`50` электрических подшагов + быстрый `400 Гц` и медленный `20 Гц` тепловые шаги + `DestructionQueue`) → `postSimulatorStep(dt)`.
2. **Топология соединений и нагрев кабеля:**
   - Сопротивление каждого соединения равно сумме портов: $R_{conn} = R_{s,A} + R_{s,B}$.
   - Для стандартного медного кабеля 50 В: $R_s = 0.0125\ \Omega$ ($R_{conn} = 0.025\ \Omega$), $C_{th} \approx 3.323\ \text{Дж/К}$, $\tau = 30\ \text{с}$, предел $+150\,^\circ\text{C}$ (абс. = $+130\,^\circ\text{C}$ к $20\,^\circ\text{C}$ среды).
   - **Фикс `oversampling = 50`:** потери энергии в подшагах накапливаются в `accumulatedLossEnergyJ += P * dt` и сбрасываются в `ThermalLoad` один раз за тик, чтобы нагрев не умножался в 50 раз.
3. **Эквивалент Тевенина (`PowerSource`):**
   - Генератор вычисляет $(U_{th}, R_{th})$ подключённой цепи и задаёт напряжение так, чтобы отдать целевую мощность $P$:
     $$U = \frac{\sqrt{U_{th}^2 + 4 \cdot P \cdot R_{th}} + U_{th}}{2}$$
     с ограничением по $U_{max}$ и $I_{max}$.
4. **Механика валов (`ShaftNetwork`) и жидкости (`PreciseFluidTank`):**
   - Энергия вала: $E = \frac{1}{2} m \omega^2$; предел `250 рад/с`; слияние валов с разницей скоростей $|\omega_a - \omega_b| > 50 - 0.1 \cdot \max(\omega_a, \omega_b)$ вызывает взрыв.
   - `PreciseFluidTank` хранит дробный остаток `fixupMb`, чтобы не терять топливо при расходе меньше `1 мБ/тик`.

---

## 5. Мой вклад как ведущего разработчика (`FMMAWR` — 65 коммитов)

1. **Каркас мода и первый рабочий срез:** `ElnMod`, `ModRegistries`, `ElnNetwork`, `/eln`, `MultimeterItem`, базовая цепь (`CopperCable`, `DcGenerator`, `SwitchBlock`, `LampBlock`), 6-стороннее настенное крепление кабелей.
2. **Физические защиты, конфиг и 3D-ассеты:** `ValueWatchdog`, `DestructionQueue`, теплопроводность, старение ламп, `ElnConfig` (`config/eln-common.toml`), Python-конвертер `.obj`/`.mtl` из 1.7.10 (`scripts/port_obj_model.py`).
3. **Ключевые подсистемы:** `FuelGenerator` 50/200 В, `SolarPanel` (4 тира), `PowerCapacitor`, `BatteryCharger`, `ElectricalBreaker`, `ShaftNetwork` + `MechanicalGenerator`, `fluid/` (`FluidTank`/`FluidPipe`/5 жидкостей), `gridnode/` (опоры ЛЭП), `cable/` и `passives/`, `advanced/` (дуговая печь 800 В, фабрикатор, автошахтёр, турель, телепортер), `largemachines/` (крупные турбины 10 кВт, `grid_switch`, `grid_transformer`).
4. **Инфраструктура, обучение и презентация:** упаковка `Ponder` + `Flywheel` в `.jar` (`Jar-in-Jar`), 15 3D-гайдов `Create Ponder`, `DataGenerator`, `/eln perf` и команда **`/eln showcase`** (7-стендовая выставка).

*(Соразработчик `heck43` отвечал за приборные экраны GUI в едином стиле, инженерный справочник Wiki на 42 статьи, интеграции JEI/Jade/FE/MQTT, логику/датчики/освещение/ЖД и аудит физики.)*

---

## 6. Сценарий демонстрации на защите (`./gradlew runClient` + `/eln showcase`)

1. В плоском мире введите `/eln showcase` — появится площадка из 7 стендов:
   - **1 (Базовая цепь 50 В):** пощёлкайте `SwitchBlock`, замерьте V/A/W/°C **мультиметром**.
   - **2 (Тепло и жидкости):** `HeatFurnace -> ThermalCable -> HeatTurbine -> ThermalHeatExchanger + FluidTank/FluidPipe`.
   - **3 (Солнце, АКБ, защита):** солнечные панели, зарядник, `StorageBattery`, `PowerCapacitor`, `FuseHolder`, `Diode`.
   - **4 (Механика и станки):** `CrankableShaft -> Flywheel -> Tachometer -> MechanicalGenerator` и станки 50 В.
   - **5 (ЛЭП и 200–800 В):** протяните провод ВВ-кабелем между `UtilityPole` и `TransmissionTower`, покажите `VoltageTransformer` и дуговую печь `800 В`.
   - **6 (Логика 0–5 В и датчики):** `SignalTrimmer`, `DaylightSensor`, вентили `AND`/`NOT`/`OSCILLATOR` и `RedstoneOutput` -> лампа.
   - **7 (Свет, Ж/Д и интеграции):** `LampSupply`, светильники, рельсы с `UnderTrackPower`/`OverheadLines`, `FeConverter` и `MqttEnergyMeter`.
2. Удерживайте **`W`** на любом блоке в инвентаре — запустится пошаговый 3D-гайд **Ponder**.
3. В чате выполните `/eln perf` (замеры тика) и `/eln eval 50*2` (решатель формул).

---

## 7. Ответы на частые вопросы преподавателя

1. **«Почему не использовали Kotlin, как в оригинале 1.7.10?»** — Kotlin там был результатом автоконвертации J2K без корутин, а `sim/` уже был на Java; переход на чистую Java 17 убрал зависимость от Kotlin for Forge и упростил сборку.
2. **«Как реализованы рецепты и крафты?»** — Верстак/печь/лут/теги генерируются декларативно через Forge `DataGenerator` (`./gradlew runData`, `221` файл в `src/generated/resources/`), а рецепты переработки — через `MachineRecipes` с автоэкспортом в JEI.
3. **«Что было самым сложным при переносе с 1.7.10 на 1.20.1?»** — Полная смена API рендера и блоков (от `GL11` и `Obj3D` к `forge:obj` с центровкой геометрии, `PoseStack` и `BlockEntityRenderer`), разделение монолитного `SixNode` через контракт `IElnElectricalNode` и калибровка физики при `oversampling = 50`.
4. **«Как вы избегаете падения TPS на сервере?»** — Линейная свёртка проводов (`Line`), пересборка матрицы MNA только при смене топологии, кэширование поиска `Fluid` в `FluidPipe` и встроенный профилировщик `/eln perf`.
5. **«Как проверяется корректность работы?»** — `78` наборов / `465` unit-тестов JUnit 5 на чистой Java + серверные интеграционные `Forge GameTests` (`WorldCircuitGameTests`) + проверка паритета ключей локализации `L10nParityTest`.
