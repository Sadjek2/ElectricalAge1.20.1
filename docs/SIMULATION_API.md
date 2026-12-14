# Simulation API (`Simulator`, `RootSystem` и жизненный цикл узлов)

Документ фиксирует стабильный контракт ядра симуляции (`mods.eln.sim`, `mods.eln.sim.mna`) и правила подключения игровых устройств и смежных физических доменов в **ElectricalAge (1.20.1 Forge Port)**.

---

## 1. Статус стабильности API

| Слой / пакет | Статус | Правило для агентов |
|---|---|---|
| `mods.eln.sim.mna.*` (`RootSystem`, `SubSystem`, `Component`, `State`) | **Заморожен** | Стабильный MNA-решатель. Изменения только по отдельному согласованию и с регрессионными тестами. |
| `mods.eln.sim.Simulator`, `ElectricalLoad`, `ThermalLoad`, `ElectricalConnection`, `ThermalConnection`, `IProcess`, `destruct/` | **Заморожен** | Стабильный контракт оркестратора и базовых сущностей. |
| `mods.eln.node.WorldCircuitManager` | **Стабилен (в процессе перехода на `IElnElectricalNode`)** | Хранит постоянный `Simulator` на каждый загруженный `ServerLevel`. |
| `mods.eln.node.ElnNodeBlockEntity`, `ElnNodeKind` | **Переходный слой** | Временная монолитная реализация текущих базовых блоков; будет разделена через контракт `IElnElectricalNode`. |

---

## 2. Инициализация и шаг `Simulator` (`WorldCircuitManager`)

На каждый загруженный `ServerLevel` в `WorldCircuitManager` создаётся один постоянный экземпляр `Simulator`:
- `WorldCircuitManager.createSimulator(ElnConfig.getSimulationSettings())` (`callPeriod = TICK_DT_SECONDS = 0.05` с = 20 TPS; из секции `simulation` общего конфига `ElnConfig`: `electricalFrequency` по умолчанию `20.0` Гц -> `electricalPeriod = 0.05` с, `electricalInterSystemOverSampling = 50`, `thermalFrequency = 400.0` Гц -> `thermalPeriod = 0.0025` с), затем `simulator.init()`.
- При выгрузке измерения (`LevelEvent.Unload`) вызывается `simulator.stop()`, все узлы и рёбра очищаются.
- На каждом серверном тике (`TickEvent.LevelTickEvent`, `Phase.END`):
  1. `preSimulatorStep(dt)` для всех активных узлов (обновление состояния переключателей, генераторов, трансформаторов, нагрузки).
  2. `simulator.step()` — выполняет `slowPreProcessList`, подшаги `mna.step()` + `electricalProcessList`, быстрый и медленный (`0.05` с) тепловые шаги, `slowProcessList`, пакетный сброс `DestructionQueue`, и `slowPostProcessList`.
  3. `postSimulatorStep(dt)` для всех активных узлов (считывание напряжений/токов/температур, `Watchdog`-и, старение ламп, обновление `BlockState`, `setChanged()`).

---

## 3. Основные методы `Simulator`

### Электрическая сеть (`RootSystem`)
- `addElectricalLoad(State load)` / `removeElectricalLoad(State load)` — регистрация и удаление электрических узлов (`ElectricalLoad` наследует `VoltageStateLineReady`).
- `addElectricalComponent(Component c)` / `removeElectricalComponent(Component c)` — регистрация и удаление компонентов:
  - `Resistor`, `ResistorSwitch`, `VoltageSource`, `CurrentSource`, `PowerSource`, `Capacitor`, `Inductor`, `Delay`, `Transformer`, `ElectricalConnection`.
- `isRegistered(ElectricalLoad load)` — проверка наличия узла в `RootSystem`.

### Тепловая сеть
- `addThermalLoad(ThermalLoad load)` / `removeThermalLoad(ThermalLoad load)` — автоматическое распределение в быстрый или медленный список по `load.isSlow()`.
  - **Важно:** `ThermalLoad.temperatureCelsius` хранится **относительно окружающей среды** ($T_{abs} = T_{rel} + 20.0\,^\circ\text{C}$).
  - Нельзя напрямую соединять быстрый (`!isSlow()`) и медленный (`isSlow()`) `ThermalLoad` через `ThermalConnection` — это вызовет `IllegalArgumentException`.
- `addThermalConnection(ThermalConnection c)` / `removeThermalConnection(ThermalConnection c)` — тепловая связь между двумя узлами.
- `checkThermalLoad(rs, rp, c)` — проверка условия устойчивости явного интегрирования.

### Процессы (`IProcess`) и разрушения (`IDestructible`)
- `addElectricalProcess(IProcess p)` / `removeElectricalProcess(IProcess p)` — процессы, вызываемые после каждого `mna.step()`.
  - **Важно (oversampling):** при `electricalInterSystemOverSampling > 1` электрические подшаги выполняются многократно за один тик с `dt = electricalPeriod / overSampling`. Нельзя вызывать `ThermalLoad.movePowerTo(...)` напрямую из электрического процесса с полной мощностью — тепло будет умножено на число подшагов. Правильный паттерн: накапливать энергию потерь (`accumulatedLossEnergyJ += P * dt`) в электрическом процессе и передавать `accumulatedLossEnergyJ / dt` в `ThermalLoad` один раз за тик через `addThermalSlowProcess(...)` (так сделано в `MechanicalGeneratorCore`). Тесты нагрева обязаны проверяться на `Simulator(0.05, 0.05, 50, 0.0025)`, а не только на `overSampling = 1`.
- `addThermalFastProcess(IProcess p)` / `removeThermalFastProcess(IProcess p)` и `addThermalSlowProcess(IProcess p)` / `removeThermalSlowProcess(IProcess p)` — процессы нагрева/теплопередачи (например, `ElectricalLoadHeatThermalLoad`, `ResistorHeatThermalLoad`).
- `addSlowPreProcess(IProcess p)`, `addSlowProcess(IProcess p)`, `addSlowPostProcess(IProcess p)` (и парные `remove*`) — тиковые процессы (`0.05` с).
- `addToDestructableSet(IDestructible d)` — постановка разрушения в очередь `DestructionQueue` для одновременного выполнения в конце `simulator.step()`.

---

## 4. Подключение узла к сети и типовые схемы

### 4.1. Электрические порты и соединения
- Каждый контактный порт устройства — отдельный `ElectricalLoad` с заданным последовательным сопротивлением порта `load.setSerialResistance(R_s)`.
- Для проходных кабелей (2 соседа без разветвлений) включается `load.setCanBeSimplifiedByLine(true)` для линейной свёртки `Line` в `RootSystem`.
- Если порт может оставаться висящим (изолированным от земли), к нему подключается подтяжка `new Resistor(load, null).pullDown()` (`MnaConst.pullDown = 1e9 Ω`), чтобы матрица подсистемы не вырождалась.
- Соседние узлы соединяются через `ElectricalConnection(loadA, loadB)` с суммарным сопротивлением $R_{conn} = R_{s,A} + R_{s,B}$.

### 4.2. Типовые паттерны устройств
- **Кабель:** `ElectricalLoad` (`R_s = 0.0125 Ω`) + `ThermalLoad` (`setAsSlow()`, параметры из `ThermalLoadInitializer`) + `ElectricalLoadHeatThermalLoad` (с `limitTemperatureRate`) + `ThermalWatchdog` + `VoltageWatchdog`.
- **Двухполюсник с разрывом (рубильник/реле):** два независимых `ElectricalLoad` (`primaryLoad`, `secondaryLoad`), соединённых `ResistorSwitch`, и два независимых `VoltageWatchdog`.
- **Потребитель (лампа/машина):** `ElectricalLoad` + `Resistor(load, null)` (или `MnaConst.highImpedance` при отключении/перегорании).
- **Регулируемый источник мощности (генератор):** `PowerSource(name, primaryLoad)` напрямую на выходной порт (`setPower`, `setMaximums(maxV, maxI)`), при остановке — `setPower(0.0)` и `setMaximums(0.0, 0.0)`.
- **Силовой трансформатор:** `Transformer(primaryInternal, secondaryInternal)` (`V_secondary = ratio * V_primary`) + внешние порты `PORT_SERIES_RESISTANCE_OHM` + сопротивления обмоток + `pullDown()`, два независимых `VoltageWatchdog` и `ThermalWatchdog` (`TransformerCore`); первичный порт на `FACING.getOpposite()`, вторичный на `FACING`.
- **Реактивные элементы:** `Capacitor(pin, null)` / `Inductor` / `Transformer(primary, secondary)` сохраняют своё состояние в `Simulator` между тиками; при сохранении в мир ключевые величины (например, напряжение конденсатора) сериализуются в NBT и восстанавливаются в `attachToSimulator` / `load`.

---

## 5. Жизненный цикл узла в мире Minecraft

1. **Загрузка/постановка (`onLoad`):** узел регистрируется через `WorldCircuitManager.register(level, this)` → вызывается `attachToSimulator(sim)` и `rebuildNeighborConnections`.
2. **Каждый тик (`onLevelTick`):** `preSimulatorStep(dt)` → `simulator.step()` → `postSimulatorStep(dt)`.
3. **Поворот / смена `FACING` (`setBlockState`):** при изменении ориентации направленного блока вызывается `WorldCircuitManager.refreshConnections(level, this)`, который удаляет старые `ElectricalConnection` / `ThermalConnection` узла и пересоздаёт их по новым направлениям.
4. **Разрушение / выгрузка чанка (`setRemoved`, `onChunkUnloaded`):** вызывается `WorldCircuitManager.unregister(level, this)` → удаляются инцидентные связи и вызывается `detachFromSimulator(sim)`, удаляющий все `ElectricalLoad`, `ThermalLoad`, `Component` и `IProcess` из `Simulator` (без утечек памяти и фантомных нагрузок).

---

## 6. Целевой контракт `IElnElectricalNode` (для следующих устройств)

Чтобы новые устройства (аккумуляторы, реле, диоды, электропечи, трансформаторы) не модифицировали общий `ElnNodeBlockEntity` и `enum ElnNodeKind`, `WorldCircuitManager` переводится на интерфейс `IElnElectricalNode` (отдельный от визуального `IElnConnectable`):
- `canConnectInDirection(Direction dir)` — проверка допустимости физического соединения по грани;
- `getElectricalLoadForDirection(Direction dir)` — электрический порт для данного направления (или `null`);
- `getThermalLoad()` — тепловой порт узла (или `null`);
- `attachToSimulator(Simulator sim)` / `detachFromSimulator(Simulator sim)` — регистрация и полная очистка всех сущностей узла в `Simulator`;
- `preSimulatorStep(double dtSeconds)` / `postSimulatorStep(double dtSeconds)` — синхронизация параметров до шага и чтение результатов/защит после шага.

---

## 7. Стыковка со смежными доменами (`mechanical/`, `fluid/`, `ore/`)

- **Механика (`mechanical/`):** `ShaftNetwork` рассчитывает угловую скорость и кинетическую энергию вала в чистой Java 17 (без `Simulator`; тик сети дедуплицируется по `gameTime`). Стыковка с электрикой — через `IProcess` генератора (`MechanicalGeneratorCore`): с вала снимается `E_mech = E_elec / η`, разница уходит в `ThermalLoad` (закон сохранения энергии), `VoltageSource` выставляет напряжение пропорционально `rads` (`200 В` при `100 rad/s`).
- **Жидкости и теплообмен (`fluid/`):** изолированный расчёт потоков и теплоносителей; стыкуется с тепловой сетью через `ThermalLoad.movePowerTo(...)` / `ThermalLoad.moveEnergy(...)`.
- **Руды и материалы (`ore/`):** не взаимодействуют с `Simulator`; регистрируются через собственный `DeferredRegister` вне общего `ModRegistries.java`.
