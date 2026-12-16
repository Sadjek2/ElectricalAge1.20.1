# Полный анализ кода и функций проекта ElectricalAge (1.20.1 & 1.7.10)

Единый справочный документ, описывающий **каждый файл, класс и функцию** в текущем порте под **Minecraft 1.20.1** (`src/`, `scripts/`), подробный разбор **подсистемы предметов** (зона ответственности по предметам) и полный индекс **всех 808 исходных файлов, 1201 класса и 6665 функций** референсного проекта **ElectricalAge 1.7.10** (`reference/eln-1.7.10/src/main`).

---

## Оглавление
1. [Часть 1. Текущий код порта Minecraft 1.20.1 (`src/` и `scripts/`)](#часть-1-текущий-код-порта-minecraft-1201-src-и-scripts)
2. [Часть 2. Подсистема предметов в оригинале 1.7.10 (`item/` и `ItemRegistration.kt`)](#часть-2-подсистема-предметов-в-оригинале-1710-item-и-itemregistrationkt)
3. [Часть 3. Полный справочник всех пакетов, классов и функций 1.7.10](#часть-3-полный-справочник-всех-пакетов-классов-и-функций-1710)

---

## Часть 1. Текущий код порта Minecraft 1.20.1 (`src/` и `scripts/`)

> **Примечание (актуальность):** описание ниже относится к раннему этапу порта (только `solver/`). С тех пор в `dev` добавлены `sim/`, `sim/mna/`, `node/`, `blocks/` и модульные пакеты `battery/`, `breaker/`, `capacitor/`, `furnace/`, `mechanical/`, `ore/`, `redstoneio/`, `relaydiode/`, `solar/`, `sound/`, `transformer/`, `wiki/`, `core/ElnConfig`. Актуальный список файлов — в `docs/ARCHITECTURE.md` (раздел 4) и `CHANGELOG.md`; детальный разбор новых пакетов в этот справочник не вносился.

На текущем этапе в ветке `dev` портированы точка входа мода, чистое математическое ядро `solver/` (без зависимостей от Minecraft/Forge), модульные тесты JUnit 5 и скрипты настройки окружения.

### 1.1. Точка входа и тесты

#### `src/main/java/mods/eln/ElnMod.java`
Главный класс мода с аннотацией `@Mod(ElnMod.MOD_ID)`.
- `ElnMod.MOD_ID` — идентификатор мода `"eln"`.
- `ElnMod.LOGGER` — SLF4J-логгер мода (`LogUtils.getLogger()`).
- `ElnMod()` — конструктор: получает `modEventBus` из `FMLJavaModLoadingContext`, регистрирует экземпляр на `MinecraftForge.EVENT_BUS` и логирует инициализацию мода.

#### `src/test/java/mods/eln/SmokeTest.java`
Базовый smoke-тест JUnit 5.
- `modIdMatchesExpected()` — проверяет, что `ElnMod.MOD_ID` равен `"eln"`.

#### `src/test/java/mods/eln/solver/EquationTest.java`
Модульные тесты парсера и вычислителя уравнений `Equation`.
- `parse(String expr, ISymbole... symbols)` — вспомогательный метод: создаёт `Equation`, настраивает операторы по умолчанию, добавляет символы и компилирует выражение `expr`.
- `evaluatesArithmeticAndPrecedence()` — проверяет арифметику (`+`, `-`, `*`, `/`), скобки и счётчик стоимости `getOperatorCount()`.
- `evaluatesUnaryNegationAndConstants()` — проверяет унарный минус и константы `pi` / `PI`.
- `evaluatesMathAndTrigFunctions()` — проверяет `sin`, `cos`, `asin`, `acos`, `abs`, `pow`, `mod`, `min`, `max`.
- `evaluatesLogicComparisonsAndIf()` — проверяет `>`, `<`, `=`, `^` (XOR/не равно), `&`, `|`, `!` и `if(cond, a, b)`.
- `evaluatesScaleFunction()` — проверяет линейное масштабирование `scale(x, inMin, inMax, outMin, outMax)`.
- `evaluatesSymbolsAndTracksUsage()` — проверяет динамические символы `ISymbole`, `ConstSymbole` и отслеживание использования `isSymboleUsed(...)`.

### 1.2. Пакет `mods.eln.solver` (чистое Java-ядро вычисления выражений)

#### Интерфейсы и базовые узлы
- **`IValue.java`** — функциональный интерфейс узла дерева выражений:
  - `getValue()` — возвращает текущее скалярное значение `double`.
- **`ISymbole.java`** (наследует `IValue`) — именованный символ/переменная:
  - `getName()` — возвращает имя переменной в формуле.
- **`ConstSymbole.java`** (реализует `ISymbole`) — именованная константа:
  - `ConstSymbole(String name, double value)` — конструктор.
  - `getValue()` — возвращает фиксированное значение.
  - `getName()` — возвращает имя символа.
- **`Constant.java`** (реализует `IValue`) — числовой литерал в дереве выражения:
  - `Constant(double value)` — конструктор.
  - `getValue()` — возвращает значение литерала.
- **`IOperator.java`** (наследует `IValue`) — узел оператора или функции:
  - `setOperator(IValue[] values)` — привязывает массив операндов-аргументов.
  - `getRedstoneCost()` — возвращает условную «стоимость» оператора для логических схем.
- **`OperatorAB.java`** (реализует `IOperator`) — абстрактный базовый класс бинарных операторов (`a`, `b`):
  - `setOperator(IValue[] values)` — сохраняет `values[0]` в `a` и `values[1]` в `b`.
- **`ISolverProcess.java`** — функциональный интерфейс для операторов, зависящих от времени:
  - `process(double deltaTime)` — обновляет внутреннее состояние оператора за шаг времени `deltaTime`.
- **`ISolverState.java`** — чистый Java-контракт сохранения/загрузки состояния (без привязки к Minecraft NBT):
  - `readState(StateStore store, String prefix)` — загружает состояние из `StateStore`.
  - `writeState(StateStore store, String prefix)` — сохраняет состояние в `StateStore`.
  - Вложенный интерфейс `StateStore`: `getDouble(key)`, `putDouble(key, value)`, `getBoolean(key)`, `putBoolean(key, value)`.

#### Мапперы токенов (`IOperatorMapper`)
- **`IOperatorMapper.java`**:
  - `newOperator(String key, int depthDelta, List<Object> args, int argOffset)` — пытается распознать оператор в позиции `argOffset` и свернуть токены списка `args`.
  - `instantiate(Class<? extends IOperator> operatorClass)` — статический фабричный метод создания экземпляра оператора через конструктор без аргументов.
- **`OperatorMapperA.java`** — унарный префиксный оператор (`-x`, `!x`):
  - `newOperator(...)` — проверяет, что слева нет `IValue`, а справа есть `IValue`, создаёт оператор и заменяет пару токенов.
- **`OperatorMapperAB.java`** — бинарный инфиксный оператор (`a + b`, `a * b` и т.д.):
  - `newOperator(...)` — проверяет `IValue` слева и справа, сворачивает 3 токена в один узел `IOperator`.
- **`OperatorMapperBracket.java`** — скобки `( expr )`:
  - `newOperator(...)` — при `depthDelta == -1` сворачивает `(`, `IValue`, `)` в узел `Equation.Bracket`.
- **`OperatorMapperFunc.java`** — вызов функции `name(arg1, ..., argN)`:
  - `newOperator(...)` — проверяет синтаксис функции и аргументов, создаёт `IOperator`.
  - `isFuncReady(List<Object> list, int argOffset)` — проверяет наличие `(`, аргументов `IValue`, разделителей `,` и закрывающей `)`.
  - `removeFuncTokens(List<Object> list, int offset)` — удаляет поглощённые токены вызова функции из списка.

#### Главный класс парсера и операторы (`Equation.java`)
- **Методы `Equation`**:
  - `setUpDefaultOperatorAndMapper()` — регистрирует стандартные приоритеты операторов (`0..5`) и разделители `+-*&|/^,()<>=!`.
  - `addMapper(int priority, IOperatorMapper mapper)` — добавляет пользовательский маппер на указанный приоритет.
  - `addSymbol(Collection<? extends ISymbole>)` / `addSymbol(ISymbole)` — регистрирует переменные/символы.
  - `getIterationLimit()` / `setIterationLimit(int)` — лимит итераций свёртки токенов (по умолчанию `100`).
  - `getOperatorCount()` — суммарная редстоун-стоимость операторов.
  - `getRoot()` / `isValid()` — возвращает корневой узел `IValue` и признак успешного разбора.
  - `isSymboleUsed(ISymbole)` — проверяет, встречалось ли имя символа в токенах.
  - `preProcess(String expression)` — сбрасывает состояние, удаляет пробелы, токенизирует, подставляет литералы/символы и сворачивает дерево.
  - `tokenize(String exp)` — разбивает строку на идентификаторы/числа и разделители.
  - `resolveLiteralsAndSymbols(LinkedList<Object> tokens)` — заменяет строковые токены на `ISymbole` или `Constant`.
  - `findSymbol(String name)` — ищет символ по имени в `symbolList`.
  - `parseNumberOrConstant(String str)` — распознаёт `PI`/`pi` или `Double.parseDouble`.
  - `reduceTokens(LinkedList<Object> tokens)` — поэтапно сворачивает самые глубокие скобки и приоритетные операторы, собирая `processList`, `stateList` и `operatorCount`.
  - `tryMapOperator(...)` — перебирает мапперы текущего приоритета.
  - `getDepthMax(List<Object> list)` — вычисляет максимальную глубину вложенности скобок.
  - `getValue()` — возвращает текущее значение выражения без шага времени.
  - `getValue(double deltaT)` — обновляет все `ISolverProcess` на `deltaT` и возвращает значение корня.
  - `readState(StateStore, String)` / `writeState(StateStore, String)` — сериализует все `ISolverState`-узлы.
- **Вложенные классы операторов и функций `Equation`**:
  - `OperatorA` — базовый унарный оператор (`setOperator`).
  - Сравнения и логика: `Eguals` (`=`, порог `> 0.5`), `NotEguals` (`^`), `Bigger` (`>`), `Smaller` (`<`), `And` (`&`), `Or` (`|`), `Not` (`!`, `1 - a`), `If` (`if(c, t, f)`).
  - Арифметика и математика: `Add` (`+`), `Sub` (`-`), `Mul` (`*`), `Div` (`/`), `Mod` (`mod`), `Inv` (`-a`), `Bracket` (`(a)`), `Abs`, `Sin`, `Cos`, `Asin`, `Acos`, `Pow`, `Min`, `Max`, `Scale` (`scale(x, inMin, inMax, outMin, outMax)`).
  - Состояния и управление (реализуют `ISolverState` / `ISolverProcess`):
    - `Ramp` — линейное ограничение скорости изменения (slew-rate limiter).
    - `Integrator` / `IntegratorMinMax` — интегратор с опциональными границами `[min, max]`.
    - `Derivator` — дифференциатор (`(input - prev) / time`).
    - `Pid` / `PidMinMax` — ПИД-регулятор (`target`, `feedback`, `P`, `I`, `D`, опционально `min`, `max`).
    - `Rs` — RS-триггер с приоритетом сброса.
    - `RC` — RC-фильтр первого порядка (`rc(input, tau)`).
    - `BatteryCharge` — оценка процента заряда батареи по напряжению (с настраиваемой кривой `setVoltageCurve` / `resetDefaultVoltageCurve`).

### 1.3. Скрипты окружения (`scripts/`)
- **`scripts/setup.ps1`** — PowerShell-скрипт подготовки среды для Windows:
  - `Write-Step(Message)` — выводит заголовок шага.
  - `Test-Command(Name)` — проверяет наличие команды в `PATH`.
  - `Install-WithWinget(PackageId, DisplayName)` — устанавливает недостающий инструмент через `winget` (если не задан `-CheckOnly`).
  - Последовательно проверяет: Git, JDK 17, Python 3, GitHub CLI (`gh`), клонирует референс `age-series/ElectricalAge` (`23a0d986`) в `reference/eln-1.7.10/` и запускает `gradlew.bat test --no-daemon`.
- **`scripts/setup.sh`** — аналогичный Bash-скрипт для Linux/macOS: проверяет `git`, `java`, `python3`, `gh`, разворачивает `reference/eln-1.7.10/` и запускает `./gradlew test --no-daemon`.

---

## Часть 2. Подсистема предметов в оригинале 1.7.10 (`item/` и `ItemRegistration.kt`)

Эта часть описывает **каждый класс и каждую функцию**, относящиеся к предметам Minecraft в оригинальном ElectricalAge 1.7.10 (наша целевая зона для портирования в `items/`).

### 2.1. Энергетический интерфейс предметов и балансировка в инвентаре
- **`IItemEnergyBattery.java`** (`java/mods/eln/item/electricalinterface/IItemEnergyBattery.java`):
  Общий интерфейс для всех заряжаемых предметов (батареи, конденсаторы, электроинструменты, электроброня, переносные лампы, сканер руд).
  - `setEnergy(ItemStack stack, double value)` — записывает заряд (в джоулях) в NBT.
  - `getEnergy(ItemStack stack)` — возвращает текущий заряд.
  - `getEnergyMax(ItemStack stack)` — максимальная ёмкость предмета.
  - `getChargePower(ItemStack stack)` — максимальная мощность зарядки (Вт).
  - `getDischagePower(ItemStack stack)` — максимальная мощность разрядки (Вт).
  - `getPriority(ItemStack stack)` — приоритет передачи энергии (`2` — батареи, `1` — конденсаторы, `0` — потребители: броня/инструменты/лампы/сканер).
  - `electricalItemUpdate(ItemStack stack, double time)` — периодический тик предмета (раз в `0.5` сек).
- **`ItemEnergyInventoryProcess.java`** (`java/mods/eln/item/electricalinterface/ItemEnergyInventoryProcess.java`):
  Серверный процесс, каждые `0.5` сек балансирующий энергию между `IItemEnergyBattery`-предметами в броне и основном инвентаре каждого игрока.
  - `addExclusion(Object o, double timeout)` / `isExcluded(Object o)` — временное исключение предмета из автозарядки (например, во время использования).
  - `process(double time)` — обходит всех игроков, собирает предметы с `IItemEnergyBattery`, вызывает `electricalItemUpdate`, и переливает энергию от предметов с большим `priority` к предметам с меньшим `priority` (либо заряжает до максимума при включённом `infinitePortableBattery`).
  - `getElement(List<Element>, int priority)` / `getMin(List<Element>)` / `getMax(List<Element>)` — поиск элементов по приоритету.

### 2.2. Носимые батареи, инструменты, броня, лампы и сканер (`item/electricalitem/`)
- **`BatteryItem.kt`** — переносные батареи и конденсаторы (`Portable Battery`, `Portable Battery Pack`, `Portable Condensator`, `Portable Condensator Pack`):
  - `setParent(item, damage)` — регистрирует предмет и добавляет его в `Data.addPortable(...)` (внутриигровая вики).
  - `getDefaultNBT()` — инициализирует `energy = 0.0`.
  - `addInformation(...)` — добавляет в тултип мощность зарядки/разрядки и текущий заряд в `J` и `%`.
  - `getEnergy` / `setEnergy` / `getEnergyMax` / `getChargePower` / `getDischagePower` / `getPriority` / `electricalItemUpdate` — реализация `IItemEnergyBattery`.
  - `shouldUseRenderHelper` / `handleRenderType` / `renderItem` — в инвентаре отрисовывает полоску заряда поверх иконки (`UtilsClient.drawEnergyBare`).
- **`ElectricalArmor.kt`** — электрическая броня (**E-Coal** шлем, нагрудник, поножи, ботинки):
  - `getProperties(...)` — вычисляет поглощение урона в зависимости от текущего заряда (`min(1.0, energy / ratioMaxEnergy) * ratioMax`).
  - `getArmorDisplay(...)` — количество отображаемых иконок брони в HUD.
  - `damageArmor(...)` — списывает `damage * energyPerDamage` (`500 J` за 1 ед. урона) вместо прочности.
  - `getIsRepairable` / `hasColor` / `getItemEnchantability` — запрещает починку, покраску и зачарование.
  - `getNbt` / `getPowerOn` / `setPowerOn` — работа с NBT-тегами.
  - `addInformation(...)` — тултип мощности зарядки и заряда.
  - Методы `IItemEnergyBattery`: `getEnergy`, `setEnergy`, `getEnergyMax`, `getChargePower`, `getDischagePower` (`0.0`), `getPriority` (`0`), `electricalItemUpdate`.
- **`ElectricalTool.kt`** — базовый класс электроинструментов:
  - `onEntitySwing(...)` — обработка взмаха инструментом.
  - `onBlockDestroyed(...)` — списывает энергию за разрушение блока.
  - `subtractEnergyForBlockBreak(stack, block)` — расчёт расхода энергии по твёрдости блока.
  - `getStrength(stack)` — скорость копания (зависит от заряда и состояния `powerOn`).
  - `getDefaultNBT()` / `getPowerOn` / `setPowerOn` — состояние питания инструмента.
  - `addInformation(...)` — тултип параметров и заряда.
  - Реализация `IItemEnergyBattery` + `shouldUseRenderHelper` / `handleRenderType` / `renderItem` (полоска заряда).
- **`ElectricalPickaxe.kt`** — электробур/кирка (наследует `ElectricalTool`):
  - `setParent`, `addInformation`, `getStrVsBlock` — настройка эффективности по блокам.
  - `onItemRightClick` / `getConservative` / `setConservative` — переключение режима (например, 3x3 или бережный/обычный режим).
  - `onBlockDestroyed` — логика разрушения блоков с учётом режима.
- **`ElectricalAxe.kt`** — электротопор (наследует `ElectricalTool`), содержит вложенные классы `TreeCapitation`, `BlockSwapper`, `SwapCandidate`:
  - `setParent`, `addInformation`, `getStrVsBlock`, `onBlockDestroyed` — рубка дерева и расход энергии.
  - `onItemRightClick` / `getCapitation` / `setCapitation` — переключение режима рубки всего дерева сразу (TreeCapitation).
  - `process(time)` / `addBlockSwapper(...)` / `tick()` — поэтапная рубка дерева без лагов.
- **`LampItem.kt`** — базовый класс переносного источника света:
  - `getLightState`, `getRange`, `getLight`, `onUpdate` — управление освещением вокруг игрока.
- **`ElectricalLampItem.kt`** — электрический фонарь (наследует `LampItem`, реализует `IItemEnergyBattery`):
  - `setParent`, `getRange`, `getLight`, `getDefaultNBT`, `getLightState`, `setLightState`, `getLightLevel`, `onItemRightClick` — переключение режимов яркости/включения ПКМ.
  - `addInformation`, `putEnergy`, `isFull`, методы `IItemEnergyBattery`, рендер индикатора заряда (`renderItem` и др.).
- **`PortableOreScannerItem.kt`** — **X-Ray Scanner** (переносной сканер руд, реализует `IItemEnergyBattery`):
  - `onUpdate`, `onItemRightClick`, `onBlockStartBreak`, `onDroppedByPlayer` — запуск сканирования, расчёт энергии, сброс состояния.
  - `getDefaultNBT`, `getEnergy`/`setEnergy`, `getState`/`setState`, `getCounter`/`setCounter`, `getDamage`/`setDamage` — управление состоянием сканера.
  - `generate(world, posX, posY, posZ, alphaY, alphaX)` — сканирует блоки в конусе обзора и строит карту руд.
  - `noiseRand()`, `draw(...)`, `updateColorMapping()`, `from(type)` — отрисовка 3D/HUD-проекции найденных руд.

### 2.3. Регуляторы, компоненты, кабели и служебные предметы (`item/`)
- **Регуляторы (`item/regulator/`)**:
  - `IRegulatorDescriptor.java` (`RegulatorType`) — `getType()`, `applyTo(RegulatorProcess, workingPoint, P, I, D)` — интерфейс модулей регулирования.
  - `RegulatorAnalogDescriptor.java` — аналоговый ПИД-регулятор (`getType`, `applyTo`).
  - `RegulatorOnOffDescriptor.java` — двухпозиционный релейный регулятор (`getType`, `applyTo`).
  - `RegulatorSlot.java` — `isItemValid(ItemStack)` — слот GUI, принимающий только регуляторы.
- **Инструменты настройки и взаимодействия**:
  - `IConfigurable.java` — `readConfigTool`, `writeConfigTool` — контракт устройств, поддерживающих копирование настроек.
  - `ConfigCopyToolDescriptor.java` — инструмент копирования настроек: `onItemUse` (ПКМ по блоку/узлу для чтения/записи конфигурации), а также методы переноса кабелей/дескрипторов/стаков (`readCableType`, `writeCableType`, `readGenDescriptor`, `writeGenDescriptor`, `readVanillaStack`, `writeVanillaStack` и вспомогательные `acceptsStack`, `newStackOfSize`).
  - `IInteract.java` — `interact(EntityPlayerMP, ItemStack, byte param)` — интерфейс предметного взаимодействия с сервером.
  - `BrushDescriptor.kt` — кисть для окраски кабелей/блоков: `getName`, `setParent`, `getColor`, `getLife`, `setLife`, `getDefaultNBT`, `addInformation`, `use`, `handleRenderType`, `shouldUseRenderHelper`, `renderItem`.
  - `ItemMovingHelper.java` — утилита перемещения предметов между инвентарём игрока и устройством (`move`, `syncItemInSlot`, `syncEntireInventory`, `acceptsStack`, `newStackOfSize`).
  - `LampSlot.java` — `isItemValid(ItemStack)` — слот GUI для лампочек.
- **Дескрипторы компонентов, апгрейдов и материалов**:
  - `BasicComponents.kt` — базовые электронные компоненты: `SiliconWafer`, `Transistor`, `Thermistor`, `NibbleMemory`, `ArithmeticLogicUnit`.
  - `FerromagneticCoreDescriptor.java` — ферромагнитный сердечник: `applyTo(ElectricalLoad)`, `addInformation`.
  - `HeatingCorpElement.java` — нагревательный элемент: `applyTo(ElectricalResistor)`, `applyTo(ElectricalLoad)`, `applyTo(RegulatorThermalLoadToElectricalResistor)`, `addInformation`.
  - `LampDescriptor.kt` — лампочка (накаливания/LED/галогенная): `setParent`, `getLifeInTag`, `setLifeInTag`, `getDefaultNBT`, `newItemStack`, `applyTo(Resistor)`, `addInformation`, `serializeConfig`, `deserialize`.
  - `ElectricalFuseDescriptor.kt` — плавкий предохранитель: `renderItem`, `setParent`.
  - `FuelBurnerDescriptor.kt` — топливная горелка: `powerForType`, `pitchForType`, `getDescriptor`, `addInformation`.
  - `CombustionChamber.java` — камера сгорания (`addInformation`).
  - `ThermalIsolatorElement.kt` — теплоизолятор (`addInformation`).
  - `OverHeatingProtectionDescriptor.java` — защита от перегрева (`addInformation`).
  - `OverVoltageProtectionDescriptor.java` — защита от перенапряжения (`addInformation`).
  - `SolarTrackerDescriptor.java` — солнечный трекер для панелей (`addInformation`).
  - `ElectricalDrillDescriptor.java` — буровая головка (`addInformation`).
  - `MiningPipeDescriptor.java` — буровая труба (`setParent`).
  - `MachineBoosterDescriptor.java` — ускоритель/бустер для машин.
  - `CaseItemDescriptor.kt` — корпуса устройств (`addInformation`).
  - `EntitySensorFilterDescriptor.java` — фильтр для датчика сущностей: `glColor()`, `glColor(intensity)`, `glInverseColor(intensity)`.
  - `CopperCableDescriptor.java`, `DielectricItem.java`, `GraphiteDescriptor.java`, `OreScanner.java`, `TreeResin.java`, `GenericItemUsingDamageDescriptorResource.java` (`setParent`), `GenericItemUsingDamageDescriptorUpgrade.kt` (`setParent`).
  - Простые инструменты без особой логики: `ItemAxeEln.java`, `ItemPickaxeEln.java`.

### 2.4. Регистрация предметов (`registration/ItemRegistration.kt`)
В `ItemRegistration.kt` все предметы разделены по тематическим функциям регистрации (включая `registerPortableItem`, `registerECoalArmor`, `registerTool`, регистрацию кабелей, компонентов, ламп, предохранителей, апгрейдов и рудных/механических деталей).

---

## Часть 3. Полный справочник всех пакетов, классов и функций 1.7.10

Ниже приведён автоматически извлечённый из исходников `reference/eln-1.7.10/src/main` полный каталог всех пакетов, файлов, классов и методов/функций.

> **Статистика референса 1.7.10:** `808` файлов, `1201` объявлений классов/интерфейсов/объектов, `6628` методов/функций.

### Пакет `mods.eln` (7 файлов)
Корневые точки входа мода (`Eln.java`, `CommonProxy`, `ClientProxy`, `CreativeTab`, `SharedItemStack`), глобальные реестры и инициализация.

- **`java/mods/eln/CommonProxy.java`** — классы: `CommonProxy`
  - Функции: `registerRenderers()`
- **`java/mods/eln/Eln.java`** — классы: `Eln`
  - Функции: `getSmallRs()`, `applySmallRs(NbtElectricalLoad aLoad)`, `applySmallRs(Resistor r)`, `findItemStack(String name, int stackSize)`, `preInit(FMLPreInitializationEvent event)`, `modsLoaded(FMLPostInitializationEvent event)`, `registerCraftingRecipes()`, `load(FMLInitializationEvent event)`, `postInit(FMLPostInitializationEvent event)`, `onServerStopped(FMLServerStoppedEvent ev)`, `onServerStart(FMLServerAboutToStartEvent ev)`, `onServerStarting(FMLServerStartingEvent ev)`, `LVP()`, `MVP()`, `HVP()`, `VVP()`, `regenOreScannerFactors()`, `updateCreativeTabIcons()`, `setTabIcon(CreativeTabs tab, ItemStack stack)`, `stack(Item item, int damage)`, `meta(int group, int subId)`, `textureHook(TextureStitchEvent.Post event)`, `isDevelopmentRun()`
- **`java/mods/eln/GuiHandler.java`** — классы: `GuiHandler`
  - Функции: `getNodeEntity(World world, int x, int y, int z)`
- **`java/mods/eln/Other.java`** — классы: `Other`
  - Функции: `check()`, `getWattsToEu()`, `getWattsToOC()`, `getWattsToRf()`
- **`kotlin/mods/eln/Achievements.kt`** — классы: `Achievements`
  - Функции: `init()`
- **`kotlin/mods/eln/PacketHandler.kt`** — классы: `PacketHandler`
  - Функции: `onServerPacket(event: ServerCustomPacketEvent)`, `packetRx(stream: DataInputStream, manager: NetworkManager, player: EntityPlayer)`, `packetNewClient(@Suppress("UNUSED_PARAMETER")`, `packetServerInfo(stream: DataInputStream, @Suppress("UNUSED_PARAMETER")`, `packetDestroyUuid(stream: DataInputStream, @Suppress("UNUSED_PARAMETER")`, `packetPlaySound(stream: DataInputStream, @Suppress("UNUSED_PARAMETER")`, `packetOpenLocalGui(stream: DataInputStream, @Suppress("UNUSED_PARAMETER")`, `packetForNode(stream: DataInputStream, @Suppress("UNUSED_PARAMETER")`, `packetForClientNode(stream: DataInputStream, @Suppress("UNUSED_PARAMETER")`, `packetNodeSingleSerialized(stream: DataInputStream, @Suppress("UNUSED_PARAMETER")`, `packetPlayerKey(stream: DataInputStream, @Suppress("UNUSED_PARAMETER")`
- **`kotlin/mods/eln/ServerKeyHandler.kt`** — классы: `KeyState`, `ServerKeyHandler`
  - Функции: `get(name: String)`, `set(name: String, state: Boolean)`

### Пакет `mods.eln.block` (1 файлов)
Базовые блоки Minecraft (руды, машины, прозрачные/шестисторонние блоки).

- **`kotlin/mods/eln/block/ArcClayBlock.kt`** — классы: `ArcClayBlock`, `ArcMetalBlock`, `ArcMetalItemBlock`, `ArcClayItemBlock`
  - Функции: `registerBlockIcons(iconRegister: IIconRegister)`, `getIcon(side: Int, damage: Int)`, `registerBlockIcons(iconRegister: IIconRegister)`, `getIcon(side: Int, damage: Int)`

### Пакет `mods.eln.cable` (3 файлов)
Рендер и геометрия кабелей (3D-отрисовка, соединения по сторонам, цветовая маркировка).

- **`kotlin/mods/eln/cable/CableRender.kt`** — классы: `CableRender`
  - Функции: `connectionType(entity: NodeBlockEntity, connectedSide: LRDUMask, side: Direction)`, `connectionType(element: SixNodeElementRender, side: Direction)`, `drawNode(cable: CableRenderDescriptor, connection: LRDUMask, connectionType: CableRenderType?)`
- **`kotlin/mods/eln/cable/CableRenderDescriptor.kt`** — классы: `CableRenderDescriptor`
  - Функции: `bindCableTexture()`
- **`kotlin/mods/eln/cable/CableRenderType.kt`** — классы: `CableRenderType`, `class`

### Пакет `mods.eln.client` (9 файлов)
Клиентская часть: HUD, рендеры, обработчики ввода, модели и визуальные эффекты.

- **`java/mods/eln/client/ClientPacketHandler.java`** — классы: `ClientPacketHandler`
  - Функции: `onClientPacket(ClientCustomPacketEvent event)`
- **`java/mods/eln/client/ClientProxy.java`** — классы: `ClientProxy`
  - Функции: `registerRenderers()`
- **`java/mods/eln/client/ConnectionListener.java`** — классы: `ConnectionListener`
  - Функции: `onConnectedToServerEvent(ClientConnectedToServerEvent event)`, `onDisconnectedFromServerEvent(ClientDisconnectionFromServerEvent event)`, `tick(ClientTickEvent event)`
- **`java/mods/eln/client/FrameTime.java`** — классы: `FrameTime`
  - Функции: `init()`, `stop()`, `get2()`, `getNotCaped2()`, `tick(RenderTickEvent event)`
- **`java/mods/eln/client/IUuidEntity.java`** — классы: `IUuidEntity`
  - Функции: `isAlive()`, `kill()`
- **`java/mods/eln/client/SoundLoader.java`** — классы: `SoundLoader`
  - Функции: `getTrackCount(String name)`
- **`java/mods/eln/client/VersionCheckerHandler.java`** — классы: `VersionCheckerHandler`
  - Функции: `getInstance()`, `tick(ClientTickEvent event)`, `run()`
- **`kotlin/mods/eln/client/ClientKeyHandler.kt`** — классы: `ElectricalAgeKey`, `ClientKeyHandler`
  - Функции: `onKeyInput(event: KeyInputEvent?)`, `setState(name: String, state: Boolean)`
- **`kotlin/mods/eln/client/UuidManager.kt`** — классы: `UuidManager`
  - Функции: `add(uuid: ArrayList<Int>, e: IUuidEntity)`, `tick(event: TickEvent.ClientTickEvent)`, `kill(uuid: Int)`

### Пакет `mods.eln.config` (1 файлов)
Конфигурация мода (`Config.kt` — коэффициенты мощности, генерации руд, лимиты симуляции).

- **`kotlin/mods/eln/config/ConfigHandler.kt`** — классы: `ConfigHandler`
  - Функции: `loadConfig(eln: Eln)`

### Пакет `mods.eln.craft` (1 файлов)
Рецепты крафта (`CraftingRecipes.kt`) для верстака, печей и машин.

- **`kotlin/mods/eln/craft/CraftingRecipes.kt`** — классы: `CraftingRecipes`
  - Функции: `itemCrafting()`, `findItemStack(name: String)`, `firstExistingOre(vararg oreNames: String)`, `checkRecipe()`, `recipeExists(stack: ItemStack?)`, `craftBrush()`, `recipeGround()`, `recipeElectricalSource()`, `recipeElectricalCable()`, `recipeThermalCable()`, `recipeLampSocket()`, `recipeLampSupply()`, `recipePowerSocket()`, `recipePassiveComponent()`, `recipeSwitch()`, `recipeElectricalRelay()`, `recipeWirelessSignal()`, `recipeChips()`, `recipeTransformer()`, `recipeHeatFurnace()`, `recipeTurbine()`, `recipeBattery()`, `recipeGridDevices(oreNames: HashSet<String>)`, `recipeElectricalFurnace()`, `recipeSixNodeMisc()`, `recipeAutoMiner()`, `recipeWindTurbine()`, `recipeFuelGenerator()`, `recipeSolarPanel()`, `recipeThermalDissipatorPassiveAndActive()`, `recipeGeneral()`, `recipeHeatingCorp()`, `recipeRegulatorItem()`, `recipeLampItem()`, `recipeProtection()`, `recipeCombustionChamber()`, `recipeFerromagneticCore()`, `recipeIngot()`, `recipeDust()`, `addShapelessRecipe(output: ItemStack, vararg params: Any)`, `recipeElectricalMotor()`, `recipeSolarTracker()`, `recipeDynamo()`, `recipeWindRotor()`, `recipeMeter()`, `recipeElectricalDrill()`, `recipeOreScanner()`, `recipeMiningPipe()`, `recipeTreeResinAndRubber()`, `recipeRawCable()`, `recipeGraphite()`, `recipeBatteryItem()`, `recipeElectricalTool()`, `recipeECoal()`, `recipePortableCapacitor()`, `recipeMiscItem()`, `recipeMacerator()`, `recipeArcFurnace()`, `recipeMaceratorModOres()`, `recipeMaceratorModOre(f: Float, inputName: String, outputName: String, outputCount: Int)`, `recipePlateMachine()`, `recipeCompressor()`, `recipeMagnetizer()`, `recipeFuelBurnerItem()`, `recipeFurnace()`, `recipeElectricalSensor()`, `recipeThermalSensor()`, `recipeTransporter()`, `recipeTurret()`, `recipeMachine()`, `recipeElectricalGate()`, `recipeElectricalRedstone()`, `recipeElectricalEnvironmentalSensor()`, `recipeElectricalVuMeter()`, `recipeElectricalBreaker()`, `recipeFuses()`, `recipeElectricalGateSource()`, `recipeElectricalDataLogger()`, `recipeSixNodeCache()`, `recipeElectricalAlarm()`, `recipeElectricalAntenna()`, `recipeBatteryCharger()`, `recipeEggIncubator()`, `recipeEnergyConverter()`, `recipeComputerProbe()`, `recipeArmor()`, `addRecipe(output: ItemStack, vararg params: Any)`, `recipeTool()`, `recipeDisplays()`, `registerReplicator()`, `registerElectricMinecart()`, `recipeChristmas()`

### Пакет `mods.eln.entity` (7 файлов)
Сущности мода (например, вагонетки, лучи/частицы, специальные entity).

- **`java/mods/eln/entity/ConfigurableAiWander.java`** — классы: `ConfigurableAiWander`
  - Функции: `shouldExecute()`, `continueExecuting()`, `startExecuting()`
- **`java/mods/eln/entity/ReplicatorCableAI.java`** — классы: `ReplicatorCableAI`, `PreSimCheck`
  - Функции: `shouldExecute()`, `continueExecuting()`, `updateTask()`, `isElectricalCableInteresting(ElectricalCableElement c)`, `getCable()`, `timeRemoverRemove()`, `timeRemoverAdd()`, `process(double time)`
- **`java/mods/eln/entity/ReplicatorEntity.java`** — классы: `ReplicatorEntity`
  - Функции: `attackEntityAsMob(Entity e)`, `updateAITick()`, `eatElectricity(double e)`, `applyEntityAttributes()`, `isAIEnabled()`, `getLivingSound()`, `getHurtSound()`, `getDeathSound()`, `getDropItemId()`, `dropFewItems(boolean par1, int par2)`, `getCreatureAttribute()`, `writeEntityToNBT(NBTTagCompound nbt)`, `readEntityFromNBT(NBTTagCompound nbt)`
- **`java/mods/eln/entity/ReplicatorHungryAttack.java`** — классы: `ReplicatorHungryAttack`
  - Функции: `shouldExecute()`
- **`java/mods/eln/entity/ReplicatorModel.java`** — классы: `ReplicatorModel`
  - Функции: `render(Entity entity, float f, float f1, float f2, float f3, float f4, float f5)`, `setRotation(ModelRenderer model, float x, float y, float z)`
- **`java/mods/eln/entity/ReplicatorPopProcess.java`** — классы: `ReplicatorPopProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/entity/ReplicatorRender.java`** — классы: `ReplicatorRender`
  - Функции: `getEntityTexture(Entity entity)`, `doRender(Entity par1Entity, double par2, double par4, double par6, float par8, float par9)`

### Пакет `mods.eln.eventhandlers` (2 файлов)
Обработчики событий Forge/FML (тики, взаимодействие игрока, смерть/дроп).

- **`java/mods/eln/eventhandlers/ElnFMLEventsHandler.java`** — классы: `ElnFMLEventsHandler`
  - Функции: `onCraft(ItemCraftedEvent e)`
- **`java/mods/eln/eventhandlers/ElnForgeEventsHandler.java`** — классы: `ElnForgeEventsHandler`
  - Функции: `openGuide(GuiOpenEvent e)`

### Пакет `mods.eln.fluid` (11 файлов)
Жидкости и трубные/жидкостные системы (вода, пар, топливо, теплоносители).

- **`java/mods/eln/fluid/ElementFluidHandler.java`** — классы: `ElementFluidHandler`
  - Функции: `setFilter(Fluid[] whitelist)`, `getHeatEnergyPerMilliBucket()`, `setHeatEnergyPerMilliBucket(Fluid fluid)`, `fill(ForgeDirection from, FluidStack resource, boolean doFill)`, `drain(ForgeDirection from, FluidStack resource, boolean doDrain)`, `drain(ForgeDirection from, int maxDrain, boolean doDrain)`, `canFill(ForgeDirection from, Fluid fluid)`, `canDrain(ForgeDirection from, Fluid fluid)`, `getTankInfo(ForgeDirection from)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/fluid/ElnItemBlock.java`** — классы: `ElnItemBlock`
- **`kotlin/mods/eln/fluid/BlockElnFluid.kt`** — классы: `BlockElnFluid`
  - Функции: `registerBlockIcons(iconRegister: IIconRegister)`, `getIcon(side: Int, meta: Int)`
- **`kotlin/mods/eln/fluid/BucketHandler.kt`** — классы: `BucketHandler`
  - Функции: `onBucketFill(event: FillBucketEvent)`, `fillCustomBucket(world: World, pos: MovingObjectPosition)`
- **`kotlin/mods/eln/fluid/ElementSidedFluidHandler.kt`** — классы: `ElementSidedFluidHandler`
  - Функции: `setFluidWhitelist(direction: ForgeDirection, fluidWhitelist: List<Fluid>)`, `addFluidWhitelist(direction: ForgeDirection, fluidWhitelist: Fluid)`, `getFluidType(direction: ForgeDirection)`, `getCapacity(direction: ForgeDirection)`, `getFluidAmount(direction: ForgeDirection)`, `fill(from: ForgeDirection?, resource: FluidStack?, doFill: Boolean)`, `canFill(from: ForgeDirection?, fluid: Fluid?)`, `getTankInfo(from: ForgeDirection?)`, `drain(from: ForgeDirection?, resource: FluidStack?, doDrain: Boolean)`, `drain(from: ForgeDirection?, maxDrain: Int, doDrain: Boolean)`, `fractionalDrain(from: ForgeDirection, demand: Double)`, `canDrain(from: ForgeDirection?, fluid: Fluid?)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`
- **`kotlin/mods/eln/fluid/ElnFluidRegistry.kt`** — классы: `class`
- **`kotlin/mods/eln/fluid/FluidRegistration.kt`** — классы: _без объявления класса_
  - Функции: `registerElnFluids()`
- **`kotlin/mods/eln/fluid/FuelRegistry.kt`** — классы: `FuelRegistry`
  - Функции: `fluidListToFluids(fluidNames: Array<String>)`, `heatEnergyPerMilliBucket(fuelName: String)`, `heatEnergyPerMilliBucket(fluid: Fluid?)`
- **`kotlin/mods/eln/fluid/PreciseElementFluidHandler.kt`** — классы: `PreciseElementFluidHandler`
  - Функции: `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `drain(demand: Double)`, `drainEnergy(energy: Double)`
- **`kotlin/mods/eln/fluid/PreciseElementSidedFluidHandler.kt`** — классы: `PreciseElementSidedFluidHandler`
  - Функции: `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `drain(direction: ForgeDirection, demand: Double)`, `drainEnergy(direction: ForgeDirection, energy: Double)`
- **`kotlin/mods/eln/fluid/TankData.kt`** — классы: `TankData`
  - Функции: `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `toString()`

### Пакет `mods.eln.generic` (12 файлов)
Базовые обобщённые классы-обёртки для предметов, блоков, контейнеров, дескрипторов и брони.

- **`java/mods/eln/generic/CreativeTabPopulator.java`** — классы: `CreativeTabPopulator`
  - Функции: `register(GenericItemBlockUsingDamage<?> item)`, `register(GenericItemUsingDamage<?> item)`, `addEntries(CreativeTabs tab, List list)`
- **`java/mods/eln/generic/GenericCreativeTab.java`** — классы: `GenericCreativeTab`
  - Функции: `setIcon(ItemStack stack)`, `getTabIconItem()`, `getIconItemStack()`, `displayAllReleventItems(List list)`
- **`java/mods/eln/generic/GenericItemBlock.java`** — классы: `GenericItemBlock`
  - Функции: `getIconFromDamage(int par1)`, `getTextureFile()`, `getMetadata(int damageValue)`, `getItemNameIS(ItemStack itemstack)`
- **`java/mods/eln/generic/GenericItemBlockUsingDamage.java`** — классы: `GenericItemBlockUsingDamage`
  - Функции: `setDefaultElement(Descriptor descriptor)`, `doubleEntry(int src, int dst)`, `addDescriptor(int damage, Descriptor descriptor)`, `addWithoutRegistry(int damage, Descriptor descriptor)`, `getDescriptor(int damage)`, `getDescriptor(ItemStack itemStack)`, `getIconFromDamage(int damage)`, `getTextureFile()`, `getItemNameIS(ItemStack itemstack)`, `getItemStackDisplayName(ItemStack par1ItemStack)`, `getUnlocalizedName(ItemStack par1ItemStack)`, `getIconFromDamage(int damage)`, `registerIcons(IIconRegister iconRegister)`, `getSubItems(Item itemID, CreativeTabs tabs, List list)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `onEntityItemUpdate(EntityItem entityItem)`, `onItemUseFirst(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float hitX, float hitY, float hitZ)`, `applyDefaultTab(int damage, Descriptor descriptor)`, `setCreativeTabForGroup(int group, CreativeTabs tab)`
- **`java/mods/eln/generic/GenericItemBlockUsingDamageDescriptor.java`** — классы: `GenericItemBlockUsingDamageDescriptor`
  - Функции: `getByName(String name)`, `setDefaultIcon(String name)`, `getDefaultNBT()`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List<String> list, boolean par4)`, `addRealismContext(List<String> list)`, `updateIcons(IIconRegister iconRegister)`, `getIcon()`, `getName(ItemStack stack)`, `setParent(Item item, int damage)`, `newItemStack(int size)`, `newItemStack()`, `checkSameItemStack(ItemStack stack)`, `getDescriptor(ItemStack stack)`, `getDescriptor(ItemStack stack, Class extendClass)`, `onEntityItemUpdate(EntityItem entityItem)`, `onItemUseFirst(ItemStack stack, EntityPlayer player)`, `setCreativeTab(CreativeTabs creativeTab)`, `getCreativeTab()`, `hideFromCreative()`, `isHidden()`
- **`java/mods/eln/generic/GenericItemUsingDamage.java`** — классы: `GenericItemUsingDamage`
  - Функции: `setDefaultElement(Descriptor descriptor)`, `addWithoutRegistry(int damage, Descriptor descriptor)`, `addElement(int damage, Descriptor descriptor)`, `getDescriptor(int damage)`, `getDescriptor(ItemStack itemStack)`, `onItemRightClick(ItemStack s, World w, EntityPlayer p)`, `getIconFromDamage(int damage)`, `getTextureFile()`, `getItemNameIS(ItemStack itemstack)`, `getUnlocalizedNameInefficiently(ItemStack par1ItemStack)`, `getUnlocalizedName(ItemStack par1ItemStack)`, `getItemStackDisplayName(ItemStack par1ItemStack)`, `getIconFromDamage(int damage)`, `registerIcons(IIconRegister iconRegister)`, `getSubItems(Item itemID, CreativeTabs tabs, List list)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float vx, float vy, float vz)`, `onEntitySwing(EntityLivingBase entityLiving, ItemStack stack)`, `onBlockStartBreak(ItemStack itemstack, int X, int Y, int Z, EntityPlayer player)`, `onUpdate(ItemStack stack, World world, Entity entity, int par4, boolean par5)`, `func_150893_a(ItemStack stack, Block block)`, `canHarvestBlock(Block par1Block, ItemStack item)`, `onBlockDestroyed(ItemStack stack, World w, Block block, int x, int y, int z, EntityLivingBase entity)`, `onDroppedByPlayer(ItemStack item, EntityPlayer player)`, `applyDefaultTab(int damage, Descriptor descriptor)`, `setCreativeTabForGroup(int group, CreativeTabs tab)`
- **`java/mods/eln/generic/GenericItemUsingDamageDescriptorWithComment.java`** — классы: `GenericItemUsingDamageDescriptorWithComment`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/generic/GenericItemUsingDamageSlot.java`** — классы: `GenericItemUsingDamageSlot`
  - Функции: `isItemValid(ItemStack itemStack)`, `getSlotStackLimit()`, `getComment(List<String> list)`
- **`java/mods/eln/generic/IGenericItemUsingDamage.java`** — классы: `IGenericItemUsingDamage`
  - Функции: `getDescriptor(int damage)`, `getDescriptor(ItemStack itemStack)`
- **`java/mods/eln/generic/SharedItem.java`** — классы: `SharedItem`
  - Функции: `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `isValidArmor(ItemStack stack, int armorType, Entity entity)`, `getArmorTexture(ItemStack stack, Entity entity, int slot, int layer)`, `getArmorModel(EntityLivingBase entityLiving, ItemStack itemStack, int armorSlot)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getArmorDisplay(EntityPlayer player, ItemStack armor, int slot)`
- **`java/mods/eln/generic/genericArmorItem.java`** — классы: `genericArmorItem`, `ArmourType`
  - Функции: `getValue()`, `getArmorTexture(ItemStack stack, Entity entity, int slot, String layer)`
- **`kotlin/mods/eln/generic/GenericItemUsingDamageDescriptor.kt`** — классы: `GenericItemUsingDamageDescriptor`
  - Функции: `setDefaultIcon(name: String)`, `getDefaultNBT()`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `addRealismContext(list: List<*>?)`, `onItemRightClick(s: ItemStack, w: World, p: EntityPlayer)`, `getSubItems(list: MutableList<ItemStack>)`, `updateIcons(iconRegister: IIconRegister)`, `getName(stack: ItemStack)`, `setParent(item: Item?, damage: Int)`, `newItemStack(size: Int)`, `newItemStack()`, `hideFromCreative()`, `isHidden()`, `checkSameItemStack(stack: ItemStack?)`, `onItemUse(stack: ItemStack?, player: EntityPlayer?, world: World?, x: Int, y: Int, z: Int, side: Int, vx: Float, vy: Float, vz: Float)`, `handleRenderType(item: ItemStack?, type: ItemRenderType?)`, `shouldUseRenderHelper(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `renderItem(type: ItemRenderType?, item: ItemStack?, vararg data: Any?)`, `onUpdate(stack: ItemStack, world: World, entity: Entity, par4: Int, par5: Boolean)`, `getNbt(stack: ItemStack)`, `getStrVsBlock(stack: ItemStack, block: Block?)`, `onBlockDestroyed(stack: ItemStack, w: World, block: Block, x: Int, y: Int, z: Int, entity: EntityLivingBase)`, `onDroppedByPlayer(item: ItemStack, player: EntityPlayer?)`, `onEntitySwing(entityLiving: EntityLivingBase?, stack: ItemStack?)`, `onBlockStartBreak(itemstack: ItemStack?, x: Int, y: Int, z: Int, player: EntityPlayer?)`, `getByName(name: String?)`, `getDescriptor(stack: ItemStack?)`, `getDescriptor(stack: ItemStack?, extendClass: Class<*>)`

### Пакет `mods.eln.ghost` (6 файлов)
Система «призраков» (Ghost) — предпросмотр/размещение многоблочных структур и узлов.

- **`kotlin/mods/eln/ghost/GhostBlock.kt`** — классы: `GhostBlock`
  - Функции: `getItemDropped(p_149650_1_: Int, p_149650_2_: Random, p_149650_3_: Int)`, `addCollisionBoxesToList(world: World, x: Int, y: Int, z: Int, par5AxisAlignedBB: AxisAlignedBB, list: MutableList<*>, entity: Entity?)`, `getSelectedBoundingBoxFromPool(w: World, x: Int, y: Int, z: Int)`, `collisionRayTrace(world: World, x: Int, y: Int, z: Int, startVec: Vec3, endVec: Vec3)`, `isLadder(world: IBlockAccess, x: Int, y: Int, z: Int, entity: EntityLivingBase)`, `isOpaqueCube()`, `renderAsNormalBlock()`, `getRenderType()`, `getPickBlock(target: MovingObjectPosition, world: World, x: Int, y: Int, z: Int, player: EntityPlayer)`, `isBlockSolid(blockAccess: IBlockAccess, x: Int, y: Int, z: Int, side: Int)`, `breakBlock(world: World, x: Int, y: Int, z: Int, par5: Block, par6: Int)`, `onBlockActivated(world: World, x: Int, y: Int, z: Int, player: EntityPlayer, side: Int, vx: Float, vy: Float, vz: Float)`, `getElement(world: World?, x: Int, y: Int, z: Int)`, `getBlockHardness(par1World: World, par2: Int, par3: Int, par4: Int)`
- **`kotlin/mods/eln/ghost/GhostElement.kt`** — классы: `GhostElement`
  - Функции: `breakBlock()`, `onBlockActivated(entityPlayer: EntityPlayer?, side: Direction?, vx: Float, vy: Float, vz: Float)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`
- **`kotlin/mods/eln/ghost/GhostGroup.kt`** — классы: `GhostGroupElement`, `GhostGroup`
  - Функции: `addElement(x: Int, y: Int, z: Int)`, `addElement(x: Int, y: Int, z: Int, block: Block, meta: Int)`, `removeElement(x: Int, y: Int, z: Int)`, `addRectangle(x1: Int, x2: Int, y1: Int, y2: Int, z1: Int, z2: Int)`, `removeRectangle(x1: Int, x2: Int, y1: Int, y2: Int, z1: Int, z2: Int)`, `canBePloted(c: Coordinate)`, `canBePloted(world: World, x: Int, y: Int, z: Int)`, `plot(coordinate: Coordinate, observerCoordinate: Coordinate, UUID: Int)`, `erase(observerCoordinate: Coordinate?)`, `erase(observerCoordinate: Coordinate?, uuid: Int)`, `eraseGeo(coordinate: Coordinate)`, `newRotate(dir: Direction?)`, `newRotate(dir: Direction?, @Suppress("UNUSED_PARAMETER")`, `size()`
- **`kotlin/mods/eln/ghost/GhostManager.kt`** — классы: `GhostManager`
  - Функции: `clear()`, `init()`, `isDirty()`, `getGhost(coordinate: Coordinate?)`, `removeGhost(coordinate: Coordinate?)`, `addObserver(observer: GhostObserver)`, `getObserver(coordinate: Coordinate?)`, `removeObserver(coordinate: Coordinate?)`, `removeGhostAndBlockWithObserver(observerCoordinate: Coordinate?)`, `removeGhostAndBlockWithObserver(observerCoordinate: Coordinate?, uuid: Int)`, `removeGhostAndBlockWithObserverAndNotUuid(observerCoordinate: Coordinate?, uuid: Int)`, `removeGhostNode(c: Coordinate?)`, `removeGhostAndBlock(coordinate: Coordinate)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `loadFromNBT(nbt: NBTTagCompound?)`, `saveToNBT(nbt: NBTTagCompound, dim: Int)`, `unload(dimensionId: Int)`, `canCreateGhostAt(world: World, x: Int, y: Int, z: Int)`, `createGhost(coordinate: Coordinate, observerCoordinate: Coordinate, UUID: Int, block: Block? = Eln.ghostBlock, meta: Int = GhostBlock.tCube)`
- **`kotlin/mods/eln/ghost/GhostManagerNbt.kt`** — классы: `GhostManagerNbt`
  - Функции: `isDirty()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`
- **`kotlin/mods/eln/ghost/GhostObserver.kt`** — классы: `GhostObserver`
  - Функции: `ghostDestroyed(UUID: Int)`, `ghostBlockActivated(UUID: Int, entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`

### Пакет `mods.eln.gridnode` (11 файлов)
Высоковольтные ЛЭП и воздушные линии электропередач (опоры, провисающие провода).

- **`kotlin/mods/eln/gridnode/GridDescriptor.kt`** — классы: `GridDescriptor`
  - Функции: `draw(idealRenderingAngle: Float)`, `hasCustomIcon()`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `rotationIsFixed()`
- **`kotlin/mods/eln/gridnode/GridElement.kt`** — классы: `GridElement`
  - Функции: `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `onTryGridConnect(entityPlayer: EntityPlayer, stack: ItemStack, cable: ElectricalCableDescriptor, side: Direction)`, `initialize()`, `connectJob()`, `disconnectJob()`, `onBreakElement()`, `selfDestroy()`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `getGridElectricalLoad(side: Direction)`, `validLOS(@Suppress("UNUSED_PARAMETER")`, `canConnect(@Suppress("UNUSED_PARAMETER")`, `updateIdealRenderAngle()`, `networkSerialize(stream: DataOutputStream)`, `getCablePoint(side: Direction, i: Int)`, `getRenderCablePoint(side: Direction, i: Int)`, `writeVec(stream: DataOutputStream, sp: Vec3)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`
- **`kotlin/mods/eln/gridnode/GridLink.kt`** — классы: `GridLink`
  - Функции: `elementA()`, `elementB()`, `connect()`, `updateElement(e: GridElement)`, `disconnect()`, `links(a: GridElement, b: GridElement)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `selfDestroy()`, `onBreakElement()`, `getSide(gridElement: GridElement)`, `getOtherElement(gridElement: GridElement)`, `getElementFromCoordinate(coord: Coordinate?)`, `addLink(a: GridElement, b: GridElement, `as`: Direction, bs: Direction, cable: ElectricalCableDescriptor, cableLength: Int)`
- **`kotlin/mods/eln/gridnode/GridRender.kt`** — классы: `GridRender`
  - Функции: `draw()`, `drawCables()`, `readVec(stream: DataInputStream)`, `networkUnserialize(stream: DataInputStream)`, `cameraDrawOptimisation()`, `drawBox(from: Array<Vec3>, to: Array<Vec3>)`, `translate(start: Array<Vec3>, delta: Vec3)`, `spread(a: Vec3, b: Vec3)`, `negate(v: Vec3)`, `multiply(a: Vec3, b: Double)`, `getConnectionCatenary(start: Vec3, end: Vec3)`, `draw()`, `destroy()`
- **`kotlin/mods/eln/gridnode/GridSwitch.kt`** — классы: `GridSwitchDescriptor`, `GridSwitchElement`, `GridSwitchRender`
  - Функции: `draw(angle: Double, isInventory: Boolean = false)`, `rotationIsFixed()`, `hasCustomIcon()`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `process(time: Double)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `thermoMeterString(side: Direction)`, `multiMeterString(side: Direction)`, `initialize()`, `hasGui()`, `getGridElectricalLoad(side: Direction)`, `getRenderCablePoint(side: Direction, i: Int)`, `networkSerialize(stream: DataOutputStream)`, `getWaila()`, `getVolume()`, `networkUnserialize(stream: DataInputStream)`, `refresh(deltaT: Float)`, `draw()`
- **`kotlin/mods/eln/gridnode/electricalpole/ElectricalPoleDescriptor.kt`** — классы: `class`, `ElectricalPoleDescriptor`
  - Функции: `hasCustomIcon()`
- **`kotlin/mods/eln/gridnode/electricalpole/ElectricalPoleElement.kt`** — классы: `Transformer`, `ElectricalPoleElement`
  - Функции: `disconnectJob()`, `connectJob()`, `multiMeterString(side: Direction)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getGridElectricalLoad(side: Direction)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `initialize()`, `networkSerialize(stream: DataOutputStream)`
- **`kotlin/mods/eln/gridnode/electricalpole/ElectricalPoleRender.kt`** — классы: `ElectricalPoleRender`
  - Функции: `getVolume()`, `draw()`, `networkUnserialize(stream: DataInputStream)`, `refresh(deltaT: Float)`
- **`kotlin/mods/eln/gridnode/transformer/GridTransformerDescriptor.kt`** — классы: `GridTransformerDescriptor`
  - Функции: `rotationIsFixed()`, `hasCustomIcon()`
- **`kotlin/mods/eln/gridnode/transformer/GridTransformerElement.kt`** — классы: `GridTransformerElement`
  - Функции: `getConnectionMask(side: Direction, lrdu: LRDU)`, `disconnectJob()`, `connectJob()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getCablePoint(side: Direction, i: Int)`, `getGridElectricalLoad(side: Direction)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `networkSerialize(stream: DataOutputStream)`, `getLightOpacity()`
- **`kotlin/mods/eln/gridnode/transformer/GridTransformerRender.kt`** — классы: `GridTransformerRender`
  - Функции: `getVolume()`, `networkUnserialize(stream: DataInputStream)`, `refresh(deltaT: Float)`

### Пакет `mods.eln.gui` (26 файлов)
Графические интерфейсы (GUI), слоты, кнопки, ползунки, графики и осциллограммы.

- **`java/mods/eln/gui/GuiButtonEln.java`** — классы: `GuiButtonEln`
  - Функции: `setHelper(GuiHelper helper)`, `setObserver(IGuiObjectObserver observer)`, `idraw(int x, int y, float f)`, `getYMax()`, `ikeyTyped(char key, int code)`, `onMouseClicked()`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `idraw2(int x, int y)`, `translate(int x, int y)`, `setComment(int line, String comment)`, `clearComment()`
- **`java/mods/eln/gui/GuiCheckbox.java`** — классы: `GuiCheckbox`
  - Функции: `idraw(int x, int y, float f)`, `idraw2(int x, int y)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `translate(int x, int y)`, `getYMax()`
- **`java/mods/eln/gui/GuiContainerEln.java`** — классы: `GuiContainerEln`
  - Функции: `newHelper()`, `add(IGuiObject object)`, `initGui()`, `apply(GuiHelperContainer helper)`, `newGuiTextField(int x, int y, int width)`, `newGuiButton(int x, int y, int width, String name)`, `newGuiVerticalTrackBar(int x, int y, int width, int height)`, `newGuiVerticalTrackBarHeat(int x, int y, int width, int height)`, `newGuiVerticalProgressBar(int x, int y, int width, int height)`, `drawTexturedModalRectEln(int x, int y, int u, int v, int width, int height)`, `keyTyped(char key, int code)`, `mouseClicked(int x, int y, int code)`, `mouseMovedOrUp(int x, int y, int witch)`, `doesGuiPauseGame()`, `drawScreen(int x, int y, float f)`, `textFieldNewValue(GuiTextFieldEln textField, String value)`, `guiObjectEvent(IGuiObject object)`, `drawGuiContainerBackgroundLayer(float f, int mx, int my)`, `drawGuiContainerForegroundLayer(int mx, int my)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `drawString(int x, int y, String str)`, `drawString(int x, int y, int color, String str)`
- **`java/mods/eln/gui/GuiHelpText.java`** — классы: `GuiHelpText`
  - Функции: `getYMax()`, `idraw(int x, int y, float f)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `translate(int x, int y)`, `setComment(String[] comment)`, `setComment(int line, String comment)`, `idraw2(int x, int y)`
- **`java/mods/eln/gui/GuiHelper.java`** — классы: `GuiHelper`
  - Функции: `newGuiTextField(int x, int y, int width)`, `newGuiButton(int x, int y, int width, String name)`, `newGuiVerticalTrackBar(int x, int y, int width, int height)`, `newGuiVerticalTrackBarHeat(int x, int y, int width, int height)`, `newGuiVerticalProgressBar(int x, int y, int width, int height)`, `newGuiVerticalCustomValuesBar(int x, int y, int width, int height, Float[] values)`, `add(IGuiObject o)`, `remove(IGuiObject o)`, `flushRemove()`, `draw(int x, int y, float f)`, `drawTexturedModalRect(int x, int y, int u, int v, int width, int height)`, `drawRect(int x0, int y0, int x1, int y1, int color)`, `objectListCopy()`, `keyTyped(char key, int code)`, `mouseClicked(int x, int y, int code)`, `mouseMove(int x, int y)`, `mouseMovedOrUp(int x, int y, int witch)`, `drawString(int x, int y, int color, String str)`, `draw2(int x, int y)`, `drawHoveringText(List par1List, int x, int y, FontRenderer font)`, `drawGradientRect(int par1, int par2, int par3, int par4, int par5, int par6)`, `getHoveringTextWidth(List<String> comment, FontRenderer fontRenderer)`, `getHoveringTextHeight(List<String> comment, FontRenderer fontRenderer)`, `drawProcess(int x, int y, float value)`, `drawSlot(int x, int y)`
- **`java/mods/eln/gui/GuiHelperContainer.java`** — классы: `GuiHelperContainer`
  - Функции: `draw(int x, int y, float f)`
- **`java/mods/eln/gui/GuiLabel.java`** — классы: `GuiLabel`
  - Функции: `idraw(int x, int y, float f)`, `idraw2(int x, int y)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `translate(int x, int y)`, `getYMax()`
- **`java/mods/eln/gui/GuiScreenEln.java`** — классы: `GuiScreenEln`
  - Функции: `newHelper()`, `initGui()`, `newGuiTextField(int x, int y, int width)`, `newGuiButton(int x, int y, int width, String name)`, `newGuiVerticalTrackBar(int x, int y, int width, int height)`, `newGuiVerticalTrackBarHeat(int x, int y, int width, int height)`, `newGuiVerticalCustomValuesBar(int x, int y, int width, int height, Float[] values)`, `newGuiVerticalProgressBar(int x, int y, int width, int height)`, `keyTyped(char key, int code)`, `mouseClicked(int x, int y, int code)`, `mouseMovedOrUp(int x, int y, int witch)`, `doesGuiPauseGame()`, `drawScreen(int x, int y, float f)`, `textFieldNewValue(GuiTextFieldEln textField, String value)`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `drawString(int x, int y, String str)`, `drawString(int x, int y, int color, String str)`, `add(IGuiObject o)`, `remove(IGuiObject o)`
- **`java/mods/eln/gui/GuiTextFieldEln.java`** — классы: `GuiTextFieldEln`, `GuiTextFieldElnObserver`
  - Функции: `getYMax()`, `setObserver(GuiTextFieldElnObserver observer)`, `textFieldNewValue(GuiTextFieldEln textField, String value)`, `setComment(String[] comment)`, `setComment(int line, String comment)`, `setText(float value)`, `setText(int value)`, `setEnabled(boolean par1)`, `getEnabled()`, `textboxKeyTyped(char par1, int par2)`, `setFocused(boolean par1)`, `idraw(int x, int y, float f)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `idraw2(int x, int y)`, `translate(int x, int y)`, `getHeight()`, `setGuiObserver(IGuiObjectObserver iGuiObjectObserver)`
- **`java/mods/eln/gui/GuiVerticalProgressBar.java`** — классы: `GuiVerticalProgressBar`
  - Функции: `setValue(float newValue)`, `setColor(float r, float g, float b)`, `getYMax()`, `setComment(String[] comment)`, `idraw(int x, int y, float f)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `idraw2(int x, int y)`, `setComment(int line, String comment)`, `getValue()`, `translate(int x, int y)`
- **`java/mods/eln/gui/GuiVerticalTrackBar.java`** — классы: `GuiVerticalTrackBar`
  - Функции: `setVisible(boolean visible)`, `getYMax()`, `setObserver(IGuiObjectObserver observer)`, `setEnable(boolean enable)`, `stepLimit()`, `setStepIdMax(int stepIdMax)`, `setStepId(int stepId)`, `setValue(float value)`, `getValue()`, `mouseClicked(int x, int y, int which)`, `mouseMovedOrUp(int x, int y, int which)`, `setRange(float min, float max)`, `mouseMove(int x, int y)`, `imouseMove(int x, int y)`, `getCursorPosition()`, `getCursorPositionForValue(float value)`, `drawBase(float par1, int x, int y)`, `drawBare(float par1, int x, int y)`, `setComment(String[] comment)`, `setComment(int line, String comment)`, `idraw(int x, int y, float f)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMovedOrUp(int x, int y, int witch)`, `idraw2(int x, int y)`, `translate(int x, int y)`, `getStepId()`
- **`java/mods/eln/gui/GuiVerticalTrackBarHeat.java`** — классы: `GuiVerticalTrackBarHeat`
  - Функции: `drawBase(float par1, int x, int y)`
- **`java/mods/eln/gui/GuiVerticalVoltageSupplyBar.java`** — классы: `GuiVerticalVoltageSupplyBar`
  - Функции: `setNominalU(float nominalU)`, `setVoltage(float value)`, `setValue(float value)`, `setPower(float f)`
- **`java/mods/eln/gui/GuiVerticalWorkingZoneBar.java`** — классы: `GuiVerticalWorkingZoneBar`, `Zone`
  - Функции: `getYMax()`, `setEnabled(boolean b)`, `setValue(float value)`, `setMinMax(float min, float max)`, `addZone(float height, int color)`, `idraw(int x, int y, float f)`, `drawBare(float par1, int x, int y)`, `getYFromFactor(float factorY)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `translate(int x, int y)`, `setComment(String[] comment)`, `setComment(int line, String comment)`, `idraw2(int x, int y)`
- **`java/mods/eln/gui/HelperStdContainer.java`** — классы: `HelperStdContainer`
- **`java/mods/eln/gui/HelperStdContainerBig.java`** — классы: `HelperStdContainerBig`
  - Функции: `drawProcess(int x, int y, float value)`
- **`java/mods/eln/gui/HelperStdContainerSmall.java`** — классы: `HelperStdContainerSmall`
  - Функции: `drawProcess(int x, int y, float value)`
- **`java/mods/eln/gui/IGuiObject.java`** — классы: `IGuiObject`, `IGuiObjectObserver`
  - Функции: `idraw(int x, int y, float f)`, `idraw2(int x, int y)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `guiObjectEvent(IGuiObject object)`, `translate(int x, int y)`, `getYMax()`
- **`java/mods/eln/gui/IItemStackFilter.java`** — классы: `IItemStackFilter`
  - Функции: `tryItemStack(ItemStack itemStack)`
- **`java/mods/eln/gui/ISlotSkin.java`** — классы: `ISlotSkin`, `SlotSkin`
  - Функции: `getSlotSkin()`
- **`java/mods/eln/gui/ISlotWithComment.java`** — классы: `ISlotWithComment`
  - Функции: `getComment(List<String> list)`
- **`java/mods/eln/gui/ItemStackFilter.java`** — классы: `ItemStackFilter`
  - Функции: `OreDict(String name)`, `tryItemStack(ItemStack itemStack)`
- **`java/mods/eln/gui/SlotFilter.java`** — классы: `SlotFilter`
  - Функции: `isItemValid(ItemStack itemStack)`, `getSlotStackLimit()`
- **`kotlin/mods/eln/gui/GuiVerticalCustomValuesBar.kt`** — классы: `GuiVerticalCustomValuesBar`
  - Функции: `logarithmicScale(startDecade: Int, steps: Int)`, `getValue()`, `setValue(value: Float)`
- **`kotlin/mods/eln/gui/SlotWithSkin.kt`** — классы: `SlotWithSkin`
  - Функции: `getSlotSkin()`
- **`kotlin/mods/eln/gui/SlotWithSkinAndComment.kt`** — классы: `SlotWithSkinAndComment`
  - Функции: `getSlotSkin()`, `getComment(list: MutableList<String>)`

### Пакет `mods.eln.hardware` (1 файлов)
Взаимодействие с реальным/внешним оборудованием или низкоуровневые аппаратные интерфейсы.

- **`kotlin/mods/eln/hardware/PacketSerial.kt`** — классы: `PacketSerial`, `ISerial`, `Packet`
  - Функции: `setUpSerial(instance: ISerial)`, `releaseSerialPort(instance: ISerial)`, `tick()`, `serialize()`

### Пакет `mods.eln.i18n` (5 файлов)
Система интернационализации и перевода строк (`I18N`).

- **`java/mods/eln/i18n/I18N.java`** — классы: `I18N`, `Type`
  - Функции: `getCurrentLanguage()`, `encodeLangKey(final String key)`, `encodeLangKey(String key, boolean replaceWhitspaces)`, `tr(final String text, Object... objects)`, `TR(final String text)`, `getPrefix()`, `isEncodedAtRuntime()`, `isWhitespacesInFileReplaced()`, `TR_NAME(final Type type, final String text)`, `TR_DESC(final Type type, final String text)`
- **`java/mods/eln/i18n/LanguageFileGenerator.java`** — классы: `LanguageFileGenerator`
- **`java/mods/eln/i18n/LanguageFileUpdater.java`** — классы: `LanguageFileUpdater`
  - Функции: `updateFile(final File languageFile, final Map<String, Set<TranslationItem>> stringsToTranslate)`, `main(String... args)`
- **`java/mods/eln/i18n/SourceCodeParser.java`** — классы: `SourceCodeParser`
  - Функции: `parseSourceFolder(final File file)`, `parseSourceFolderRecursive(final File folder, final Map<String, Set<TranslationItem>> strings)`, `parseJavaFile(final File file, final Map<String, Set<TranslationItem>> strings)`, `parseKotlinFile(final File file, final Map<String, Set<TranslationItem>> strings)`
- **`java/mods/eln/i18n/TranslationItem.java`** — классы: `TranslationItem`, `instanceof`
  - Функции: `getKey()`, `getText()`, `isValid()`, `applyExistingTranslationIfPresent(final Properties existing)`, `compareTo(TranslationItem other)`, `equals(Object object)`, `toString()`

### Пакет `mods.eln.integration` (8 файлов)
Интеграция с внешними модами (Waila, NEI, ComputerCraft, OpenComputers, BuildCraft и др.).

- **`java/mods/eln/integration/waila/WailaCache.java`** — классы: `WailaCache`
  - Функции: `load(Coordinate key)`, `load(SixNodeCoordonate key)`, `load(Coordinate key)`
- **`kotlin/mods/eln/integration/waila/GhostNodeWailaData.kt`** — классы: `GhostNodeWailaData`
- **`kotlin/mods/eln/integration/waila/GhostNodeWailaProvider.kt`** — классы: `GhostNodeWailaProvider`, `WailaDataAccessorProxy`
  - Функции: `getPlayer()`, `getStack()`, `getPosition()`, `getSide()`, `getBlockID()`, `getPartialFrame()`, `getMetadata()`, `getBlockQualifiedName()`, `getRenderingPosition()`, `getNBTData()`, `getTileEntity()`, `getWorld()`, `getBlock()`, `getNBTInteger(tag: NBTTagCompound?, keyname: String?)`, `getGhostData(accessor: IWailaDataAccessor)`, `getWailaStack(accessor: IWailaDataAccessor, config: IWailaConfigHandler?)`
- **`kotlin/mods/eln/integration/waila/SixNodeCoordonate.kt`** — классы: `SixNodeCoordonate`
- **`kotlin/mods/eln/integration/waila/SixNodeWailaData.kt`** — классы: `SixNodeWailaData`
- **`kotlin/mods/eln/integration/waila/SixNodeWailaProvider.kt`** — классы: `SixNodeWailaProvider`
  - Функции: `getSixData(accessor: IWailaDataAccessor)`, `getWailaStack(accessor: IWailaDataAccessor, config: IWailaConfigHandler?)`
- **`kotlin/mods/eln/integration/waila/TransparentNodeWailaProvider.kt`** — классы: `TransparentNodeWailaProvider`
  - Функции: `getWailaStack(accessor: IWailaDataAccessor?, config: IWailaConfigHandler?)`, `getWailaTail(itemStack: ItemStack?, currenttip: MutableList<String>?, accessor: IWailaDataAccessor?, config: IWailaConfigHandler?)`, `getNBTData(player: EntityPlayerMP?, te: TileEntity?, tag: NBTTagCompound?, world: World?, x: Int, y: Int, z: Int)`, `getWailaHead(itemStack: ItemStack?, currenttip: MutableList<String>?, accessor: IWailaDataAccessor?, config: IWailaConfigHandler?)`
- **`kotlin/mods/eln/integration/waila/WailaIntegration.kt`** — классы: `WailaIntegration`
  - Функции: `callbackRegister(registrar: IWailaRegistrar)`

### Пакет `mods.eln.item` (45 файлов)
Предметы Minecraft: батареи, инструменты, броня, лампы, сканеры, апгрейды, регуляторы, кабели, компоненты.

- **`java/mods/eln/item/CombustionChamber.java`** — классы: `CombustionChamber`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/item/ConfigCopyToolDescriptor.java`** — классы: `ConfigCopyToolDescriptor`
  - Функции: `onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float vx, float vy, float vz)`, `readCableType(NBTTagCompound compound, IInventory inv, int slot, EntityPlayer invoker)`, `readCableType(NBTTagCompound compound, String name, IInventory inv, int slot, EntityPlayer invoker)`, `acceptsStack(ItemStack stack)`, `newStackOfSize(int items)`, `acceptsStack(ItemStack stack)`, `newStackOfSize(int items)`, `writeCableType(NBTTagCompound compound, ItemStack stack)`, `writeCableType(NBTTagCompound compound, String name, ItemStack stack)`, `readGenDescriptor(NBTTagCompound compound, String name, IInventory inv, int slot, EntityPlayer invoker)`, `acceptsStack(ItemStack stack)`, `newStackOfSize(int items)`, `acceptsStack(ItemStack stack)`, `newStackOfSize(int items)`, `writeGenDescriptor(NBTTagCompound compound, String name, ItemStack stack)`, `readVanillaStack(NBTTagCompound compound, String name, IInventory inv, int slot, EntityPlayer invoker)`, `acceptsStack(ItemStack stack)`, `newStackOfSize(int items)`, `acceptsStack(ItemStack stack)`, `newStackOfSize(int items)`, `writeVanillaStack(NBTTagCompound compound, String name, ItemStack stack)`
- **`java/mods/eln/item/CopperCableDescriptor.java`** — классы: `CopperCableDescriptor`
- **`java/mods/eln/item/DielectricItem.java`** — классы: `DielectricItem`
- **`java/mods/eln/item/ElectricalDrillDescriptor.java`** — классы: `ElectricalDrillDescriptor`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/item/EntitySensorFilterDescriptor.java`** — классы: `EntitySensorFilterDescriptor`
  - Функции: `glColor()`, `glColor(float intensity)`, `glInverseColor(float intensity)`
- **`java/mods/eln/item/FerromagneticCoreDescriptor.java`** — классы: `FerromagneticCoreDescriptor`
  - Функции: `applyTo(ElectricalLoad load)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/item/GenericItemUsingDamageDescriptorResource.java`** — классы: `GenericItemUsingDamageDescriptorResource`
  - Функции: `setParent(Item item, int damage)`
- **`java/mods/eln/item/GraphiteDescriptor.java`** — классы: `GraphiteDescriptor`
- **`java/mods/eln/item/HeatingCorpElement.java`** — классы: `HeatingCorpElement`
  - Функции: `applyTo(ElectricalResistor resistor)`, `applyTo(ElectricalLoad load)`, `applyTo(RegulatorThermalLoadToElectricalResistor regulator)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/item/IConfigurable.java`** — классы: `IConfigurable`
  - Функции: `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/item/IInteract.java`** — классы: `IInteract`
  - Функции: `interact(EntityPlayerMP playerMP, ItemStack itemStack, byte param)`
- **`java/mods/eln/item/ItemAxeEln.java`** — классы: `ItemAxeEln`
- **`java/mods/eln/item/ItemMovingHelper.java`** — классы: `ItemMovingHelper`
  - Функции: `acceptsStack(ItemStack stack)`, `newStackOfSize(int items)`, `move(InventoryPlayer src, IInventory dst, int dstSlot, int desired)`, `syncItemInSlot(InventoryPlayer inv, int slot)`, `syncEntireInventory(EntityPlayer player)`
- **`java/mods/eln/item/ItemPickaxeEln.java`** — классы: `ItemPickaxeEln`
- **`java/mods/eln/item/LampSlot.java`** — классы: `LampSlot`
  - Функции: `isItemValid(ItemStack itemStack)`
- **`java/mods/eln/item/MachineBoosterDescriptor.java`** — классы: `MachineBoosterDescriptor`
- **`java/mods/eln/item/MiningPipeDescriptor.java`** — классы: `MiningPipeDescriptor`
  - Функции: `setParent(Item item, int damage)`
- **`java/mods/eln/item/OreScanner.java`** — классы: `OreScanner`
- **`java/mods/eln/item/OverHeatingProtectionDescriptor.java`** — классы: `OverHeatingProtectionDescriptor`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/item/OverVoltageProtectionDescriptor.java`** — классы: `OverVoltageProtectionDescriptor`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/item/SolarTrackerDescriptor.java`** — классы: `SolarTrackerDescriptor`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/item/TreeResin.java`** — классы: `TreeResin`
- **`java/mods/eln/item/electricalinterface/IItemEnergyBattery.java`** — классы: `IItemEnergyBattery`
  - Функции: `setEnergy(ItemStack stack, double value)`, `getEnergy(ItemStack stack)`, `getEnergyMax(ItemStack stack)`, `getChargePower(ItemStack stack)`, `getDischagePower(ItemStack stack)`, `getPriority(ItemStack stack)`, `electricalItemUpdate(ItemStack stack, double time)`
- **`java/mods/eln/item/electricalinterface/ItemEnergyInventoryProcess.java`** — классы: `ItemEnergyInventoryProcess`, `Element`, `Exclusion`
  - Функции: `addExclusion(Object o, double timeout)`, `isExcluded(Object o)`, `process(double time)`, `getElement(List<Element> list, int priority)`, `getMin(List<Element> list)`, `getMax(List<Element> list)`
- **`java/mods/eln/item/regulator/IRegulatorDescriptor.java`** — классы: `IRegulatorDescriptor`, `RegulatorType`
  - Функции: `getType()`, `applyTo(RegulatorProcess regulator, double workingPoint, double P, double I, double D)`
- **`java/mods/eln/item/regulator/RegulatorAnalogDescriptor.java`** — классы: `RegulatorAnalogDescriptor`
  - Функции: `getType()`, `applyTo(RegulatorProcess regulator, double workingPoint, double P, double I, double D)`
- **`java/mods/eln/item/regulator/RegulatorOnOffDescriptor.java`** — классы: `RegulatorOnOffDescriptor`
  - Функции: `getType()`, `applyTo(RegulatorProcess regulator, double workingPoint, double P, double I, double D)`
- **`java/mods/eln/item/regulator/RegulatorSlot.java`** — классы: `RegulatorSlot`
  - Функции: `isItemValid(ItemStack itemStack)`
- **`kotlin/mods/eln/item/BasicComponents.kt`** — классы: `SiliconWafer`, `Transistor`, `Thermistor`, `NibbleMemory`, `ArithmeticLogicUnit`
- **`kotlin/mods/eln/item/BrushDescriptor.kt`** — классы: `BrushDescriptor`
  - Функции: `getName(stack: ItemStack)`, `setParent(item: Item?, damage: Int)`, `getColor(stack: ItemStack)`, `getLife(stack: ItemStack?)`, `setLife(stack: ItemStack, life: Int)`, `getDefaultNBT()`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `use(stack: ItemStack, entityPlayer: EntityPlayer)`, `handleRenderType(item: ItemStack?, type: IItemRenderer.ItemRenderType?)`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType?, item: ItemStack?, helper: IItemRenderer.ItemRendererHelper?)`, `renderItem(type: IItemRenderer.ItemRenderType?, item: ItemStack?, vararg data: Any?)`
- **`kotlin/mods/eln/item/CaseItemDescriptor.kt`** — классы: `CaseItemDescriptor`
  - Функции: `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`
- **`kotlin/mods/eln/item/ElectricalFuseDescriptor.kt`** — классы: `ElectricalFuseDescriptor`
  - Функции: `renderItem(type: IItemRenderer.ItemRenderType?, item: ItemStack?, vararg data: Any?)`, `setParent(item: Item?, damage: Int)`
- **`kotlin/mods/eln/item/FuelBurnerDescriptor.kt`** — классы: `FuelBurnerDescriptor`
  - Функции: `powerForType(type: Int?)`, `pitchForType(type: Int?)`, `getDescriptor(itemStack: ItemStack?)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`
- **`kotlin/mods/eln/item/GenericItemUsingDamageDescriptorUpgrade.kt`** — классы: `GenericItemUsingDamageDescriptorUpgrade`
  - Функции: `setParent(item: Item?, damage: Int)`
- **`kotlin/mods/eln/item/LampDescriptor.kt`** — классы: `LampDescriptor`, `class`
  - Функции: `setParent(item: Item?, damage: Int)`, `getLifeInTag(stack: ItemStack)`, `setLifeInTag(stack: ItemStack, life: Double)`, `getDefaultNBT()`, `newItemStack(size: Int)`, `applyTo(resistor: Resistor)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `serializeConfig(stream: DataOutputStream?)`, `deserialize(stream: DataInputStream?)`
- **`kotlin/mods/eln/item/ThermalIsolatorElement.kt`** — классы: `ThermalIsolatorElement`
  - Функции: `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`
- **`kotlin/mods/eln/item/electricalitem/BatteryItem.kt`** — классы: `BatteryItem`
  - Функции: `setParent(item: Item?, damage: Int)`, `getDefaultNBT()`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `getEnergy(stack: ItemStack)`, `setEnergy(stack: ItemStack, value: Double)`, `getEnergyMax(stack: ItemStack)`, `getChargePower(stack: ItemStack)`, `getDischagePower(stack: ItemStack)`, `getPriority(stack: ItemStack)`, `shouldUseRenderHelper(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `handleRenderType(item: ItemStack?, type: ItemRenderType?)`, `renderItem(type: ItemRenderType?, item: ItemStack?, vararg data: Any?)`, `electricalItemUpdate(stack: ItemStack, time: Double)`
- **`kotlin/mods/eln/item/electricalitem/ElectricalArmor.kt`** — классы: `ElectricalArmor`
  - Функции: `getProperties(player: EntityLivingBase, armor: ItemStack, source: DamageSource, damage: Double, slot: Int)`, `getArmorDisplay(player: EntityPlayer, armor: ItemStack, slot: Int)`, `damageArmor(entity: EntityLivingBase, stack: ItemStack, source: DamageSource, damage: Int, slot: Int)`, `getIsRepairable(par1ItemStack: ItemStack, par2ItemStack: ItemStack)`, `hasColor(par1ItemStack: ItemStack)`, `getNbt(stack: ItemStack)`, `getPowerOn(stack: ItemStack)`, `setPowerOn(stack: ItemStack, value: Boolean)`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer?, list: MutableList<Any?>, par4: Boolean)`, `getEnergy(stack: ItemStack)`, `setEnergy(stack: ItemStack, value: Double)`, `getEnergyMax(stack: ItemStack)`, `getChargePower(stack: ItemStack)`, `getDischagePower(stack: ItemStack)`, `getPriority(stack: ItemStack)`, `electricalItemUpdate(stack: ItemStack, time: Double)`, `getItemEnchantability()`
- **`kotlin/mods/eln/item/electricalitem/ElectricalAxe.kt`** — классы: `ElectricalAxe`, `TreeCapitation`, `BlockSwapper`, `SwapCandidate`
  - Функции: `setParent(item: Item?, damage: Int)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `getStrVsBlock(stack: ItemStack, block: Block?)`, `onItemRightClick(s: ItemStack, w: World, p: EntityPlayer)`, `getCapitation(stack: ItemStack)`, `setCapitation(p: EntityPlayer?, stack: ItemStack, capitation: Boolean)`, `onBlockDestroyed(stack: ItemStack, w: World, block: Block, x: Int, y: Int, z: Int, entity: EntityLivingBase)`, `process(time: Double)`, `addBlockSwapper(world: World, player: EntityPlayer, tool: ElectricalTool, origCoords: ChunkCoordinates, leaves: Boolean, stack: ItemStack)`, `tick()`, `adjacent(original: ChunkCoordinates)`, `compareTo(other: SwapCandidate)`, `equals(other: Any?)`, `hashCode()`, `removeBlockWithDrops(player: EntityPlayer, tool: ElectricalTool, stack: ItemStack, world: World, x: Int, y: Int, z: Int)`
- **`kotlin/mods/eln/item/electricalitem/ElectricalLampItem.kt`** — классы: `ElectricalLampItem`
  - Функции: `setParent(item: Item?, damage: Int)`, `getRange(stack: ItemStack)`, `getLight(stack: ItemStack)`, `getDefaultNBT()`, `getLightState(stack: ItemStack)`, `setLightState(stack: ItemStack?, value: Int)`, `getLightLevel(stack: ItemStack)`, `onItemRightClick(s: ItemStack, w: World, p: EntityPlayer)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `putEnergy(ItemStack stack, double energy, double time)`, `isFull(ItemStack stack)`, `getEnergy(stack: ItemStack)`, `setEnergy(stack: ItemStack, value: Double)`, `getEnergyMax(stack: ItemStack)`, `getChargePower(stack: ItemStack)`, `getDischagePower(stack: ItemStack)`, `getPriority(stack: ItemStack)`, `shouldUseRenderHelper(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `handleRenderType(item: ItemStack?, type: ItemRenderType?)`, `renderItem(type: ItemRenderType?, item: ItemStack?, vararg data: Any?)`, `electricalItemUpdate(stack: ItemStack, time: Double)`
- **`kotlin/mods/eln/item/electricalitem/ElectricalPickaxe.kt`** — классы: `ElectricalPickaxe`
  - Функции: `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `setParent(item: Item?, damage: Int)`, `getStrVsBlock(stack: ItemStack, block: Block?)`, `onItemRightClick(s: ItemStack, w: World, p: EntityPlayer)`, `getConservative(s: ItemStack)`, `setConservative(p: EntityPlayer?, s: ItemStack, state: Boolean)`, `onBlockDestroyed(stack: ItemStack, w: World, block: Block, x: Int, y: Int, z: Int, entity: EntityLivingBase)`
- **`kotlin/mods/eln/item/electricalitem/ElectricalTool.kt`** — классы: `ElectricalTool`
  - Функции: `onEntitySwing(entityLiving: EntityLivingBase?, stack: ItemStack?)`, `onBlockDestroyed(stack: ItemStack, w: World, block: Block, x: Int, y: Int, z: Int, entity: EntityLivingBase)`, `subtractEnergyForBlockBreak(stack: ItemStack, block: Block)`, `getStrength(stack: ItemStack)`, `getDefaultNBT()`, `getPowerOn(stack: ItemStack?)`, `setPowerOn(stack: ItemStack?, value: Boolean)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `getEnergy(stack: ItemStack)`, `setEnergy(stack: ItemStack, value: Double)`, `getEnergyMax(stack: ItemStack)`, `getChargePower(stack: ItemStack)`, `getDischagePower(stack: ItemStack)`, `getPriority(stack: ItemStack)`, `shouldUseRenderHelper(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `handleRenderType(item: ItemStack?, type: ItemRenderType?)`, `renderItem(type: ItemRenderType?, item: ItemStack?, vararg data: Any?)`, `electricalItemUpdate(stack: ItemStack, time: Double)`
- **`kotlin/mods/eln/item/electricalitem/LampItem.kt`** — классы: `LampItem`
  - Функции: `getLightState(stack: ItemStack)`, `getRange(stack: ItemStack)`, `getLight(stack: ItemStack)`, `onUpdate(stack: ItemStack, world: World, entity: Entity, par4: Int, par5: Boolean)`
- **`kotlin/mods/eln/item/electricalitem/PortableOreScannerItem.kt`** — классы: `PortableOreScannerItem`, `RenderStorage`, `OreScannerConfigElement`, `class`, `OreColorMapping`
  - Функции: `onUpdate(stack: ItemStack, world: World, entity: Entity, par4: Int, par5: Boolean)`, `onItemRightClick(s: ItemStack, w: World, p: EntityPlayer)`, `setParent(item: Item?, damage: Int)`, `getDefaultNBT()`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `getEnergy(stack: ItemStack)`, `setEnergy(stack: ItemStack, value: Double)`, `getState(stack: ItemStack)`, `setState(stack: ItemStack, value: State)`, `getCounter(stack: ItemStack?)`, `setCounter(stack: ItemStack?, value: Short)`, `getDamage(stack: ItemStack?)`, `setDamage(stack: ItemStack?, value: Byte)`, `onDroppedByPlayer(item: ItemStack, player: EntityPlayer?)`, `getEnergyMax(stack: ItemStack)`, `getChargePower(stack: ItemStack)`, `getDischagePower(stack: ItemStack)`, `getPriority(stack: ItemStack)`, `handleRenderType(item: ItemStack?, type: ItemRenderType?)`, `shouldUseRenderHelper(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `onBlockStartBreak(itemstack: ItemStack?, x: Int, y: Int, z: Int, player: EntityPlayer?)`, `renderItem(type: ItemRenderType?, item: ItemStack?, vararg data: Any?)`, `generate(w: World, posX: Double, posY: Double, posZ: Double, alphaY: Float, alphaX: Float)`, `noiseRand()`, `draw(redFactor: Float = 1f, greenFactor: Float = 1f, blueFactor: Float = 1f)`, `electricalItemUpdate(stack: ItemStack, time: Double)`, `from(type: Byte)`, `updateColorMapping()`

### Пакет `mods.eln.mechanical` (16 файлов)
Механическая подсистема: валы, сцепления, редукторы, крутящий момент и угловая скорость.

- **`kotlin/mods/eln/mechanical/Clutch.kt`** — классы: `ClutchPlateItem`, `ClutchPinItem`, `ClutchDescriptor`, `ClutchElement`, `ClutchRender`, `ClutchContainer`, `ClutchGui`
  - Функции: `getDefaultNBT()`, `setWear(stack: ItemStack, wear: Double)`, `getWear(stack: ItemStack)`, `maxStaticEnergyF(@Suppress("UNUSED_PARAMETER")`, `dynamicMaxTransferF(@Suppress("UNUSED_PARAMETER")`, `slipWearF(@Suppress("UNUSED_PARAMETER")`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `draw(angle: Double)`, `draw(leftAngle: Double, rightAngle: Double)`, `initialize()`, `onBreakElement()`, `isShaftElementDestructing()`, `getShaft(dir: Direction)`, `setShaft(dir: Direction, net: ShaftNetwork?)`, `isInternallyConnected(a: Direction, b: Direction)`, `newContainer(side: Direction, player: EntityPlayer)`, `hasGui()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `process(time: Double)`, `process(time: Double)`, `connectedOnSide(direction: Direction, net: ShaftNetwork)`, `disconnectedOnSide(direction: Direction, net: ShaftNetwork?)`, `networkSerialize(stream: DataOutputStream)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `getWaila()`, `coordonate()`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `thermoMeterString(side: Direction)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `refresh(deltaT: Float)`, `draw()`, `getPitch()`, `getVolume()`, `networkUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `newHelper()`
- **`kotlin/mods/eln/mechanical/CrankableShaft.kt`** — классы: `CrankableShaftDescriptor`, `CrankableShaftElement`
  - Функции: `addInformation(stack: ItemStack, player: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `maybePublishE(energy: Double)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `networkSerialize(stream: DataOutputStream)`, `getWaila()`, `coordonate()`
- **`kotlin/mods/eln/mechanical/FixedShaft.kt`** — классы: `FixedShaftDescriptor`, `FixedShaftElement`
  - Функции: `draw(angle: Double)`, `setShaft(dir: Direction, net: ShaftNetwork?)`, `initialize()`, `thermoMeterString(side: Direction)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `coordonate()`
- **`kotlin/mods/eln/mechanical/Flywheel.kt`** — классы: `FlywheelDescriptor`, `FlyWheelElement`
  - Функции: `process(time: Double)`, `slowProcess()`, `getWaila()`
- **`kotlin/mods/eln/mechanical/Generator.kt`** — классы: `GeneratorDescriptor`, `GeneratorRender`, `GeneratorElement`
  - Функции: `addInformation(stack: ItemStack, player: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `calcPower(power: Double)`, `draw()`, `getCableRenderSide(side: Direction, lrdu: LRDU)`, `networkUnserialize(stream: DataInputStream)`, `process(time: Double)`, `rootSystemPreStepProcess()`, `process(time: Double)`, `maybePublishE(E: Double)`, `connectJob()`, `disconnectJob()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `networkSerialize(stream: DataOutputStream)`, `getWaila()`, `coordonate()`
- **`kotlin/mods/eln/mechanical/GhostShaftNode.kt`** — классы: `GhostShaftNode`
  - Функции: `placeGhost()`, `attachToOwnerNetwork()`, `initializeFromThat(front: Direction, entityLiving: EntityLivingBase?, itemStack: ItemStack?)`, `initializeFromNBT()`, `coordonate()`, `getShaft(dir: Direction)`, `setShaft(dir: Direction, net: ShaftNetwork?)`, `connectedOnSide(direction: Direction, net: ShaftNetwork)`, `disconnectedOnSide(direction: Direction, net: ShaftNetwork?)`, `onBreakBlock()`, `isShaftElementDestructing()`, `getSideConnectionMask(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getElectricalLoad(side: Direction, lrdu: LRDU, mask: Int)`
- **`kotlin/mods/eln/mechanical/JointHub.kt`** — классы: `JointHubDescriptor`, `JointHubElement`, `JointHubRender`
  - Функции: `draw(angle: Double)`, `draw(angle: Double, front: Direction, connectedSides: DirectionSet)`, `getFrontFromPlace(side: Direction, entityLiving: EntityLivingBase?)`, `connectedOnSide(direction: Direction, net: ShaftNetwork)`, `disconnectedOnSide(direction: Direction, net: ShaftNetwork?)`, `networkSerialize(stream: DataOutputStream)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `getWaila()`, `coordonate()`, `draw()`, `networkUnserialize(stream: DataInputStream)`
- **`kotlin/mods/eln/mechanical/Motor.kt`** — классы: `MotorDescriptor`, `MotorRender`, `MotorElement`
  - Функции: `addInformation(stack: ItemStack, player: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `getPitch()`, `getVolume()`, `setPower(power: Double)`, `draw()`, `getCableRenderSide(side: Direction, lrdu: LRDU)`, `networkUnserialize(stream: DataInputStream)`, `process(time: Double)`, `rootSystemPreStepProcess()`, `process(time: Double)`, `maybePublishP(P: Double)`, `connectJob()`, `disconnectJob()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `networkSerialize(stream: DataOutputStream)`, `getWaila()`, `coordonate()`
- **`kotlin/mods/eln/mechanical/RadialMotor.kt`** — классы: `RadialMotorDescriptor`, `RadialMotorElement`, `RadialMotorRender`
  - Функции: `preDraw()`, `addInformation(stack: ItemStack, player: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `process(time: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `getFluidHandler()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `thermoMeterString(side: Direction)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `getWaila()`, `coordonate()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `cameraDrawOptimisation()`
- **`kotlin/mods/eln/mechanical/RollingShaftMachine.kt`** — классы: `RollingShaftMachineDescriptor`, `RollingShaftMachineElement`, `RollingShaftMachineRender`, `RollingShaftMachineContainer`, `RollingShaftMachineGui`, `RollingShaftMachineInventory`
  - Функции: `draw(angle: Double)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `getWaila()`, `coordonate()`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `newHelper()`, `getAccessibleSlotsFromSide(side: Int)`, `canInsertItem(slot: Int, stack: ItemStack?, side: Int)`, `canExtractItem(slot: Int, stack: ItemStack?, side: Int)`
- **`kotlin/mods/eln/mechanical/ShaftNetwork.kt`** — классы: `ShaftNetwork`, `StaticShaftNetwork`, `ShaftElement`, `ShaftPart`, `ShaftNeighbour`
  - Функции: `wouldExplode(a: ShaftNetwork, b: ShaftNetwork)`, `updateCache()`, `takeAll(other: ShaftNetwork)`, `afterSetRads()`, `hasMergePrecedenceOver(other: ShaftNetwork)`, `mergeShafts(other: ShaftNetwork, invoker: ShaftElement?)`, `connectShaft(from: ShaftElement, side: Direction)`, `disconnectShaft(from: ShaftElement)`, `rebuildNetwork()`, `getNeighbours(from: ShaftElement)`, `findShaftElementAt(coordinate: Coordinate)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `hasMergePrecedenceOver(other: ShaftNetwork)`, `coordonate()`, `getShaft(dir: Direction)`, `setShaft(dir: Direction, net: ShaftNetwork?)`, `isInternallyConnected(a: Direction, b: Direction)`, `isShaftElementDestructing()`, `initialize()`, `needPublish()`, `connectedOnSide(direction: Direction, net: ShaftNetwork)`, `disconnectedOnSide(direction: Direction, net: ShaftNetwork?)`, `createShaftWatchdog(shaftElement: ShaftElement)`, `makeConnection()`, `breakConnection()`
- **`kotlin/mods/eln/mechanical/SimpleShaft.kt`** — классы: `SimpleShaftDescriptor`, `ShaftGhostPort`, `ShaftRender`, `SimpleShaftElement`
  - Функции: `preDraw()`, `draw(angle: Double)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `addShaftGhostPort(offset: Coordinate, facing: Direction, ownerSide: Direction)`, `getPitch()`, `getVolume()`, `initSound(desc: SimpleShaftDescriptor)`, `draw()`, `draw(extra: ()`, `cameraDrawOptimisation()`, `refresh(deltaT: Float)`, `networkUnserialize(stream: DataInputStream)`, `getShaft(dir: Direction)`, `setShaft(dir: Direction, net: ShaftNetwork?)`, `isShaftElementDestructing()`, `initialize()`, `onBreakElement()`, `networkSerialize(stream: DataOutputStream)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `multiMeterString(side: Direction)`, `spawnGhostShaft(offset: Coordinate, localFacing: Direction, ownerSide: Direction)`, `clearGhostShafts()`
- **`kotlin/mods/eln/mechanical/StraightJoint.kt`** — классы: `StraightJointDescriptor`, `StraightJointElement`
  - Функции: `getWaila()`, `coordonate()`
- **`kotlin/mods/eln/mechanical/Tachometer.kt`** — классы: `TachometerDescriptor`, `TachometerElement`, `TachometerRender`, `TachometerGui`
  - Функции: `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `networkSerialize(stream: DataOutputStream)`, `hasGui()`, `networkUnserialize(stream: DataInputStream)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getWaila()`, `coordonate()`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `draw()`, `networkUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `newHelper()`, `initGui()`, `guiObjectEvent(`object`: IGuiObject?)`
- **`kotlin/mods/eln/mechanical/Turbines.kt`** — классы: `TurbineDescriptor`, `SteamTurbineDescriptor`, `GasTurbineDescriptor`, `TurbineElement`, `TurbineRender`
  - Функции: `addInformation(stack: ItemStack, player: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `formatFluidRate(rate: Float)`, `process(time: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `getFluidHandler()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `thermoMeterString(side: Direction)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `getWaila()`, `coordonate()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`
- **`kotlin/mods/eln/mechanical/VerticalHub.kt`** — классы: `VerticalHubDescriptor`, `VerticalHubElement`, `VerticalHubRender`
  - Функции: `draw(angle: Double)`, `draw(angle: Double, connectedSides: DirectionSet, standingSides: DirectionSet)`, `getFrontFromPlace(side: Direction, entityLiving: EntityLivingBase?)`, `mustHaveFloor()`, `initialize()`, `scanStandingSides()`, `connectedOnSide(direction: Direction, net: ShaftNetwork)`, `disconnectedOnSide(direction: Direction, net: ShaftNetwork?)`, `networkSerialize(stream: DataOutputStream)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `coordonate()`, `onNeighborBlockChange()`, `draw()`, `networkUnserialize(stream: DataInputStream)`

### Пакет `mods.eln.misc` (43 файлов)
Вспомогательные утилиты (`Utils`, `UtilsClient`, `Coordinate`, `Direction`, `RcInterpolator`, `Obj3D`, NBT-помощники).

- **`java/mods/eln/misc/Obj3D.java`** — классы: `Obj3D`, `FaceGroup`, `Obj3DPart`, `Vertex`, `Uv`, `Normal`, `Face`
  - Функции: `bindTexture(String texFilename)`, `bindTexture()`, `boundingBox()`, `draw()`, `drawVertex()`, `drawVertex(float offsetX, float offsetY)`, `drawNoBind()`, `clear()`, `addVertex(Vertex v)`, `getFloat(String name)`, `draw(float angle, float x, float y, float z)`, `draw(float angle, float x, float y, float z, float texOffsetX, float texOffsetY)`, `draw(float angle, float x, float y, float z, float angle2, float x2, float y2, float z2)`, `drawNoBind(float angle, float x, float y, float z)`, `drawNoBind()`, `draw()`, `draw(float texOffsetX, float texOffsetY)`, `boundingBox()`, `getModelResourceLocation(String name)`, `getResourceAsStream(String filePath, boolean trySource)`, `loadFile(final String filePath)`, `loadFile(final String filePath, boolean reload)`, `run()`, `getPart(String part)`, `draw(String part)`, `getString(String name)`
- **`java/mods/eln/misc/Obj3DFolder.java`** — классы: `Obj3DFolder`
  - Функции: `loadAllElnModels()`, `loadModelsRecursive(File folder, Integer modelCount)`, `loadObj(String modelPath)`, `getObj(String obj3DName)`, `getPart(String objName, String partName)`, `draw(String objName, String partName)`, `getObjectList()`
- **`kotlin/mods/eln/misc/AnalyticsHandler.kt`** — классы: `AnalyticsHandler`
  - Функции: `sendHttpRequest(url: String)`, `submitUpstreamAnalytics()`, `gathering(and why)`, `submitAgeSeriesAnalytics()`
- **`kotlin/mods/eln/misc/BasicContainer.kt`** — классы: `BasicContainer`
  - Функции: `canInteractWith(player: EntityPlayer)`, `bindPlayerInventory(inventoryPlayer: InventoryPlayer?)`, `addSlotToContainer(slot: Slot)`, `transferStackInSlot(player: EntityPlayer, slotId: Int)`, `mergeItemStack(par1ItemStack: ItemStack, par2: Int, par3: Int, par4: Boolean)`
- **`kotlin/mods/eln/misc/BoundingBox.kt`** — классы: `BoundingBox`
  - Функции: `merge(other: BoundingBox)`, `centre()`, `toString()`, `mergeIdentity()`
- **`kotlin/mods/eln/misc/Coordinate.kt`** — классы: `Coordinate`
  - Функции: `hashCode()`, `worldDimension()`, `world()`, `newWithOffset(x: Int, y: Int, z: Int)`, `equals(other: Any?)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `toString()`, `move(dir: Direction)`, `moved(direction: Direction)`, `getAxisAlignedBB(ray: Int)`, `distanceTo(e: Entity)`, `copyTo(v: DoubleArray)`, `setPosition(vp: DoubleArray)`, `setPosition(vp: Vec3)`, `invalidate()`, `trueDistanceTo(c: Coordinate)`, `setDimension(dimension: Int)`, `copyFrom(c: Coordinate)`, `applyTransformation(front: Direction, coordinate: Coordinate)`, `setWorld(worldObj: World)`, `setMetadata(meta: Int)`, `subtract(b: Coordinate)`, `negate()`, `getAxisAlignedBB(a: Coordinate, b: Coordinate)`
- **`kotlin/mods/eln/misc/Direction.kt`** — классы: `class`
  - Функции: `applyTo(vector: DoubleArray, distance: Double)`, `applyTo(vector: IntArray, distance: Int)`, `applyToTileEntity(tileEntity: TileEntity?)`, `applyToTileEntityAndSameClassThan(tileEntity: TileEntity?, c: Class<*>?)`, `toSideValue()`, `renderBlockFace(x: Int, y: Int, spriteDim: Float)`, `right()`, `left()`, `up()`, `down()`, `back()`, `applyLRDU(lrdu: LRDU)`, `getLRDUGoingTo(target: Direction)`, `glRotateXnRef()`, `glRotateXnRefInv()`, `glRotateZnRef()`, `getTileEntity(coordinate: Coordinate)`, `writeToNBT(nbt: NBTTagCompound, name: String?)`, `rotateFromXN(p: DoubleArray)`, `rotateFromXN(p: IntArray)`, `rotateFromXN(p: Vec3)`, `rotateFromXN(p: Coordinate)`, `glTranslate(v: Float)`, `toForge()`, `glRotateZnRefInv()`, `fromHorizontalIndex(nbr: Int)`, `fromInt(idx: Int)`, `fromIntMinecraftSide(idx: Int)`, `readFromNBT(nbt: NBTTagCompound, name: String)`, `from(direction: ForgeDirection?)`, `rotateLocalDirection(front: Direction, local: Direction)`, `directionToVector(direction: Direction)`, `fromVector(vec: IntArray)`
- **`kotlin/mods/eln/misc/DirectionSet.kt`** — классы: `DirectionSet`
  - Функции: `toInt()`, `fromInt(value: Int)`, `serialize(stream: DataOutputStream)`, `deserialize(stream: DataInputStream)`, `writeToNBT(nbt: NBTTagCompound, name: String)`, `readFromNBT(nbt: NBTTagCompound, name: String)`
- **`kotlin/mods/eln/misc/Errors.kt`** — классы: `UserError`
- **`kotlin/mods/eln/misc/FC.kt`** — классы: `FC`
  - Функции: `toString()`
- **`kotlin/mods/eln/misc/FakeSideInventory.kt`** — классы: `FakeSideInventory`
  - Функции: `getSizeInventory()`, `getStackInSlot(var1: Int)`, `decrStackSize(var1: Int, var2: Int)`, `getStackInSlotOnClosing(var1: Int)`, `setInventorySlotContents(var1: Int, var2: ItemStack)`, `getInventoryName()`, `hasCustomInventoryName()`, `getInventoryStackLimit()`, `markDirty()`, `isUseableByPlayer(var1: EntityPlayer)`, `openInventory()`, `closeInventory()`, `isItemValidForSlot(var1: Int, var2: ItemStack)`, `getAccessibleSlotsFromSide(var1: Int)`, `canInsertItem(var1: Int, var2: ItemStack, var3: Int)`, `canExtractItem(var1: Int, var2: ItemStack, var3: Int)`
- **`kotlin/mods/eln/misc/FunctionTable.kt`** — классы: `FunctionTable`
  - Функции: `getValue(x: Double)`, `duplicate(xFactor: Double, yFactor: Double)`
- **`kotlin/mods/eln/misc/FunctionTableYProtect.kt`** — классы: `FunctionTableYProtect`
  - Функции: `getValue(x: Double)`, `duplicate(xFactor: Double, yFactor: Double)`
- **`kotlin/mods/eln/misc/GLUtil.kt`** — классы: _без объявления класса_
- **`kotlin/mods/eln/misc/GhostPowerNode.kt`** — классы: `GhostPowerNode`
  - Функции: `initialize()`, `initializeFromThat(front: Direction, entityLiving: EntityLivingBase?, itemStack: ItemStack?)`, `initializeFromNBT()`, `getSideConnectionMask(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getElectricalLoad(side: Direction, lrdu: LRDU, mask: Int)`
- **`kotlin/mods/eln/misc/HSLColor.kt`** — классы: `BlackBodyColor`, `HSLColor`
  - Функции: `normalize()`, `BlackBodyTemperature(temp: Float)`, `BlackBodyPower(temp: Float)`, `adjustHue(degrees: Float)`, `adjustLuminance(percent: Float)`, `adjustLuminanceClamped(percent: Float, min: Float, max: Float)`, `adjustSaturation(percent: Float)`, `adjustShade(percent: Float)`, `adjustTone(percent: Float)`, `toString()`, `fromRGB(color: Color)`, `HueToRGB(p: Float, q: Float, h: Float)`
- **`kotlin/mods/eln/misc/IConfigSharing.kt`** — классы: `IConfigSharing`
  - Функции: `serializeConfig(stream: DataOutputStream?)`, `deserialize(stream: DataInputStream?)`
- **`kotlin/mods/eln/misc/IFunction.kt`** — классы: `IFunction`
  - Функции: `getValue(x: Double)`
- **`kotlin/mods/eln/misc/INBTTReady.kt`** — классы: `INBTTReady`
  - Функции: `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`
- **`kotlin/mods/eln/misc/LRDU.kt`** — классы: `class`
  - Функции: `toInt()`, `inverse()`, `inverseIfLR()`, `applyTo(vector: DoubleArray, value: Double)`, `rotate4PinDistances(distances: FloatArray)`, `glRotateOnX()`, `rotateOnXnLeft(v: DoubleArray)`, `rotateOnXnLeft(v: Vec3)`, `left()`, `right()`, `writeToNBT(nbt: NBTTagCompound, name: String?)`, `serialize(stream: DataOutputStream)`, `fromInt(value: Int)`, `readFromNBT(nbt: NBTTagCompound, name: String?)`, `deserialize(stream: DataInputStream)`
- **`kotlin/mods/eln/misc/LRDUCubeMask.kt`** — классы: `LRDUCubeMask`
  - Функции: `getSide(direction: Direction)`, `clear()`, `getTranslate(side: Direction)`
- **`kotlin/mods/eln/misc/LRDUMask.kt`** — классы: `LRDUMask`
  - Функции: `left()`, `right()`, `down()`, `up()`, `set(mask: Int)`, `serialize(stream: DataOutputStream)`, `deserialize(stream: DataInputStream)`
- **`kotlin/mods/eln/misc/LinearFunction.kt`** — классы: `LinearFunction`
  - Функции: `getValue(x: Double)`
- **`kotlin/mods/eln/misc/LiveDataManager.kt`** — классы: `LiveDataManager`, `Element`
  - Функции: `start()`, `stop()`, `getData(key: Any?, timeout: Int)`, `newData(key: Any, data: Any, timeout: Int)`, `tick(event: RenderTickEvent)`
- **`kotlin/mods/eln/misc/PhysicalInterpolator.kt`** — классы: `PhysicalInterpolator`
  - Функции: `step(deltaT: Float)`, `get()`, `setPos(value: Float)`
- **`kotlin/mods/eln/misc/PhysicalInterpolatorNoRebound.kt`** — классы: `PhysicalInterpolatorNoRebound`
  - Функции: `step(deltaT: Float)`, `get()`, `setPos(value: Float)`
- **`kotlin/mods/eln/misc/Player.kt`** — классы: _без объявления класса_
- **`kotlin/mods/eln/misc/PlayerUtil.kt`** — классы: _без объявления класса_
- **`kotlin/mods/eln/misc/Profiler.kt`** — классы: `Profiler`, `ProfilerData`
  - Функции: `reset()`, `add(name: String?)`, `stop()`, `toString()`
- **`kotlin/mods/eln/misc/RcInterpolator.kt`** — классы: `RcInterpolator`
  - Функции: `step(deltaT: Float)`, `get()`, `setValue(value: Float)`, `setValueFromTarget()`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`
- **`kotlin/mods/eln/misc/RcRcInterpolator.kt`** — классы: `RcRcInterpolator`
  - Функции: `step(deltaT: Float)`, `get()`, `setValue(value: Float)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`
- **`kotlin/mods/eln/misc/RealisticEnum.kt`** — классы: `class`
- **`kotlin/mods/eln/misc/Recipe.kt`** — классы: `Recipe`
  - Функции: `canBeCraftedBy(stack: ItemStack?)`, `setMachineList(machineList: ArrayList<ItemStack>)`
- **`kotlin/mods/eln/misc/RecipesList.kt`** — классы: `RecipesList`
  - Функции: `addRecipe(recipe: Recipe)`, `addMachine(machine: ItemStack)`, `getRecipe(input: ItemStack?)`, `getRecipeFromOutput(output: ItemStack?)`, `getGlobalRecipeWithOutput(output: ItemStack)`, `getGlobalRecipeWithInput(input: ItemStack)`
- **`kotlin/mods/eln/misc/SeriesFunction.kt`** — классы: `SeriesFunction`
  - Функции: `seriesSize()`, `getValue(x: Double)`, `newE12(startExp: Double)`, `newE6(startExp: Double)`
- **`kotlin/mods/eln/misc/SlewLimiter.kt`** — классы: `SlewLimiter`
  - Функции: `targetReached()`, `targetReached(tolerance: Float)`, `setSlewRate(slewRate: Float)`, `setSlewRate(positive: Float, negative: Float)`, `step(deltaTime: Float)`
- **`kotlin/mods/eln/misc/ThermalParameters.kt`** — классы: `ThermalParameters`
  - Функции: `battery()`
- **`kotlin/mods/eln/misc/TileEntityDestructor.kt`** — классы: `TileEntityDestructor`
  - Функции: `clear()`, `add(tile: TileEntity)`, `tick(event: ServerTickEvent)`
- **`kotlin/mods/eln/misc/Utils.kt`** — классы: `Utils`, `TraceRayWeight`, `TraceRayWeightOpaque`
  - Функции: `rand(min: Double, max: Double)`, `println(str: String?)`, `println(str: Any?)`, `println(format: String?, vararg data: Any?)`, `floatToStr(f: Double, high: Int, low: Int)`, `isTheClass(o: Any, c: Class<*>)`, `entityLivingViewDirection(entityLiving: EntityLivingBase)`, `entityLivingHorizontalViewDirection(entityLiving: EntityLivingBase)`, `getItemEnergie(par0ItemStack: ItemStack?)`, `plotValue(value: Double)`, `plotValue(value: Double, unit: String)`, `plotVolt(value: Double)`, `plotVolt(header: String, value: Double)`, `plotAmpere(value: Double)`, `plotAmpere(header: String, value: Double)`, `plotCelsius(header: String, value: Double)`, `plotPercent(header: String, value: Double)`, `plotEnergy(value: Double)`, `plotEnergy(header: String, value: Double)`, `plotRads(header: String, value: Double)`, `plotER(E: Double, R: Double)`, `plotPower(value: Double)`, `plotPower(header: String, value: Double)`, `plotOhm(value: Double)`, `plotOhm(header: String, value: Double)`, `plotUIP(U: Double, I: Double)`, `plotUIP(U: Double, I: Double, R: Double)`, `plotTime(value: Double)`, `plotTime(header: String, value: Double)`, `plotBuckets(header: String, buckets: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String?, inventory: IInventory)`, `writeToNBT(nbt: NBTTagCompound, str: String?, inventory: IInventory)`, `sendPacketToClient(bos: ByteArrayOutputStream, player: EntityPlayerMP)`, `setGlColorFromDye(damage: Int)`, `setGlColorFromDye(damage: Int, gain: Float)`, `setGlColorFromDye(damage: Int, gain: Float, bias: Float)`, `setGlColorFromLamp(colorIdx: Int)`, `getWeatherNoLoad(dim: Int)`, `getWorld(dim: Int)`, `getWorldExist(dim: Int)`, `getWind(worldId: Int, y: Int)`, `dropItem(itemStack: ItemStack?, x: Int, y: Int, z: Int, world: World)`, `dropItem(itemStack: ItemStack?, coordinate: Coordinate)`, `tryPutStackInInventory(stack: ItemStack, inventory: IInventory?)`, `canPutStackInInventory(stackList: Array<ItemStack>, inventory: IInventory, slotsIdList: IntArray)`, `tryPutStackInInventory(stackList: Array<ItemStack>, inventory: IInventory, slotsIdList: IntArray)`, `voltageMargeFactorSub(value: Double)`, `serialiseItemStack(stream: DataOutputStream, stack: ItemStack?)`, `unserialiseItemStack(stream: DataInputStream)`, `unserializeItemStackToEntityItem(stream: DataInputStream, old: EntityItem?, tileEntity: TileEntity)`, `getLight(w: World, e: EnumSkyBlock?, x: Int, y: Int, z: Int)`, `notifyNeighbor(t: TileEntity)`, `playerHasMeter(entityPlayer: EntityPlayer)`, `getRedstoneLevelAround(coord: Coordinate, side: Direction)`, `isPlayerAround(world: World, axisAlignedBB: AxisAlignedBB?)`, `getItemObject(stack: ItemStack?)`, `getItemStack(name: String, list: MutableList<ItemStack>)`, `printSide(string: String?)`, `modbusToShort(outputNormalized: Double, i: Int)`, `modbusToFloat(first: Short, second: Short)`, `areSame(stack: ItemStack, output: ItemStack)`, `getVec05(c: Coordinate)`, `getHeadPosY(e: Entity)`, `isCreative(entityPlayer: EntityPlayerMP)`, `mustDropItem(entityPlayer: EntityPlayerMP?)`, `serverTeleport(e: Entity, x: Double, y: Double, z: Double)`, `traceRay(w: World, posX: Double, posY: Double, posZ: Double, targetX: Double, targetY: Double, targetZ: Double, weight: TraceRayWeight)`, `isBlockLoaded(world: World, x: Double, y: Double, z: Double)`, `getBlock(world: World, x: Double, y: Double, z: Double)`, `getLength(x: Double, y: Double, z: Double, tx: Double, ty: Double, tz: Double)`, `getItemStackGrid(r: IRecipe?)`, `getRecipeInputs(r: IRecipe?)`, `getWorldTime(world: World)`, `isWater(waterCoord: Coordinate)`, `addChatMessage(entityPlayer: EntityPlayer, string: String?)`, `newItemStack(i: Int, size: Int, damage: Int)`, `newItemStack(i: Item?, size: Int, damage: Int)`, `getTags(nbt: NBTTagCompound)`, `isRemote(world: IBlockAccess)`, `nullCheck(o: Any?)`, `nullFatal(o: Any?)`, `fatal()`, `getBlock(blockId: Int)`, `updateSkylight(chunk: Chunk)`, `updateAllLightTypes(worldObj: World, xCoord: Int, yCoord: Int, zCoord: Int)`, `getItemId(stack: ItemStack)`, `getItemId(block: Block?)`, `addSmelting(parentItem: Item?, parentItemDamage: Int, findItemStack: ItemStack?, f: Float = 0.3f)`, `addSmelting(parentBlock: Block?, parentItemDamage: Int, findItemStack: ItemStack?, f: Float = 0.3f)`, `newNbtTagCompund(nbt: NBTTagCompound?, string: String)`, `getMapFile(name: String)`, `readMapFile(name: String)`, `generateHeightMap(@Suppress("UNUSED_PARAMETER")`, `getSixNodePinDistance(obj: Obj3DPart)`, `isWrench(stack: ItemStack)`, `isPlayerUsingWrench(player: EntityPlayer?)`, `isClassLoaded(@Suppress("UNUSED_PARAMETER")`, `plotSignal(u: Double)`, `limit(value: Float, min: Float, max: Float)`, `limit(value: Double, min: Double, max: Double)`, `printFunction(func: FunctionTable, start: Double, end: Double, step: Double)`, `getWeight(block: Block?)`, `getWeight(block: Block?)`, `renderSubSystemWaila(subSystem: SubSystem?)`, `renderDoubleSubsystemWaila(subSystemA: SubSystem?, subSystemB: SubSystem?)`
- **`kotlin/mods/eln/misc/UtilsClient.kt`** — классы: `UtilsClient`
  - Функции: `distanceFromClientPlayer(@Suppress("UNUSED_PARAMETER")`, `distanceFromClientPlayer(tileEntity: SixNodeEntity)`, `drawHaloNoLightSetup(halo: Obj3DPart?, r: Float, g: Float, b: Float, w: World, x: Int, y: Int, z: Int, bilinear: Boolean)`, `clientOpenGui(gui: GuiScreen?)`, `drawHalo(halo: Obj3DPart?, r: Float, g: Float, b: Float, w: World, x: Int, y: Int, z: Int, bilinear: Boolean)`, `drawHaloNoLightSetup(halo: Obj3DPart?, r: Float, g: Float, b: Float, e: TileEntity, bilinear: Boolean)`, `drawHalo(halo: Obj3DPart?, r: Float, g: Float, b: Float, e: TileEntity, bilinear: Boolean)`, `drawHaloNoLightSetup(halo: Obj3DPart?, @Suppress("UNUSED_PARAMETER")`, `drawHalo(halo: Obj3DPart?, distance: Float)`, `drawHaloNoLightSetup(halo: Obj3DPart?, r: Float, g: Float, b: Float, e: Entity, bilinear: Boolean)`, `drawHalo(halo: Obj3DPart?, r: Float, g: Float, b: Float, e: Entity, bilinear: Boolean)`, `enableBilinear()`, `disableBilinear()`, `disableCulling()`, `enableCulling()`, `disableTexture()`, `enableTexture()`, `disableLight()`, `enableLight()`, `enableBlend()`, `disableBlend()`, `drawIcon(type: ItemRenderType)`, `drawIcon(type: ItemRenderType, icon: ResourceLocation?)`, `drawEnergyBare(type: ItemRenderType, e: Float)`, `bindTexture(resource: ResourceLocation?)`, `ledOnOffColor(on: Boolean)`, `ledOnOffColorC(on: Boolean)`, `drawLight(part: Obj3DPart?)`, `drawLightNoBind(part: Obj3DPart?)`, `drawGuiBackground(ressource: ResourceLocation?, guiScreen: GuiScreen, xSize: Int, ySize: Int)`, `drawLight(part: Obj3DPart?, angle: Float, x: Float, y: Float, z: Float)`, `glDefaultColor()`, `drawEntityItem(entityItem: EntityItem?, x: Double, y: Double, z: Double, roty: Float, scale: Float)`, `drawConnectionPinSixNode(d: Float, w: Float, h: Float)`, `drawConnectionPinSixNode(front: LRDU, dList: FloatArray, w: Float, h: Float)`, `mc()`, `guiScale()`, `drawItemStack(par1ItemStack: ItemStack?, x: Int, y: Int, @Suppress("UNUSED_PARAMETER")`, `clientDistanceTo(e: Entity?)`, `clientDistanceTo(t: TransparentNodeEntity?)`, `getLight(w: World, x: Int, y: Int, z: Int)`, `disableDepthTest()`, `enableDepthTest()`, `sendPacketToServer(bos: ByteArrayOutputStream)`, `glGenListsSafe()`, `glDeleteListsSafe(id: Int)`, `glDeleteListsAllSafe()`, `showItemTooltip(details: List<String>, realismDetails: List<String>, realisticEnum: RealisticEnum?, dst: MutableList<String>)`, `isShiftHeld()`, `isControlHeld()`, `getWeather(world: World)`
- **`kotlin/mods/eln/misc/Version.kt`** — классы: `Version`
  - Функции: `print()`, `printColor()`, `main(args: Array<String>)`
- **`kotlin/mods/eln/misc/VoltageLevelColor.kt`** — классы: `class`
  - Функции: `drawIconBackground(type: ItemRenderType)`, `setGLColor()`, `fromVoltage(voltage: Double)`, `fromCable(descriptor: ElectricalCableDescriptor?)`, `fromCable(descriptor: CurrentCableDescriptor?)`
- **`kotlin/mods/eln/misc/WindProcess.kt`** — классы: `WindProcess`
  - Функции: `process(time: Double)`, `newWindTarget()`, `getWind(y: Int)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`

### Пакет `mods.eln.mqtt` (8 файлов)
Интеграция с протоколом MQTT (внешний мониторинг и управление сигналами).

- **`kotlin/mods/eln/mqtt/MqttManager.kt`** — классы: `MqttManager`
  - Функции: `init()`, `refreshConfiguration()`, `addListener(listener: (MqttConfiguration)`, `removeListener(listener: (MqttConfiguration)`, `getConfig()`, `getServerByName(name: String?)`, `getClient(name: String)`, `shutdown()`, `readConfiguration()`, `writeConfiguration(configuration: MqttConfiguration)`, `readWorldData(tag: NBTTagCompound?)`, `writeWorldData(tag: NBTTagCompound)`, `applyGlobalToggle(source: MqttConfiguration)`
- **`kotlin/mods/eln/mqtt/MqttMeterManager.kt`** — классы: `MqttMeterManager`, `MeterSubscription`, `MeterInfoState`
  - Функции: `ensureSubscription(meterId: String, coordinate: Coordinate, serverConfig: MqttServerConfig, commandHandler: (MqttMeterCommand)`, `publishSnapshot(snapshot: MqttMeterSnapshot)`, `release(coordinate: Coordinate)`, `publishInfoIfNeeded(client: SimpleMqttClient, baseTopic: String, snapshot: MqttMeterSnapshot)`, `publishText(client: SimpleMqttClient, topic: String, value: Any, retain: Boolean = false)`, `topicFor(prefix: String, meterId: String)`, `keyOf(coordinate: Coordinate)`
- **`kotlin/mods/eln/mqtt/MqttMeterRegistry.kt`** — классы: `MqttMeterRegistry`, `RegistryEntry`
  - Функции: `ensureMeterId(coordinate: Coordinate?, requestedId: String?)`, `release(coordinate: Coordinate?)`, `readFromNbt(tag: NBTTagCompound?)`, `writeToNbt(tag: NBTTagCompound)`, `generateUniqueId()`, `generateCandidate()`, `keyOf(coordinate: Coordinate)`
- **`kotlin/mods/eln/mqtt/MqttSignalControllerManager.kt`** — классы: `MqttSignalControllerManager`, `ControllerSubscription`, `ControllerInfoState`
  - Функции: `publishSnapshot(snapshot: MqttSignalControllerSnapshot)`, `release(coordinate: Coordinate)`, `publishEmptyRetained(client: SimpleMqttClient, topic: String)`, `publishText(client: SimpleMqttClient, topic: String, value: Any, retain: Boolean = false)`, `topicFor(prefix: String, controllerId: String)`, `keyOf(coordinate: Coordinate)`, `parseNormalized(payload: ByteArray)`, `parseVolts(payload: ByteArray)`, `clampVoltage(voltage: Double)`
- **`kotlin/mods/eln/mqtt/MqttSignalControllerRegistry.kt`** — классы: `MqttSignalControllerRegistry`, `RegistryEntry`
  - Функции: `ensureControllerId(coordinate: Coordinate?, requestedId: String?)`, `release(coordinate: Coordinate?)`, `readFromNbt(tag: NBTTagCompound?)`, `writeToNbt(tag: NBTTagCompound)`, `generateUniqueId()`, `generateCandidate()`, `keyOf(coordinate: Coordinate)`
- **`kotlin/mods/eln/mqtt/MqttSubscriptionHandle.kt`** — классы: `MqttSubscriptionHandle`
  - Функции: `close()`
- **`kotlin/mods/eln/mqtt/MqttTypes.kt`** — классы: `MqttServerConfig`, `MqttConfiguration`, `MqttMeterInfo`, `MqttMeterSnapshot`, `MqttMeterCommand`, `Reset`, `SetStatus`, `MqttSignalControllerInfo`, `class`, `class`, `SignalPortSnapshot`, `MqttSignalControllerSnapshot`, `MqttSignalControllerCommand`, `SetPortVoltage`
  - Функции: `fromOrdinal(index: Int)`, `next()`, `fromOrdinal(index: Int)`
- **`kotlin/mods/eln/mqtt/SimpleMqttClient.kt`** — классы: `TopicListener`, `SimpleMqttClient`
  - Функции: `publish(topic: String, payload: ByteArray, retain: Boolean = false)`, `subscribe(topic: String, callback: (String, ByteArray)`, `shutdown()`, `removeSubscription(topic: String, listener: TopicListener)`, `loop()`, `connect()`, `processIncoming()`, `handlePacket(packetType: Int, payload: ByteArray, header: Int)`, `handleConnAck(payload: ByteArray)`, `handlePublish(header: Int, payload: ByteArray)`, `checkKeepAlive()`, `sendConnect()`, `sendSubscribe(topic: String)`, `sendUnsubscribe(topic: String)`, `sendPacket(type: Int, data: ByteArray)`, `encodeString(value: String)`, `encodeLength(length: Int)`, `readRemainingLength(input: DataInputStream)`, `nextPacketId()`, `buildClientId()`, `closeSocket()`

### Пакет `mods.eln.node` (51 файлов)
Базовая узловая архитектура мира (`NodeBase`, `SixNode`, `TransparentNode`, `SimpleNode`, прокси инвентаря).

- **`kotlin/mods/eln/node/AutoAcceptInventoryProxy.kt`** — классы: `AutoAcceptInventoryProxy`, `ExistingItemHandler`, `SimpleItemDropper`, `ItemAcceptor`, `ItemAcceptorIfEmpty`, `ItemAcceptorIfIncrement`, `ItemAcceptorAlways`
  - Функции: `handleExistingInventoryItem(itemStack: ItemStack)`, `handleExistingInventoryItem(itemStack: ItemStack)`, `take(itemStack: ItemStack?, inventory: IInventory)`, `take(itemStack: ItemStack?, inventory: IInventory)`, `take(itemStack: ItemStack?, inventory: IInventory)`, `take(itemStack: ItemStack?, inventory: IInventory)`, `acceptIfEmpty(index: Int, vararg types: Class<out Any>)`, `acceptIfIncrement(index: Int, maxItems: Int, vararg types: Class<out Any>)`, `take(itemStack: ItemStack?)`, `takeFrom(inv: InventoryPlayer, nodeElement: INodeElement?, publish: Boolean = false, notifyInventoryChange: Boolean = false, matchDescriptor: GenericItemUsingDamageDescriptor? = null)`
- **`kotlin/mods/eln/node/GhostNode.kt`** — классы: `GhostNode`
  - Функции: `mustBeSaved()`
- **`kotlin/mods/eln/node/INodeContainer.kt`** — классы: `INodeContainer`
- **`kotlin/mods/eln/node/INodeElement.kt`** — классы: `INodeElement`
  - Функции: `needPublish()`, `reconnect()`, `inventoryChange(inventory: IInventory?)`
- **`kotlin/mods/eln/node/INodeEntity.kt`** — классы: `INodeEntity`
  - Функции: `serverPublishUnserialize(stream: DataInputStream)`, `serverPacketUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `newContainer(side: Direction, player: EntityPlayer)`
- **`kotlin/mods/eln/node/ISixNodeCache.kt`** — классы: `ISixNodeCache`
  - Функции: `accept(stack: ItemStack)`, `getMeta(stack: ItemStack)`
- **`kotlin/mods/eln/node/IThermalDestructorDescriptor.kt`** — классы: `IThermalDestructorDescriptor`
- **`kotlin/mods/eln/node/ITileEntitySpawnClient.kt`** — классы: `ITileEntitySpawnClient`
  - Функции: `tileEntityNeighborSpawn()`
- **`kotlin/mods/eln/node/IVoltageDestructorDescriptor.kt`** — классы: `IVoltageDestructorDescriptor`
- **`kotlin/mods/eln/node/Node.kt`** — классы: `Node`
  - Функции: `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `publishSerialize(stream: DataOutputStream)`, `isProvidingWeakPower(side: Direction?)`, `canConnectRedstone()`
- **`kotlin/mods/eln/node/NodeBase.kt`** — классы: `NodeBase`
  - Функции: `mustBeSaved()`, `networkUnserialize(stream: DataInputStream, player: EntityPlayerMP?)`, `notifyNeighbor()`, `neighborBlockRead()`, `hasGui(side: Direction)`, `onNeighborBlockChange()`, `isBlockWrappable(direction: Direction)`, `isBlockOpaque(direction: Direction)`, `physicalSelfDestruction(explosionStrength: Float)`, `onBlockPlacedBy(coordinate: Coordinate, front: Direction, entityLiving: EntityLivingBase?, itemStack: ItemStack?)`, `initializeFromThat(front: Direction, entityLiving: EntityLivingBase?, itemStack: ItemStack?)`, `getNeighbor(direction: Direction)`, `onBreakBlock()`, `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `reconnect()`, `getSideConnectionMask(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getElectricalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `checkCanStay(onCreate: Boolean)`, `connectJob()`, `disconnectJob()`, `externalDisconnect(side: Direction?, lrdu: LRDU?)`, `newConnectionAt(connection: NodeConnection?, isA: Boolean)`, `connectInit()`, `connect()`, `disconnect()`, `nodeAutoSave()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `readConfigTool(side: Direction?, tag: NBTTagCompound?, invoker: EntityPlayer?)`, `writeConfigTool(side: Direction?, tag: NBTTagCompound?, invoker: EntityPlayer?)`, `isINodeProcess(process: IProcess)`, `publishSerialize(stream: DataOutputStream)`, `preparePacketForClient(stream: DataOutputStream)`, `sendPacketToClient(bos: ByteArrayOutputStream?, player: EntityPlayerMP?)`, `sendPacketToAllClient(bos: ByteArrayOutputStream?, range: Double = 100000.0)`, `publishToAllPlayer()`, `publishToPlayer(player: EntityPlayerMP?)`, `dropItem(itemStack: ItemStack?)`, `dropInventory(inventory: IInventory?)`, `initializeFromNBT()`, `globalBoot()`, `needPublish()`, `unload()`, `isBlockWrappable(block: Block, w: World?, x: Int, y: Int, z: Int)`, `tryConnectTwoNode(nodeA: NodeBase, directionA: Direction, lrduA: LRDU, nodeB: NodeBase, directionB: Direction, lrduB: LRDU)`, `compareConnectionMask(mask1: Int, mask2: Int)`
- **`kotlin/mods/eln/node/NodeBlock.kt`** — классы: `NodeBlock`
  - Функции: `getBlockHardness(world: World, x: Int, y: Int, z: Int)`, `isProvidingWeakPower(block: IBlockAccess, x: Int, y: Int, z: Int, side: Int)`, `canConnectRedstone(block: IBlockAccess, x: Int, y: Int, z: Int, side: Int)`, `isOpaqueCube()`, `renderAsNormalBlock()`, `getRenderType()`, `getLightValue(world: IBlockAccess, x: Int, y: Int, z: Int)`, `onBlockPlacedBy(world: World, x: Int, y: Int, z: Int, front: Direction?, entityLiving: EntityLivingBase?, metadata: Int)`, `onBlockAdded(par1World: World, x: Int, y: Int, z: Int)`, `breakBlock(par1World: World, x: Int, y: Int, z: Int, par5: Block, par6: Int)`, `onNeighborBlockChange(world: World, x: Int, y: Int, z: Int, b: Block)`, `damageDropped(metadata: Int)`, `onBlockActivated(world: World, x: Int, y: Int, z: Int, entityPlayer: EntityPlayer, side: Int, vx: Float, vy: Float, vz: Float)`, `hasTileEntity(metadata: Int)`, `createTileEntity(var1: World, meta: Int)`
- **`kotlin/mods/eln/node/NodeBlockEntity.kt`** — классы: `NodeBlockEntity`
  - Функции: `serverPublishUnserialize(stream: DataInputStream)`, `serverPacketUnserialize(stream: DataInputStream)`, `isProvidingWeakPower(side: Direction?)`, `newContainer(side: Direction, player: EntityPlayer)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `getRenderBoundingBox()`, `cameraDrawOptimisation()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getMaxRenderDistanceSquared()`, `canUpdate()`, `updateEntity()`, `onBlockAdded()`, `onBreakBlock()`, `onChunkUnload()`, `destructor()`, `invalidate()`, `onBlockActivated(entityPlayer: EntityPlayer?, side: Direction?, vx: Float, vy: Float, vz: Float)`, `onNeighborBlockChange()`, `getDescriptionPacket()`, `preparePacketForServer(stream: DataOutputStream)`, `sendPacketToServer(bos: ByteArrayOutputStream?)`, `getCableRender(side: Direction, lrdu: LRDU)`, `getCableDry(side: Direction?, lrdu: LRDU?)`, `canConnectRedstone(@Suppress("UNUSED_PARAMETER")`, `clientRefresh(deltaT: Float)`, `getEntity(x: Int, y: Int, z: Int)`
- **`kotlin/mods/eln/node/NodeBlockItem.kt`** — классы: `NodeBlockItem`
  - Функции: `getMetadata(damageValue: Int)`
- **`kotlin/mods/eln/node/NodeConnection.kt`** — классы: `NodeConnection`
  - Функции: `destroy()`, `addConnection(ec: ElectricalConnection)`, `addConnection(tc: ThermalConnection)`
- **`kotlin/mods/eln/node/NodeEntityClientSender.kt`** — классы: `NodeEntityClientSender`
  - Функции: `preparePacketForServer(stream: DataOutputStream)`, `sendPacketToServer(bos: ByteArrayOutputStream?)`, `clientSendBoolean(id: Byte, value: Boolean)`, `clientSendId(id: Byte)`, `clientSendString(id: Byte, str: String)`, `clientSendFloat(id: Byte, str: Float)`, `clientSendInt(id: Byte, str: Int)`, `clientSendDouble(id: Byte, num: Double)`
- **`kotlin/mods/eln/node/NodeManager.kt`** — классы: `NodeManager`
  - Функции: `addNode(node: NodeBase)`, `removeNode(node: NodeBase?)`, `removeCoordonate(c: Coordinate?)`, `isDirty()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getNodeFromCoordonate(nodeCoordinate: Coordinate?)`, `getTransparentNodeFromCoordinate(coord: Coordinate?)`, `loadFromNbt(nbt: NBTTagCompound?)`, `saveToNbt(nbt: NBTTagCompound, dim: Int)`, `clear()`, `unload(dimensionId: Int)`, `registerUuid(uuid: String, classType: Class<*>)`
- **`kotlin/mods/eln/node/NodeManagerNbt.kt`** — классы: `NodeManagerNbt`
  - Функции: `isDirty()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`
- **`kotlin/mods/eln/node/NodePeriodicPublishProcess.kt`** — классы: `NodePeriodicPublishProcess`
  - Функции: `process(time: Double)`, `reconfigure(base: Double, random: Double)`
- **`kotlin/mods/eln/node/NodeServer.kt`** — классы: `NodeServer`
  - Функции: `init()`, `stop()`, `tick(event: ServerTickEvent)`
- **`kotlin/mods/eln/node/Synchronizable.kt`** — классы: `Synchronizable`
- **`kotlin/mods/eln/node/published.kt`** — классы: `published`
  - Функции: `getValue(thisRef: INodeElement, property: KProperty<*>)`, `setValue(thisRef: INodeElement, property: KProperty<*>, value: T)`
- **`kotlin/mods/eln/node/simple/DescriptorBase.kt`** — классы: `DescriptorBase`
- **`kotlin/mods/eln/node/simple/DescriptorManager.kt`** — классы: `DescriptorManager`
  - Функции: `put(key: Any, value: Any)`
- **`kotlin/mods/eln/node/simple/SimpleNode.kt`** — классы: `SimpleNode`
  - Функции: `getDescriptor()`, `applayFrontToMetadata()`, `initializeFromThat(front: Direction, entityLiving: EntityLivingBase?, itemStack: ItemStack?)`, `initializeFromNBT()`, `initialize()`, `publishSerialize(stream: DataOutputStream)`, `connectJob()`, `disconnectJob()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`
- **`kotlin/mods/eln/node/simple/SimpleNodeBlock.kt`** — классы: `SimpleNodeBlock`
  - Функции: `setDescriptorKey(descriptorKey: String?)`, `setDescriptor(descriptor: DescriptorBase)`, `getFrontForPlacement(e: EntityLivingBase?)`, `newNode()`, `getNode(world: World, x: Int, y: Int, z: Int)`, `getEntity(world: World, x: Int, y: Int, z: Int)`, `removedByPlayer(world: World, entityPlayer: EntityPlayer, x: Int, y: Int, z: Int, willHarvest: Boolean)`, `onBlockAdded(par1World: World, x: Int, y: Int, z: Int)`, `breakBlock(par1World: World, x: Int, y: Int, z: Int, par5: Block, par6: Int)`, `onNeighborBlockChange(world: World, x: Int, y: Int, z: Int, b: Block)`, `onBlockActivated(world: World, x: Int, y: Int, z: Int, entityPlayer: EntityPlayer, side: Int, vx: Float, vy: Float, vz: Float)`
- **`kotlin/mods/eln/node/simple/SimpleNodeEntity.kt`** — классы: `SimpleNodeEntity`
  - Функции: `onBlockPlacedBy(Direction front, EntityLivingBase entityLiving, int metadata)`, `onBlockAdded()`, `onBreakBlock()`, `onChunkUnload()`, `destructor()`, `invalidate()`, `onBlockActivated(entityPlayer: EntityPlayer?, side: Direction?, vx: Float, vy: Float, vz: Float)`, `onNeighborBlockChange()`, `serverPublishUnserialize(stream: DataInputStream)`, `serverPacketUnserialize(stream: DataInputStream)`, `getDescriptionPacket()`, `newContainer(side: Direction, player: EntityPlayer)`, `newGuiDraw(side: Direction, player: EntityPlayer)`
- **`kotlin/mods/eln/node/simple/SimpleNodeItem.kt`** — классы: `SimpleNodeItem`
  - Функции: `placeBlockAt(stack: ItemStack, player: EntityPlayer, world: World, x: Int, y: Int, z: Int, side: Int, hitX: Float, hitY: Float, hitZ: Float, metadata: Int)`
- **`kotlin/mods/eln/node/six/SixNode.kt`** — классы: `SixNode`
  - Функции: `getElement(side: Direction)`, `canConnectRedstone()`, `isProvidingWeakPower(side: Direction?)`, `createSubBlock(itemStack: ItemStack, direction: Direction, player: EntityPlayer?)`, `playerAskToBreakSubBlock(entityPlayer: EntityPlayerMP?, direction: Direction)`, `deleteSubBlock(entityPlayer: EntityPlayerMP?, direction: Direction)`, `readFromNBT(nbt: NBTTagCompound)`, `nodeAutoSave()`, `writeToNBT(nbt: NBTTagCompound)`, `getSideEnable(direction: Direction)`, `getElectricalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getThermalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getSideConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `readConfigTool(side: Direction?, tag: NBTTagCompound?, invoker: EntityPlayer?)`, `writeConfigTool(side: Direction?, tag: NBTTagCompound?, invoker: EntityPlayer?)`, `publishSerialize(stream: DataOutputStream)`, `preparePacketForClient(stream: DataOutputStream, e: SixNodeElement)`, `initializeFromNBT()`, `connectInit()`, `connectJob()`, `disconnectJob()`, `tryConnectTwoInternalElement(side: Direction, element: SixNodeElement, lrdu: LRDU, otherSide: Direction, otherElement: SixNodeElement, otherLRDU: LRDU)`, `newConnectionAt(connection: NodeConnection?, isA: Boolean)`, `externalDisconnect(side: Direction?, lrdu: LRDU?)`, `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui(side: Direction)`, `getInventory(side: Direction)`, `newContainer(side: Direction, player: EntityPlayer)`, `physicalSelfDestructionExplosionStrength()`, `recalculateLightValue()`, `networkUnserialize(stream: DataInputStream, player: EntityPlayerMP?)`, `hasVolume()`, `globalBoot()`, `unload()`
- **`kotlin/mods/eln/node/six/SixNodeBlock.kt`** — классы: `SixNodeBlock`
  - Функции: `getPickBlock(target: MovingObjectPosition, world: World, x: Int, y: Int, z: Int, player: EntityPlayer)`, `registerBlockIcons(r: IIconRegister)`, `getCollisionBoundingBoxFromPool(par1World: World, par2: Int, par3: Int, par4: Int)`, `hasVolume(world: World, x: Int, y: Int, z: Int)`, `getBlockHardness(world: World, x: Int, y: Int, z: Int)`, `getDamageValue(world: World?, x: Int, y: Int, z: Int)`, `getEntity(world: IBlockAccess, x: Int, y: Int, z: Int)`, `getSubBlocks(par1: Item, tab: CreativeTabs?, subItems: List<*>?)`, `isOpaqueCube()`, `renderAsNormalBlock()`, `getRenderType()`, `colorMultiplier(p_149720_1_: IBlockAccess, p_149720_2_: Int, p_149720_3_: Int, p_149720_4_: Int)`, `getItemDropped(p_149650_1_: Int, p_149650_2_: Random, p_149650_3_: Int)`, `quantityDropped(par1Random: Random)`, `getIcon(w: IBlockAccess, x: Int, y: Int, z: Int, side: Int)`, `isReplaceable(world: IBlockAccess, x: Int, y: Int, z: Int)`, `canPlaceBlockOnSide(par1World: World, par2: Int, par3: Int, par4: Int, par5: Int)`, `canPlaceBlockAt(par1World: World, par2: Int, par3: Int, par4: Int)`, `onBlockPlacedBy(world: World, x: Int, y: Int, z: Int, front: Direction?, entityLiving: EntityLivingBase?, metadata: Int)`, `removedByPlayer(world: World, entityPlayer: EntityPlayer, x: Int, y: Int, z: Int, willHarvest: Boolean)`, `breakBlock(par1World: World, x: Int, y: Int, z: Int, par5: Block, par6: Int)`, `onNeighborBlockChange(world: World, x: Int, y: Int, z: Int, b: Block)`, `collisionRayTrace(world: World, x: Int, y: Int, z: Int, start: Vec3, end: Vec3)`, `collisionRayTrace(world: World, x: Int, y: Int, z: Int, entityLiving: EntityPlayer)`, `getIfOtherBlockIsSolid(world: World, x: Int, y: Int, z: Int, direction: Direction)`, `nodeHasCache(world: IBlockAccess, x: Int, y: Int, z: Int)`, `getLightOpacity(w: IBlockAccess, x: Int, y: Int, z: Int)`, `getSelectedBoundingBoxFromPool(w: World, x: Int, y: Int, z: Int)`, `isIn(value: Double, min: Double, max: Double)`
- **`kotlin/mods/eln/node/six/SixNodeCacheStd.kt`** — классы: `SixNodeCacheStd`
  - Функции: `accept(stack: ItemStack)`, `getMeta(stack: ItemStack)`
- **`kotlin/mods/eln/node/six/SixNodeDescriptor.kt`** — классы: `SixNodeDescriptor`
  - Функции: `handleRenderType(item: ItemStack, type: ItemRenderType)`, `shouldUseRenderHelper(type: ItemRenderType, item: ItemStack, helper: ItemRendererHelper)`, `shouldUseRenderHelperEln(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `renderItem(type: ItemRenderType, item: ItemStack, vararg data: Any)`, `hasVolume()`, `canBePlacedOnSide(player: EntityPlayer?, c: Coordinate?, side: Direction)`, `canBePlacedOnSide(player: EntityPlayer?, side: Direction)`, `hasGhostGroup()`, `getGhostGroup(side: Direction?, front: LRDU?)`, `setPlaceDirection(d: Direction)`, `setPlaceDirection(d: Array<Direction>)`, `checkCanPlace(coord: Coordinate?, direction: Direction, front: LRDU?)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`
- **`kotlin/mods/eln/node/six/SixNodeElement.kt`** — классы: `SixNodeElement`
  - Функции: `inventoryChange(inventory: IInventory?)`, `inventoryChanged()`, `play(s: SoundCommand)`, `onBlockActivatedRotate(entityPlayer: EntityPlayer?)`, `sendPacketToAllClient(bos: ByteArrayOutputStream?)`, `sendPacketToAllClient(bos: ByteArrayOutputStream?, range: Double)`, `sendPacketToClient(bos: ByteArrayOutputStream?, player: EntityPlayerMP?)`, `describeSimOwner()`, `notifyNeighbor()`, `connectJob()`, `networkUnserialize(stream: DataInputStream)`, `networkUnserialize(stream: DataInputStream, player: EntityPlayerMP?)`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `preparePacketForClient(stream: DataOutputStream?)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `newConnectionAt(connection: NodeConnection?, isA: Boolean)`, `multiMeterString()`, `thermoMeterString()`, `networkSerialize(stream: DataOutputStream)`, `initialize()`, `stop(uuid: Int)`, `destroy(entityPlayer: EntityPlayerMP?)`, `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `reconnect()`, `needPublish()`, `disconnectJob()`, `canConnectRedstone()`, `ghostDestroyed(UUID: Int)`, `ghostBlockActivated(UUID: Int, entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `selfDestroy()`, `getUuid()`, `useUuid()`, `globalBoot()`, `unload()`, `playerAskToBreak()`, `getWaila()`
- **`kotlin/mods/eln/node/six/SixNodeElementInventory.kt`** — классы: `SixNodeElementInventory`
  - Функции: `getSizeInventory()`, `getStackInSlot(slot: Int)`, `decrStackSize(slot: Int, amt: Int)`, `getStackInSlotOnClosing(slot: Int)`, `setInventorySlotContents(slot: Int, stack: ItemStack?)`, `getInventoryName()`, `getInventoryStackLimit()`, `isUseableByPlayer(player: EntityPlayer)`, `openInventory()`, `closeInventory()`, `markDirty()`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `isItemValidForSlot(i: Int, itemstack: ItemStack)`, `hasCustomInventoryName()`
- **`kotlin/mods/eln/node/six/SixNodeElementRender.kt`** — классы: `SixNodeElementRender`
  - Функции: `needRedrawCable()`, `drawPowerPin(d: FloatArray?)`, `drawPowerPin(front: LRDU?, d: FloatArray?)`, `drawPowerPinWhite(front: LRDU?, d: FloatArray?)`, `drawSignalPin(d: FloatArray?)`, `drawSignalPin(front: LRDU?, d: FloatArray?)`, `newConnectionType(connectionType: CableRenderType?)`, `drawCables()`, `draw()`, `drawCableAuto()`, `glListEnable()`, `glListCall()`, `glListDraw()`, `isProvidingWeakPower(side: Direction?)`, `publishUnserialize(stream: DataInputStream)`, `singleUnserialize(@Suppress("UNUSED_PARAMETER")`, `getUuid()`, `usedUuid()`, `play(s: SoundCommand)`, `destructor()`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `preparePacketForServer(stream: DataOutputStream)`, `sendPacketToServer(bos: ByteArrayOutputStream?)`, `getCableRender(lrdu: LRDU)`, `getCableDry(lrdu: LRDU?)`, `clientSetFloat(id: Int, value: Float)`, `clientSetFloat(id: Int, value1: Float, value2: Float)`, `clientSetDouble(id: Byte, value: Double)`, `clientSetString(id: Byte, text: String)`, `clientSetInt(id: Byte, value: Int)`, `clientSetByte(id: Byte, value: Byte)`, `clientSend(id: Int)`, `cameraDrawOptimisation()`, `serverPacketUnserialize(stream: DataInputStream?)`, `notifyNeighborSpawn()`, `addLoopedSound(loopedSound: LoopedSound?)`, `refresh(deltaT: Float)`
- **`kotlin/mods/eln/node/six/SixNodeEntity.kt`** — классы: `SixNodeEntity`
  - Функции: `serverPublishUnserialize(stream: DataInputStream)`, `serverPacketUnserialize(stream: DataInputStream)`, `getSyncronizedSideEnable(direction: Direction)`, `newContainer(side: Direction, player: EntityPlayer)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `getCableRender(side: Direction, lrdu: LRDU)`, `getCableDry(side: Direction?, lrdu: LRDU?)`, `cameraDrawOptimisation()`, `destructor()`, `getDamageValue(world: World, @Suppress("UNUSED_PARAMETER")`, `hasVolume(@Suppress("UNUSED_PARAMETER")`, `tileEntityNeighborSpawn()`, `clientRefresh(deltaT: Float)`, `isProvidingWeakPower(side: Direction?)`
- **`kotlin/mods/eln/node/six/SixNodeItem.kt`** — классы: `SixNodeItem`
  - Функции: `getMetadata(damageValue: Int)`, `onItemUse(stack: ItemStack, player: EntityPlayer, world: World, x: Int, y: Int, z: Int, side: Int, hitX: Float, hitY: Float, hitZ: Float)`, `func_150936_a(par1World: World, x: Int, y: Int, z: Int, par5: Int, par6EntityPlayer: EntityPlayer, par7ItemStack: ItemStack)`, `isStackValidToPlace(stack: ItemStack?)`, `placeBlockAt(stack: ItemStack, player: EntityPlayer, world: World, x: Int, y: Int, z: Int, side: Int, hitX: Float, hitY: Float, hitZ: Float, metadata: Int)`, `handleRenderType(item: ItemStack, type: ItemRenderType)`, `shouldUseRenderHelper(type: ItemRenderType, item: ItemStack, helper: ItemRendererHelper)`, `shouldUseRenderHelperEln(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `renderItem(type: ItemRenderType, item: ItemStack, vararg data: Any)`
- **`kotlin/mods/eln/node/six/SixNodeItemSlot.kt`** — классы: `SixNodeItemSlot`
  - Функции: `isItemValid(itemStack: ItemStack)`, `getSlotStackLimit()`
- **`kotlin/mods/eln/node/six/SixNodeRender.kt`** — классы: `SixNodeRender`
  - Функции: `renderTileEntityAt(entity: TileEntity, x: Double, y: Double, z: Double, var8: Float)`
- **`kotlin/mods/eln/node/transparent/EntityMetaTag.kt`** — классы: `class`
- **`kotlin/mods/eln/node/transparent/TransparentNode.kt`** — классы: `TransparentNode`, `class`
  - Функции: `nodeAutoSave()`, `onNeighborBlockChange()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `onBreakBlock()`, `getElectricalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getThermalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getSideConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `readConfigTool(side: Direction?, tag: NBTTagCompound?, invoker: EntityPlayer?)`, `writeConfigTool(side: Direction?, tag: NBTTagCompound?, invoker: EntityPlayer?)`, `publishSerialize(stream: DataOutputStream)`, `initializeFromThat(front: Direction, entityLiving: EntityLivingBase?, itemStack: ItemStack?)`, `initializeFromNBT()`, `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui(side: Direction)`, `getInventory(@Suppress("UNUSED_PARAMETER")`, `newContainer(side: Direction, player: EntityPlayer)`, `networkUnserialize(stream: DataInputStream, player: EntityPlayerMP?)`, `connectJob()`, `disconnectJob()`, `checkCanStay(onCreate: Boolean)`, `dropElement(entityPlayer: EntityPlayerMP?)`, `unload()`
- **`kotlin/mods/eln/node/transparent/TransparentNodeBlock.kt`** — классы: `TransparentNodeBlock`
  - Функции: `getSubBlocks(par1: Item, tab: CreativeTabs?, subItems: List<*>?)`, `isOpaqueCube()`, `renderAsNormalBlock()`, `getRenderType()`, `removedByPlayer(world: World, entityPlayer: EntityPlayer, x: Int, y: Int, z: Int, willHarvest: Boolean)`, `getDamageValue(world: World, x: Int, y: Int, z: Int)`, `getLightOpacity(world: IBlockAccess, x: Int, y: Int, z: Int)`, `getItemDropped(meta: Int, random: Random, fortune: Int)`, `quantityDropped(par1Random: Random)`, `canPlaceBlockOnSide(par1World: World, par2: Int, par3: Int, par4: Int, par5: Int)`, `addCollisionBoxesToList(world: World, x: Int, y: Int, z: Int, par5AxisAlignedBB: AxisAlignedBB, list: List<*>?, entity: Entity?)`, `createTileEntity(var1: World, meta: Int)`
- **`kotlin/mods/eln/node/transparent/TransparentNodeDescriptor.kt`** — классы: `TransparentNodeDescriptor`
  - Функции: `handleRenderType(item: ItemStack, type: ItemRenderType)`, `shouldUseRenderHelper(type: ItemRenderType, item: ItemStack, helper: ItemRendererHelper)`, `shouldUseRenderHelperEln(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `renderItem(type: ItemRenderType, item: ItemStack, vararg data: Any)`, `objItemScale(obj: Obj3D?)`, `mustHaveFloor()`, `mustHaveCeiling()`, `mustHaveWall()`, `mustHaveWallFrontInverse()`, `checkCanPlace(coord: Coordinate?, front: Direction)`, `getFrontFromPlace(side: Direction, entityLiving: EntityLivingBase?)`, `getGhostGroupFront(front: Direction?)`, `addCollisionBoxesToList(par5AxisAlignedBB: AxisAlignedBB, list: MutableList<AxisAlignedBB?>, world: World?, x: Int, y: Int, z: Int)`
- **`kotlin/mods/eln/node/transparent/TransparentNodeElement.kt`** — классы: `TransparentNodeElement`
  - Функции: `serialiseItemStack(stream: DataOutputStream?, stack: ItemStack?)`, `describeSimOwner()`, `connectJob()`, `disconnectJob()`, `onGroundedChangedByClient()`, `networkUnserialize(stream: DataInputStream, @Suppress("UNUSED_PARAMETER")`, `networkUnserialize(stream: DataInputStream)`, `hasGui()`, `preparePacketForClient(stream: DataOutputStream?)`, `sendIdToAllClient(id: Byte)`, `sendStringToAllClient(id: Byte, str: String)`, `sendPacketToAllClient(bos: ByteArrayOutputStream)`, `newContainer(side: Direction, player: EntityPlayer)`, `getFluidHandler()`, `onNeighborBlockChange()`, `checkCanStay(@Suppress("UNUSED_PARAMETER")`, `selfDestroy()`, `stop(uuid: Int)`, `onBreakElement()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `networkSerialize(stream: DataOutputStream)`, `initializeFromThat(front: Direction, @Suppress("UNUSED_PARAMETER")`, `initialize()`, `readItemStackNBT(nbt: NBTTagCompound?)`, `getItemStackNBT()`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `reconnect()`, `needPublish()`, `connect()`, `disconnect()`, `inventoryChange(inventory: IInventory?)`, `getLightOpacity()`, `ghostDestroyed(UUID: Int)`, `ghostBlockActivated(UUID: Int, entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `world()`, `coordinate()`, `getUuid()`, `useUuid()`, `play(s: SoundCommand)`, `unload()`, `getWaila()`
- **`kotlin/mods/eln/node/transparent/TransparentNodeElementInventory.kt`** — классы: `TransparentNodeElementInventory`
  - Функции: `getSizeInventory()`, `getStackInSlot(slot: Int)`, `decrStackSize(slot: Int, amt: Int)`, `getStackInSlotOnClosing(slot: Int)`, `setInventorySlotContents(slot: Int, stack: ItemStack?)`, `getInventoryName()`, `getInventoryStackLimit()`, `isUseableByPlayer(player: EntityPlayer)`, `openInventory()`, `closeInventory()`, `markDirty()`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `isItemValidForSlot(i: Int, itemstack: ItemStack)`, `hasCustomInventoryName()`, `getAccessibleSlotsFromSide(side: Int)`, `canInsertItem(slot: Int, stack: ItemStack?, side: Int)`, `canExtractItem(slot: Int, stack: ItemStack?, side: Int)`
- **`kotlin/mods/eln/node/transparent/TransparentNodeElementRender.kt`** — классы: `TransparentNodeElementRender`
  - Функции: `unserializeItemStackToEntityItem(stream: DataInputStream?, old: EntityItem?)`, `drawEntityItem(entityItem: EntityItem?, x: Double, y: Double, z: Double, roty: Float, scale: Float)`, `glCableTransform(inverse: Direction)`, `draw()`, `networkUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `preparePacketForServer(stream: DataOutputStream?)`, `sendPacketToServer(bos: ByteArrayOutputStream?)`, `clientSetGrounded(value: Boolean)`, `clientSendBoolean(id: Byte, value: Boolean)`, `clientSendId(id: Byte)`, `clientSendString(id: Byte, str: String)`, `clientSendFloat(id: Byte, str: Float)`, `clientSendInt(id: Byte, str: Int)`, `cameraDrawOptimisation()`, `getCableRenderSide(side: Direction, lrdu: LRDU)`, `drawCable(side: Direction, render: CableRenderDescriptor?, connection: LRDUMask, renderPreProcess: CableRenderType?)`, `drawCable(side: Direction, render: CableRenderDescriptor?, connection: LRDUMask, renderPreProcess: CableRenderType?, drawBottom: Boolean)`, `notifyNeighborSpawn()`, `serverPacketUnserialize(stream: DataInputStream?)`, `coordinate()`, `getUuid()`, `usedUuid()`, `play(s: SoundCommand)`, `addLoopedSound(loopedSound: LoopedSound?)`, `destructor()`, `refresh(deltaT: Float)`
- **`kotlin/mods/eln/node/transparent/TransparentNodeEntity.kt`** — классы: `TransparentNodeEntity`
  - Функции: `getCableRender(side: Direction, lrdu: LRDU)`, `serverPublishUnserialize(stream: DataInputStream)`, `newContainer(side: Direction, player: EntityPlayer)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `preparePacketForServer(stream: DataOutputStream)`, `sendPacketToServer(bos: ByteArrayOutputStream?)`, `cameraDrawOptimisation()`, `tileEntityNeighborSpawn()`, `addCollisionBoxesToList(par5AxisAlignedBB: AxisAlignedBB, list: MutableList<AxisAlignedBB?>, blockCoord: Coordinate?)`, `serverPacketUnserialize(stream: DataInputStream)`, `destructor()`, `clientRefresh(deltaT: Float)`, `isProvidingWeakPower(side: Direction?)`, `getSizeInventory()`, `getStackInSlot(var1: Int)`, `decrStackSize(var1: Int, var2: Int)`, `getStackInSlotOnClosing(var1: Int)`, `setInventorySlotContents(var1: Int, var2: ItemStack?)`, `getInventoryName()`, `hasCustomInventoryName()`, `getInventoryStackLimit()`, `isUseableByPlayer(var1: EntityPlayer)`, `openInventory()`, `closeInventory()`, `isItemValidForSlot(var1: Int, var2: ItemStack)`, `getAccessibleSlotsFromSide(var1: Int)`, `canInsertItem(var1: Int, var2: ItemStack, var3: Int)`, `canExtractItem(var1: Int, var2: ItemStack, var3: Int)`
- **`kotlin/mods/eln/node/transparent/TransparentNodeEntityWithFluid.kt`** — классы: `TransparentNodeEntityWithFluid`, `FakeFluidHandler`
  - Функции: `fill(from: ForgeDirection, resource: FluidStack, doFill: Boolean)`, `drain(from: ForgeDirection, resource: FluidStack, doDrain: Boolean)`, `drain(from: ForgeDirection, maxDrain: Int, doDrain: Boolean)`, `canFill(from: ForgeDirection, fluid: Fluid)`, `canDrain(from: ForgeDirection, fluid: Fluid)`, `getTankInfo(from: ForgeDirection)`, `fill(from: ForgeDirection, resource: FluidStack?, doFill: Boolean)`, `drain(from: ForgeDirection, resource: FluidStack?, doDrain: Boolean)`, `drain(from: ForgeDirection, maxDrain: Int, doDrain: Boolean)`, `canFill(from: ForgeDirection, fluid: Fluid)`, `canDrain(from: ForgeDirection, fluid: Fluid)`, `getTankInfo(from: ForgeDirection)`
- **`kotlin/mods/eln/node/transparent/TransparentNodeEntityWithSiededInv.kt`** — классы: `TransparentNodeEntityWithSiededInv`
  - Функции: `getSidedInventory()`, `getSizeInventory()`, `getStackInSlot(var1: Int)`, `decrStackSize(var1: Int, var2: Int)`, `getStackInSlotOnClosing(var1: Int)`, `setInventorySlotContents(var1: Int, var2: ItemStack)`, `getInventoryName()`, `hasCustomInventoryName()`, `getInventoryStackLimit()`, `isUseableByPlayer(var1: EntityPlayer)`, `openInventory()`, `closeInventory()`, `isItemValidForSlot(var1: Int, var2: ItemStack)`, `getAccessibleSlotsFromSide(var1: Int)`, `canInsertItem(var1: Int, var2: ItemStack, var3: Int)`, `canExtractItem(var1: Int, var2: ItemStack, var3: Int)`
- **`kotlin/mods/eln/node/transparent/TransparentNodeItem.kt`** — классы: `TransparentNodeItem`
  - Функции: `placeBlockAt(stack: ItemStack, player: EntityPlayer, world: World, x: Int, y: Int, z: Int, side: Int, hitX: Float, hitY: Float, hitZ: Float, metadata: Int)`, `handleRenderType(item: ItemStack, type: ItemRenderType)`, `shouldUseRenderHelperEln(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `renderItem(type: ItemRenderType, item: ItemStack, vararg data: Any)`
- **`kotlin/mods/eln/node/transparent/TransparentNodeRender.kt`** — классы: `TransparentNodeRender`
  - Функции: `renderTileEntityAt(entity: TileEntity, x: Double, y: Double, z: Double, var8: Float)`

### Пакет `mods.eln.ore` (3 файлов)
Генерация руд в мире (медь, вольфрам, свинец и др.).

- **`kotlin/mods/eln/ore/OreBlock.kt`** — классы: `OreBlock`
  - Функции: `damageDropped(i: Int)`, `getIcon(par1: Int, par2: Int)`, `breakBlock(par1World: World, par2: Int, par3: Int, par4: Int, par5: Block, par6: Int)`
- **`kotlin/mods/eln/ore/OreDescriptor.kt`** — классы: `OreDescriptor`
  - Функции: `getBlockIconId(side: Int, damage: Int)`, `setParent(item: Item, damage: Int)`, `getBlockDropped(fortune: Int)`, `generateSurface(random: Random, x: Int, z: Int, w: World)`
- **`kotlin/mods/eln/ore/OreItem.kt`** — классы: `OreItem`
  - Функции: `getMetadata(par1: Int)`, `addDescriptor(damage: Int, descriptor: OreDescriptor?)`

### Пакет `mods.eln.packets` (14 файлов)
Сетевые пакеты клиент <-> сервер и сериализация потоков данных.

- **`kotlin/mods/eln/packets/AchievePacket.kt`** — классы: `AchievePacket`
  - Функции: `fromBytes(buf: ByteBuf)`, `toBytes(buf: ByteBuf)`
- **`kotlin/mods/eln/packets/AchievePacketHandler.kt`** — классы: `AchievePacketHandler`
  - Функции: `onMessage(message: AchievePacket?, ctx: MessageContext?)`
- **`kotlin/mods/eln/packets/GhostNodeWailaRequestPacket.kt`** — классы: `GhostNodeWailaRequestPacket`
  - Функции: `fromBytes(buf: ByteBuf?)`, `toBytes(buf: ByteBuf?)`
- **`kotlin/mods/eln/packets/GhostNodeWailaRequestPacketHandler.kt`** — классы: `GhostNodeWailaRequestPacketHandler`
  - Функции: `onMessage(message: GhostNodeWailaRequestPacket, ctx: MessageContext?)`
- **`kotlin/mods/eln/packets/GhostNodeWailaResponsePacket.kt`** — классы: `GhostNodeWailaResponsePacket`
  - Функции: `fromBytes(buf: ByteBuf?)`, `toBytes(buf: ByteBuf?)`
- **`kotlin/mods/eln/packets/GhostNodeWailaResponsePacketHandler.kt`** — классы: `GhostNodeWailaResponsePacketHandler`
  - Функции: `onMessage(message: GhostNodeWailaResponsePacket, ctx: MessageContext?)`
- **`kotlin/mods/eln/packets/SixNodeWailaRequestPacket.kt`** — классы: `SixNodeWailaRequestPacket`
  - Функции: `fromBytes(buf: ByteBuf?)`, `toBytes(buf: ByteBuf?)`
- **`kotlin/mods/eln/packets/SixNodeWailaRequestPacketHandler.kt`** — классы: `SixNodeWailaRequestPacketHandler`
  - Функции: `onMessage(message: SixNodeWailaRequestPacket, ctx: MessageContext?)`
- **`kotlin/mods/eln/packets/SixNodeWailaResponsePacket.kt`** — классы: `SixNodeWailaResponsePacket`
  - Функции: `fromBytes(buf: ByteBuf?)`, `toBytes(buf: ByteBuf?)`
- **`kotlin/mods/eln/packets/SixNodeWailaResponsePacketHandler.kt`** — классы: `SixNodeWailaResponsePacketHandler`
  - Функции: `onMessage(message: SixNodeWailaResponsePacket, ctx: MessageContext?)`
- **`kotlin/mods/eln/packets/TransparentNodeRequestPacket.kt`** — классы: `TransparentNodeRequestPacket`
  - Функции: `fromBytes(buf: ByteBuf?)`, `toBytes(buf: ByteBuf?)`
- **`kotlin/mods/eln/packets/TransparentNodeRequestPacketHandler.kt`** — классы: `TransparentNodeRequestPacketHandler`
  - Функции: `onMessage(message: TransparentNodeRequestPacket?, ctx: MessageContext?)`
- **`kotlin/mods/eln/packets/TransparentNodeResponsePacket.kt`** — классы: `TransparentNodeResponsePacket`
  - Функции: `fromBytes(buf: ByteBuf?)`, `toBytes(buf: ByteBuf?)`
- **`kotlin/mods/eln/packets/TransparentNodeResponsePacketHandler.kt`** — классы: `TransparentNodeResponsePacketHandler`
  - Функции: `onMessage(message: TransparentNodeResponsePacket?, ctx: MessageContext?)`

### Пакет `mods.eln.railroad` (9 файлов)
Электрифицированные железные дороги, рельсы и локомотивы/вагонетки.

- **`java/mods/eln/railroad/ElectricMinecartItem.kt`** — классы: `ElectricMinecartItem`
- **`java/mods/eln/railroad/EntityElectricMinecart.kt`** — классы: `EntityElectricMinecart`
  - Функции: `onUpdate()`, `getOverheadWires(coordinate: Coordinate)`, `getUnderTrackWires(coordinate: Coordinate)`, `interactFirst(player: EntityPlayer)`, `writeEntityToNBT(tag: NBTTagCompound)`, `readEntityFromNBT(tag: NBTTagCompound)`, `getMinecartType()`, `func_145817_o()`, `func_145820_n()`
- **`java/mods/eln/railroad/OverheadLines.kt`** — классы: `OverheadLinesDescriptor`, `OverheadLinesElement`, `MinecartResistor`, `OverheadLinesRender`
  - Функции: `mustHaveFloor()`, `mustHaveWall()`, `mustHaveWallFrontInverse()`, `mustHaveCeiling()`, `drawBase()`, `initialize()`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `networkSerialize(stream: DataOutputStream)`, `getWaila()`, `registerCart(cart: EntityElectricMinecart)`, `deregisterCart(cart: EntityElectricMinecart)`, `hasBlockAnySideNotBottom()`, `draw()`, `networkUnserialize(stream: DataInputStream)`
- **`java/mods/eln/railroad/PoweredMinecartSimulationData.kt`** — классы: `PoweredMinecartSimulationData`
- **`java/mods/eln/railroad/PoweredMinecartSimulationSingleton.kt`** — классы: `PoweredMinecartSimulationSingleton`
  - Функции: `powerCart(cart: EntityElectricMinecart, resistance: Double, time: Double)`, `cartCollectEnergy(cart: EntityElectricMinecart)`, `moveEnergy(cart: EntityElectricMinecart, joules: Double)`
- **`java/mods/eln/railroad/RailroadPowerInterface.kt`** — классы: `RailroadPowerInterface`
  - Функции: `registerCart(cart: EntityElectricMinecart)`, `deregisterCart(cart: EntityElectricMinecart)`
- **`java/mods/eln/railroad/RailroadResistorSlowProcess.kt`** — классы: `RailroadResistorSlowProcess`
  - Функции: `process(time: Double)`
- **`java/mods/eln/railroad/UnderTrackPower.kt`** — классы: `UnderTrackPowerDescriptor`, `UnderTrackPowerElement`, `MinecartResistor`, `UnderTrackPowerRender`
  - Функции: `checkCanPlace(coord: Coordinate?, front: Direction)`, `drawBase()`, `initialize()`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `networkSerialize(stream: DataOutputStream)`, `getWaila()`, `registerCart(cart: EntityElectricMinecart)`, `deregisterCart(cart: EntityElectricMinecart)`, `draw()`, `networkUnserialize(stream: DataInputStream)`
- **`kotlin/mods/eln/railroad/ElectricMinecartChargeReporter.kt`** — классы: `ElectricMinecartChargeReporter`
  - Функции: `onPlayerInteract(event: PlayerInteractEvent)`

### Пакет `mods.eln.registration` (4 файлов)
Регистрация всех блоков, предметов, узлов, рецептов и генераторов мира (`ItemRegistration`, `BlockRegistration`, `SixNodeRegistration` и др.).

- **`kotlin/mods/eln/registration/ItemRegistration.kt`** — классы: `ItemRegistration`
  - Функции: `mapSharedGroup(id: Int, tab: CreativeTabs)`, `registerItem()`, `registerHeatingCorp(id: Int)`, `registerElectricMinecartItems(id: Int)`, `registerRegulatorItem(id: Int)`, `registerLampItem(id: Int)`, `registerProtection(id: Int)`, `registerCombustionChamber(id: Int)`, `registerFerromagneticCore(id: Int)`, `addToOre(name: String, ore: ItemStack)`, `registerDust(id: Int)`, `registerIngot(id: Int)`, `registerBasicItems(id: Int)`, `registerElectricalMotor(id: Int)`, `registerSolarTracker(id: Int)`, `registerMeter(id: Int)`, `registerTreeResinAndRubber(id: Int)`, `registerElectricalDrill(id: Int)`, `registerOreScanner(id: Int)`, `registerMiningPipe(id: Int)`, `registerRawCable(id: Int)`, `registerArc(id: Int)`, `registerElectricalTool(id: Int)`, `registerPortableItem(id: Int)`, `registerFuelBurnerItem(id: Int)`, `registerMiscItem(id: Int)`, `registerBrush(id: Int)`, `registerOre()`, `registerArmor()`, `registerTool()`
- **`kotlin/mods/eln/registration/SingleNodeRegistration.kt`** — классы: `SingleNodeRegistration`
  - Функции: `registerSingle()`, `registerConduitSingles()`, `registerEnergyConverter()`, `registerComputer()`
- **`kotlin/mods/eln/registration/SixNodeRegistration.kt`** — классы: `SixNodeRegistration`
  - Функции: `registerSix()`, `registerGround(id: Int)`, `registerElectricalSource(id: Int)`, `registerElectricalCable(id: Int)`, `registerCurrentCables(id: Int)`, `registerCurrentRelays(id: Int)`, `registerConduit(id: Int)`, `registerThermalCable(id: Int)`, `registerLampSocket(id: Int)`, `registerLampSupply(id: Int)`, `registerPowerSocket(id: Int)`, `registerPassiveComponent(id: Int)`, `registerSwitch(id: Int)`, `registerSixNodeMisc(id: Int)`, `registerElectricalManager(id: Int)`, `registerElectricalSensor(id: Int)`, `registerThermalSensor(id: Int)`, `registerElectricalVuMeter(id: Int)`, `registerElectricalAlarm(id: Int)`, `registerElectricalEnvironmentalSensor(id: Int)`, `registerElectricalRedstone(id: Int)`, `registerElectricalGate(id: Int)`, `registerWirelessSignal(id: Int)`, `registerElectricalDataLogger(id: Int)`, `registerElectricalRelay(id: Int)`, `registerElectricalGateSource(id: Int)`, `registerLogicalGates(id: Int)`, `registerAnalogChips(id: Int)`, `registerBatteryCharger(id: Int)`, `registerTreeResinCollector(id: Int)`, `registerPortableNaN()`
- **`kotlin/mods/eln/registration/TransparentNodeRegistration.kt`** — классы: `TransparentNodeRegistration`
  - Функции: `createLargeMachineGhostGroup()`, `registerTransparent()`, `registerPowerComponent(id: Int)`, `registerStreetLamps(id: Int)`, `registerRailroad(id: Int)`, `registerFloodlight(int id)`, `registerLargeRheostat()`, `registerNixieTube()`, `registerTransformer(id: Int)`, `registerHeatFurnace(id: Int)`, `registerTurbine(id: Int)`, `registerElectricalFurnace(id: Int)`, `registerMacerator(id: Int)`, `registerArcFurnace(id: Int)`, `registerPlateMachine(id: Int)`, `registerEggIncubator(id: Int)`, `registerCompressor(id: Int)`, `registerMagnetizer(id: Int)`, `registerSolarPanel(id: Int)`, `registerElectricalAntenna(id: Int)`, `registerBattery(id: Int)`, `registerAutoMiner(id: Int)`, `registerWindTurbine(id: Int)`, `registerFuelGenerator(id: Int)`, `registerThermalDissipatorPassiveAndActive(id: Int)`, `registerTransparentNodeMisc(id: Int)`, `registerTurret(id: Int)`, `registerFestive(id: Int)`, `registerFab(id: Int)`, `registerGridDevices(id: Int)`

### Пакет `mods.eln.server` (10 файлов)
Серверная часть: конфигурация сохранения (`SaveConfig`), консольные команды (`/eln`), тики сервера.

- **`kotlin/mods/eln/server/DelayedBlockRemove.kt`** — классы: `DelayedBlockRemove`
  - Функции: `run()`, `clear()`, `add(c: Coordinate)`
- **`kotlin/mods/eln/server/DelayedTaskManager.kt`** — классы: `DelayedTaskManager`, `ITask`
  - Функции: `clear()`, `tick(event: ServerTickEvent)`, `run()`, `add(t: ITask)`
- **`kotlin/mods/eln/server/ElnWorldStorage.kt`** — классы: `ElnWorldStorage`
  - Функции: `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `isDirty()`, `forWorld(world: World)`
- **`kotlin/mods/eln/server/OreRegenerate.kt`** — классы: `OreRegenerate`, `ChunkRef`
  - Функции: `clear()`, `tick(event: ServerTickEvent)`, `chunkLoad(e: ChunkEvent.Load)`, `hashCode()`, `equals(other: Any?)`
- **`kotlin/mods/eln/server/SaveConfig.kt`** — классы: `SaveConfig`
  - Функции: `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `isDirty()`
- **`kotlin/mods/eln/server/ServerEventListener.kt`** — классы: `ServerEventListener`
  - Функции: `tick(event: ServerTickEvent)`, `onNewEntity(event: EntityConstructing)`, `clear()`, `getLightningClosestTo(c: Coordinate)`, `onWorldLoad(e: WorldEvent.Load)`, `readSave(worldSave: Path)`, `onWorldUnload(e: WorldEvent.Unload)`, `onWorldSave(e: WorldEvent.Save)`, `replaceFile(from: Path, to: Path)`, `getEaWorldSaveName(w: World)`, `readFromEaWorldNBT(nbt: NBTTagCompound)`, `writeToEaWorldNBT(nbt: NBTTagCompound?, dim: Int)`
- **`kotlin/mods/eln/server/console/ElnConsoleCommands.kt`** — классы: `ElnLsCommand`, `ElnAboutCommand`, `ElnVersionCommand`, `ElnAgingCommand`, `ElnCablePaceCommand`, `ElnLampAgingCommand`, `ElnBatteryAgingCommand`, `ElnHeatFurnaceFuelCommand`, `ElnNewWindDirectionCommand`, `ElnRegenOreQueueCommand`, `ElnLampsKillMonstersCommand`, `ElnMatrixCommand`, `ElnManCommand`, `ElnZoneDumpCommand`, `ElnZoneCleanCommand`, `ElnZoneRemoveCommand`, `ElnWailaEasyModeCommand`, `ElnDebugCommand`, `ElnSimSnapshotCommand`, `ElnExplosionsCommand`, `ElnIconsCommand`, `ElnPoleMapCommand`, `SvgPoint`, `SvgEdge`, `EdgeStyle`, `SvgData`, `CoordKey`, `TypeStyle`
  - Функции: `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `clearElnBlock(world: World, x: Int, y: Int, z: Int)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `requiredPermission()`, `getTabCompletion(args: List<String>)`, `gatherFeatures(nodes: Collection<NodeBase>, dimensionFilter: Int?)`, `poleStyle(descriptor: ElectricalPoleDescriptor)`, `distributePoints(points: List<SvgPoint>)`, `scalePoints(points: List<SvgPoint>)`, `buildSvg(data: SvgData)`, `coordKey(coord: Coordinate)`
- **`kotlin/mods/eln/server/console/ElnConsoleHandler.kt`** — классы: `ElnConsoleCommands`
  - Функции: `cprint(ics: ICommandSender, text: String, indent: Int = 0)`, `cprint(ics: ICommandSender, text: String, url: String)`, `printIndented(text: String, indent: Int)`, `getArgBool(ics: ICommandSender, arg: String)`, `boolToStr(value: Boolean)`, `compareTo(other: Any?)`, `getCommandName()`, `getCommandUsage(p_71518_1_: ICommandSender)`, `getCommandAliases()`, `processCommand(ics: ICommandSender, args: Array<out String>)`, `determinePermissionsList(ics: ICommandSender)`, `canCommandSenderUseCommand(ics: ICommandSender)`, `addTabCompletionOptions(ics: ICommandSender, args: Array<out String>)`, `isUsernameIndex(args: Array<out String>, index: Int)`
- **`kotlin/mods/eln/server/console/IConsoleCommand.kt`** — классы: `IConsoleCommand`
  - Функции: `runCommand(ics: ICommandSender, args: List<String>)`, `getManPage(ics: ICommandSender, args: List<String>)`, `getTabCompletion(args: List<String>)`, `isIndexOfUsername(args: List<String>, index: Int)`, `requiredPermission()`
- **`kotlin/mods/eln/server/console/UserPermission.kt`** — классы: `class`

### Пакет `mods.eln.sim` (84 файлов)
Физико-математическое ядро симуляции: решатель цепей MNA, электрические/тепловые нагрузки, процессы батарей и резисторов.

- **`java/mods/eln/sim/DiodeProcess.java`** — классы: `DiodeProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/sim/ElectricalConnection.java`** — классы: `ElectricalConnection`
  - Функции: `notifyRsChange()`, `onAddToRootSystem()`, `onRemoveFromRootSystem()`
- **`java/mods/eln/sim/ElectricalLoad.java`** — классы: `ElectricalLoad`
  - Функции: `setSerialResistance(double serialResistance)`, `getSerialResistance()`, `highImpedance()`, `getCurrent()`
- **`java/mods/eln/sim/ElectricalResistorHeatThermalLoad.java`** — классы: `ElectricalResistorHeatThermalLoad`
  - Функции: `process(double time)`
- **`java/mods/eln/sim/ElectricalStackMachineProcess.java`** — классы: `ElectricalStackMachineProcess`, `ElectricalStackMachineProcessObserver`
  - Функции: `done(ElectricalStackMachineProcess who)`, `setObserver(ElectricalStackMachineProcessObserver observer)`, `setEfficiency(double efficiency)`, `setSpeedUp(double speedUp)`, `process(double time)`, `getPower()`, `smeltInit()`, `setResistorValue(double value)`, `smeltCan()`, `getSmeltResult()`, `smeltItem()`, `processState()`, `processStatePerSecond()`
- **`java/mods/eln/sim/FurnaceProcess.java`** — классы: `FurnaceProcess`
  - Функции: `process(double time)`, `setGain(double gain)`, `setGainMin(double gainMin)`, `getGain()`, `getPower()`
- **`java/mods/eln/sim/IProcess.java`** — классы: `IProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/sim/ITimeRemoverObserver.java`** — классы: `ITimeRemoverObserver`
  - Функции: `timeRemoverRemove()`, `timeRemoverAdd()`
- **`java/mods/eln/sim/MonsterPopFreeProcess.java`** — классы: `MonsterPopFreeProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/sim/NodeElectricalGateInputHysteresisProcess.java`** — классы: `NodeElectricalGateInputHysteresisProcess`
  - Функции: `setOutput(boolean value)`, `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sim/NodeVoltageState.java`** — классы: `NodeVoltageState`
  - Функции: `readFromNBT(NBTTagCompound nbttagcompound, String str)`, `writeToNBT(NBTTagCompound nbttagcompound, String str)`
- **`java/mods/eln/sim/PhysicalConstant.java`** — классы: `PhysicalConstant`
- **`java/mods/eln/sim/RegulatorFurnaceProcess.java`** — классы: `RegulatorFurnaceProcess`
  - Функции: `getHit()`, `setCmd(double cmd)`
- **`java/mods/eln/sim/RegulatorProcess.java`** — классы: `RegulatorProcess`
  - Функции: `setManual()`, `setNone()`, `setOnOff(double OnOffHysteresisFactor, double workingPoint)`, `setAnalog(double P, double I, double D, double workingPoint)`, `setTarget(double target)`, `getTarget()`, `getHit()`, `setCmd(double cmd)`, `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sim/RegulatorThermalLoadToElectricalResistor.java`** — классы: `RegulatorThermalLoadToElectricalResistor`
  - Функции: `setMinimumResistance(double minimumResistance)`, `getHit()`, `setCmd(double cmd)`
- **`java/mods/eln/sim/ResistorProcess.java`** — классы: `ResistorProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/sim/SignalRp.java`** — классы: `SignalRp`
- **`java/mods/eln/sim/Simulator.java`** — классы: `Simulator`
  - Функции: `getElectricalProcessList()`, `getMinimalThermalC(double Rs, double Rp)`, `checkThermalLoad(double thermalRs, double thermalRp, double thermalC)`, `init()`, `stop()`, `addElectricalComponent(Component c)`, `removeElectricalComponent(Component c)`, `addThermalConnection(ThermalConnection connection)`, `removeThermalConnection(ThermalConnection connection)`, `addElectricalLoad(State load)`, `removeElectricalLoad(State load)`, `addThermalLoad(ThermalLoad load)`, `removeThermalLoad(ThermalLoad load)`, `addSlowProcess(IProcess process)`, `removeSlowProcess(IProcess process)`, `addSlowPreProcess(IProcess process)`, `removeSlowPreProcess(IProcess process)`, `addSlowPostProcess(IProcess process)`, `removeSlowPostProcess(IProcess process)`, `addElectricalProcess(IProcess process)`, `removeElectricalProcess(IProcess process)`, `addThermalFastProcess(IProcess process)`, `removeThermalFastProcess(IProcess process)`, `addThermalSlowProcess(IProcess process)`, `removeThermalSlowProcess(IProcess process)`, `addAllElectricalConnection(Iterable<ElectricalConnection> connection)`, `removeAllElectricalConnection(Iterable<ElectricalConnection> connection)`, `addAllElectricalComponent(Iterable<Component> cList)`, `removeAllElectricalComponent(Iterable<Component> cList)`, `addAllThermalConnection(Iterable<ThermalConnection> connection)`, `removeAllThermalConnection(Iterable<ThermalConnection> connection)`, `addAllElectricalLoad(Iterable<ElectricalLoad> load)`, `removeAllElectricalLoad(Iterable<ElectricalLoad> load)`, `addAllThermalLoad(Iterable<ThermalLoad> load)`, `removeAllThermalLoad(Iterable<ThermalLoad> load)`, `addAllSlowProcess(ArrayList<IProcess> process)`, `removeAllSlowProcess(ArrayList<IProcess> process)`, `addAllElectricalProcess(ArrayList<IProcess> process)`, `removeAllElectricalProcess(ArrayList<IProcess> process)`, `addAllThermalFastProcess(ArrayList<IProcess> process)`, `removeAllThermalFastProcess(ArrayList<IProcess> process)`, `addAllThermalSlowProcess(ArrayList<IProcess> process)`, `removeAllThermalSlowProcess(ArrayList<IProcess> process)`, `tick(ServerTickEvent event)`, `isRegistred(ElectricalLoad load)`, `thermalStep(double dt, Iterable<ThermalConnection> connectionList, Iterable<IProcess> processList, Iterable<ThermalLoad> loadList)`
- **`java/mods/eln/sim/ThermalConnection.java`** — классы: `ThermalConnection`
- **`java/mods/eln/sim/ThermalLoad.java`** — классы: `ThermalLoad`
  - Функции: `setRsByTao(double tao)`, `setHighImpedance()`, `setRp(double Rp)`, `getPower()`, `set(double Rs, double Rp, double C)`, `moveEnergy(double energy, double time, ThermalLoad from, ThermalLoad to)`, `movePower(double power, ThermalLoad from, ThermalLoad to)`, `movePowerTo(double power)`, `getTemperature()`, `isSlow()`, `setAsSlow()`, `setAsFast()`
- **`java/mods/eln/sim/ThermalLoadInitializer.java`** — классы: `ThermalLoadInitializer`
  - Функции: `setMaximalPower(double power)`, `applyTo(ThermalLoad load)`, `applyTo(ThermalLoadWatchDog doggy)`, `copy()`
- **`java/mods/eln/sim/ThermalLoadInitializerByPowerDrop.java`** — классы: `ThermalLoadInitializerByPowerDrop`
  - Функции: `setMaximalPower(double power)`, `applyToThermalLoad(ThermalLoad load)`, `copy()`
- **`java/mods/eln/sim/ThermalResistor.java`** — классы: `ThermalResistor`
  - Функции: `process(double time)`, `getPower()`, `setThermalResistance(double thermalResistance)`, `getThermalResistance()`, `highImpedance()`
- **`java/mods/eln/sim/TimeRemover.java`** — классы: `TimeRemover`
  - Функции: `setTimeout(double timeout)`, `process(double time)`, `isArmed()`, `shot()`
- **`java/mods/eln/sim/mna/RootSystem.java`** — классы: `RootSystem`
  - Функции: `addComponent(Component c)`, `removeComponent(Component c)`, `addState(State s)`, `removeState(State s)`, `generate()`, `isValidForLine(State s)`, `generateLine()`, `generateSystems()`, `generateInterSystems()`, `step()`, `buildSubSystem(State root)`, `buildSubSystem(LinkedList<State> roots, Set<Component> componentSet, Set<State> stateSet)`, `findSubSystemWith(State state)`, `breakSystems(SubSystem sub)`, `main(String[] args)`, `getSubSystemCount()`, `addProcess(ISubSystemProcessFlush p)`, `removeProcess(ISubSystemProcessFlush p)`, `addProcess(IRootSystemPreStepProcess p)`, `removeProcess(IRootSystemPreStepProcess p)`, `isRegistred(ElectricalLoad load)`
- **`java/mods/eln/sim/mna/SubSystem.java`** — классы: `SubSystem`, `Thevenin`
  - Функции: `getRoot()`, `invalidate()`, `addComponent(Component c)`, `addState(State s)`, `removeComponent(Component c)`, `removeState(State s)`, `removeProcess(ISubSystemProcessI p)`, `addComponent(Iterable<Component> i)`, `addState(Iterable<State> i)`, `addProcess(ISubSystemProcessI p)`, `generateMatrix()`, `captureDebugSnapshot()`, `describeState(State state)`, `describeComponent(Component component)`, `addToA(State a, State b, double v)`, `addToI(State s, double v)`, `step()`, `stepCalc()`, `solve(State pin)`, `stepFlush()`, `main(String[] args)`, `containe(State state)`, `setX(State s, double value)`, `getX(State s)`, `getXSafe(State bPin)`, `breakSystem()`, `addProcess(ISubSystemProcessFlush p)`, `removeProcess(ISubSystemProcessFlush p)`, `getDt()`, `isHighImpedance()`, `getTh(State d, VoltageSource voltageSource)`, `toString()`, `componentSize()`
- **`java/mods/eln/sim/mna/SubSystemDebugSnapshot.java`** — классы: `SubSystemDebugSnapshot`
  - Функции: `getStateLabels()`, `getStateOwners()`, `getComponentLabels()`, `getComponentOwners()`, `isSingular()`
- **`java/mods/eln/sim/mna/component/Bipole.java`** — классы: `Bipole`
  - Функции: `connectTo(State aPin, State bPin)`, `connectGhostTo(State aPin, State bPin)`, `breakConnection()`, `getConnectedStates()`, `getCurrent()`, `getVoltage()`, `toString()`
- **`java/mods/eln/sim/mna/component/Capacitor.java`** — классы: `Capacitor`
  - Функции: `getCurrent()`, `setCoulombs(double coulombs)`, `applyToSubsystem(SubSystem s)`, `simProcessI(SubSystem s)`, `quitSubSystem()`, `addToSubsystem(SubSystem s)`, `getEnergy()`, `getCoulombs()`
- **`java/mods/eln/sim/mna/component/Component.java`** — классы: `Component`
  - Функции: `addToSubsystem(SubSystem s)`, `getSubSystem()`, `applyToSubsystem(SubSystem s)`, `getConnectedStates()`, `canBeReplacedByInterSystem()`, `breakConnection()`, `returnToRootSystem(RootSystem root)`, `dirty()`, `quitSubSystem()`, `isAbstracted()`, `onAddToRootSystem()`, `onRemoveFromRootSystem()`, `toString()`, `setOwner(String owner)`, `getOwner()`
- **`java/mods/eln/sim/mna/component/CurrentSource.java`** — классы: `CurrentSource`
  - Функции: `setCurrent(double i)`, `getCurrent()`, `applyToSubsystem(SubSystem s)`, `addToSubsystem(SubSystem s)`, `quitSubSystem()`, `simProcessI(SubSystem s)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sim/mna/component/Delay.java`** — классы: `Delay`
  - Функции: `setImpedance(double impedance)`, `addToSubsystem(SubSystem s)`, `applyToSubsystem(SubSystem s)`, `simProcessI(SubSystem s)`, `getCurrent()`
- **`java/mods/eln/sim/mna/component/IAbstractor.java`** — классы: `IAbstractor`
  - Функции: `dirty(Component component)`, `getAbstractorSubSystem()`
- **`java/mods/eln/sim/mna/component/Inductor.java`** — классы: `Inductor`
  - Функции: `getCurrent()`, `getInductance()`, `setInductance(double inductance)`, `getEnergy()`, `applyToSubsystem(SubSystem s)`, `simProcessI(SubSystem s)`, `quitSubSystem()`, `addToSubsystem(SubSystem s)`, `getCurrentState()`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`, `resetStates()`
- **`java/mods/eln/sim/mna/component/InterSystem.java`** — классы: `InterSystem`
  - Функции: `canBeReplacedByInterSystem()`
- **`java/mods/eln/sim/mna/component/InterSystemAbstraction.java`** — классы: `InterSystemAbstraction`
  - Функции: `calibrate()`, `dirty(Component component)`, `getAbstractorSubSystem()`, `destruct()`, `rootSystemPreStepProcess()`
- **`java/mods/eln/sim/mna/component/Line.java`** — классы: `Line`
  - Функции: `canAddComponent(Component c)`, `addResistor(Resistor c)`, `canBeReplacedByInterSystem()`, `recalculateResistance()`, `restoreResistorIntoCircuit()`, `removeResistorFromCircuit()`, `newLine(RootSystem root, LinkedList<Resistor> resistors, LinkedList<State> states)`, `returnToRootSystem(RootSystem root)`, `simProcessFlush()`, `addToSubsystem(SubSystem s)`, `quitSubSystem()`, `dirty(Component component)`, `getAbstractorSubSystem()`
- **`java/mods/eln/sim/mna/component/Monopole.java`** — классы: `Monopole`
  - Функции: `connectTo(VoltageState pin)`, `getConnectedStates()`
- **`java/mods/eln/sim/mna/component/PowerSource.java`** — классы: `PowerSource`
  - Функции: `setPower(double P)`, `setMaximums(double Umax, double Imax)`, `setMaximumCurrent(double maximumCurrent)`, `setMaximumVoltage(double maximumVoltage)`, `getPower()`, `quitSubSystem()`, `addToSubsystem(SubSystem s)`, `rootSystemPreStepProcess()`, `getEffectivePower()`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sim/mna/component/Resistor.java`** — классы: `Resistor`
  - Функции: `getResistanceInverse()`, `getResistance()`, `getPower()`, `setResistance(double resistance)`, `highImpedance()`, `pullDown()`, `applyToSubsystem(SubSystem s)`, `getCurrent()`
- **`java/mods/eln/sim/mna/component/ResistorSwitch.java`** — классы: `ResistorSwitch`
  - Функции: `setState(boolean state)`, `setResistance(double resistance)`, `getState()`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sim/mna/component/Transformer.java`** — классы: `Transformer`
  - Функции: `setRatio(double ratio)`, `getRatio()`, `quitSubSystem()`, `addToSubsystem(SubSystem s)`, `applyToSubsystem(SubSystem s)`, `getCurrent()`
- **`java/mods/eln/sim/mna/component/VoltageSource.java`** — классы: `VoltageSource`
  - Функции: `setVoltage(double voltage)`, `getVoltage()`, `quitSubSystem()`, `addToSubsystem(SubSystem s)`, `applyToSubsystem(SubSystem s)`, `simProcessI(SubSystem s)`, `getCurrent()`, `getCurrentState()`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`, `getPower()`
- **`java/mods/eln/sim/mna/misc/IDestructor.java`** — классы: `IDestructor`
  - Функции: `destruct()`
- **`java/mods/eln/sim/mna/misc/IRootSystemPreStepProcess.java`** — классы: `IRootSystemPreStepProcess`
  - Функции: `rootSystemPreStepProcess()`
- **`java/mods/eln/sim/mna/misc/ISubSystemProcessFlush.java`** — классы: `ISubSystemProcessFlush`
  - Функции: `simProcessFlush()`
- **`java/mods/eln/sim/mna/misc/ISubSystemProcessI.java`** — классы: `ISubSystemProcessI`
  - Функции: `simProcessI(SubSystem s)`
- **`java/mods/eln/sim/mna/misc/MnaConst.java`** — классы: `MnaConst`
- **`java/mods/eln/sim/mna/process/PowerSourceBipole.java`** — классы: `PowerSourceBipole`
  - Функции: `setPower(double P)`, `setMaximums(double Umax, double Imax)`, `setMaximumCurrent(double maximumCurrent)`, `setMaximumVoltage(double maximumVoltage)`, `getPower()`, `rootSystemPreStepProcess()`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sim/mna/process/TransformerInterSystemProcess.java`** — классы: `TransformerInterSystemProcess`
  - Функции: `rootSystemPreStepProcess()`, `setRatio(double ratio)`, `getRatio()`
- **`java/mods/eln/sim/mna/state/CurrentState.java`** — классы: `CurrentState`
- **`java/mods/eln/sim/mna/state/State.java`** — классы: `State`
  - Функции: `getId()`, `setId(int id)`, `setSubsystem(SubSystem s)`, `getSubSystem()`, `quitSubSystem()`, `getConnectedComponents()`, `getConnectedComponentsNotAbstracted()`, `addComponent(Component c)`, `removeComponent(Component c)`, `canBeSimplifiedByLine()`, `setAsPrivate()`, `setAsMustBeFarFromInterSystem()`, `mustBeFarFromInterSystem()`, `isPrivateSubSystem()`, `returnToRootSystem(RootSystem root)`, `isAbstracted()`, `isNotSimulated()`, `setOwner(String owner)`, `getOwner()`, `toString()`
- **`java/mods/eln/sim/mna/state/VoltageState.java`** — классы: `VoltageState`
  - Функции: `getVoltage()`, `setVoltage(double state)`
- **`java/mods/eln/sim/mna/state/VoltageStateLineReady.java`** — классы: `VoltageStateLineReady`
  - Функции: `setCanBeSimplifiedByLine(boolean v)`, `canBeSimplifiedByLine()`
- **`java/mods/eln/sim/nbt/NbtElectricalGateInput.java`** — классы: `NbtElectricalGateInput`
  - Функции: `plot(String str)`, `stateHigh()`, `stateLow()`, `getNormalized()`, `getSignalVoltage()`
- **`java/mods/eln/sim/nbt/NbtElectricalGateInputOutput.java`** — классы: `NbtElectricalGateInputOutput`
  - Функции: `plot(String str)`, `isInputHigh()`, `isInputLow()`, `getInputNormalized()`, `getInputVoltage()`
- **`java/mods/eln/sim/nbt/NbtElectricalGateOutput.java`** — классы: `NbtElectricalGateOutput`
  - Функции: `plot(String str)`
- **`java/mods/eln/sim/nbt/NbtElectricalGateOutputProcess.java`** — классы: `NbtElectricalGateOutputProcess`
  - Функции: `setHighImpedance(boolean enable)`, `simProcessI(SubSystem s)`, `isHighImpedance()`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`, `setOutputNormalized(double value)`, `state(boolean value)`, `getOutputNormalized()`, `getOutputOnOff()`, `setOutputNormalizedSafe(double value)`, `setVoltage(double U)`, `setVoltageSafe(double value)`, `getVoltage()`
- **`java/mods/eln/sim/nbt/NbtElectricalLoad.java`** — классы: `NbtElectricalLoad`
  - Функции: `readFromNBT(NBTTagCompound nbttagcompound, String str)`, `writeToNBT(NBTTagCompound nbttagcompound, String str)`
- **`java/mods/eln/sim/nbt/NbtFurnaceProcess.java`** — классы: `NbtFurnaceProcess`
  - Функции: `readFromNBT(NBTTagCompound nbttagcompound, String str)`, `writeToNBT(NBTTagCompound nbttagcompound, String str)`
- **`java/mods/eln/sim/nbt/NbtResistor.java`** — классы: `NbtResistor`
  - Функции: `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sim/nbt/NbtThermalLoad.java`** — классы: `NbtThermalLoad`
  - Функции: `readFromNBT(NBTTagCompound nbttagcompound, String str)`, `writeToNBT(NBTTagCompound nbttagcompound, String str)`
- **`java/mods/eln/sim/process/destruct/BipoleVoltageWatchdog.kt`** — классы: `BipoleVoltageWatchdog`
  - Функции: `setNominalVoltage(nominalVoltage: Double)`, `getValue()`
- **`java/mods/eln/sim/process/destruct/IDestructible.kt`** — классы: `IDestructible`
  - Функции: `destructImpl()`, `describe()`
- **`java/mods/eln/sim/process/destruct/ResistorPowerWatchdog.kt`** — классы: `ResistorPowerWatchdog`
  - Функции: `setMaximumPower(maximumPower: Double)`, `getValue()`
- **`java/mods/eln/sim/process/destruct/ThermalLoadWatchDog.kt`** — классы: `ThermalLoadWatchDog`
  - Функции: `getValue()`, `process(time: Double)`, `onDestroy(value: Double, overflow: Double)`, `setMaximumTemperature(maximumTemperature: Double)`, `setThermalLoad(t: ThermalLoadInitializer)`, `setTemperatureLimits(maximumTemperature: Double, minimumTemperature: Double)`, `setTemperatureLimits(t: ThermalLoadInitializerByPowerDrop)`, `dumpMatrixOnTrip(reason: String? = null, supplier: ()`
- **`java/mods/eln/sim/process/destruct/ValueWatchdog.kt`** — классы: `ValueWatchdog`
  - Функции: `process(time: Double)`, `setDestroys(destructible: IDestructible)`, `getValue()`, `onDestroy(value: Double, overflow: Double)`, `reset()`
- **`java/mods/eln/sim/process/destruct/VoltageStateWatchDog.kt`** — классы: `VoltageStateWatchDog`
  - Функции: `getValue()`, `setNominalVoltage(nominalVoltage: Double)`
- **`java/mods/eln/sim/process/destruct/WorldExplosion.kt`** — классы: `WorldExplosion`
  - Функции: `cableExplosion()`, `machineExplosion()`, `destructImpl()`, `describe()`
- **`java/mods/eln/sim/process/heater/DiodeHeatThermalLoad.java`** — классы: `DiodeHeatThermalLoad`
  - Функции: `process(double time)`
- **`java/mods/eln/sim/process/heater/ElectricalLoadHeatThermalLoad.kt`** — классы: `ElectricalLoadHeatThermalLoad`
  - Функции: `limitTemperatureRate(maxDeltaTPerSecond: Double)`, `process(time: Double)`
- **`java/mods/eln/sim/process/heater/ResistorHeatThermalLoad.java`** — классы: `ResistorHeatThermalLoad`
  - Функции: `process(double time)`
- **`kotlin/mods/eln/sim/BatteryProcess.kt`** — классы: `BatteryProcess`
  - Функции: `process(time: Double)`, `computeVoltage()`, `changeLife(newLife: Double)`
- **`kotlin/mods/eln/sim/BatterySlowProcess.kt`** — классы: `BatterySlowProcess`
  - Функции: `process(time: Double)`, `destroy()`
- **`kotlin/mods/eln/sim/MnaMatrixDebugger.kt`** — классы: `MnaMatrixDebugger`, `SnapshotEntry`
  - Функции: `dump(target: Any?, reason: String? = null)`, `logFallback(builder: StringBuilder)`, `createLogFiles(target: Any?)`, `resolveLogFile(path: String)`, `writeDump(file: File, contents: String)`, `escapeDotLabel(text: String)`, `withOwnerLabel(label: String, owner: String?)`, `collectSubsystems(source: Any?, out: MutableSet<SubSystem>)`, `describe(target: Any?)`, `identity(target: Any)`, `formatValue(value: Double)`
- **`kotlin/mods/eln/sim/StackMachineProcess.kt`** — классы: `StackMachineProcess`
  - Функции: `process(time: Double)`, `getAvailablePower()`, `smeltInit()`, `canSmelt()`, `getSmeltResult()`, `smeltItem()`, `getProcessState()`
- **`kotlin/mods/eln/sim/fsm/CompositeState.kt`** — классы: `CompositeState`
  - Функции: `enter()`, `leave()`, `state(time: Double)`
- **`kotlin/mods/eln/sim/fsm/State.kt`** — классы: `State`
  - Функции: `enter()`, `state(time: Double)`, `leave()`
- **`kotlin/mods/eln/sim/fsm/StateMachine.kt`** — классы: `StateMachine`
  - Функции: `setInitialState(initialState: State?)`, `reset()`, `stop()`, `process(time: Double)`
- **`kotlin/mods/eln/sim/mna/CurrentSourceTest.kt`** — классы: _без объявления класса_
  - Функции: `main(@Suppress("UNUSED_PARAMETER")`
- **`kotlin/mods/eln/sim/nbt/NbtBatteryProcess.kt`** — классы: `NbtBatteryProcess`
  - Функции: `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`
- **`kotlin/mods/eln/sim/nbt/NbtBatterySlowProcess.kt`** — классы: `NbtBatterySlowProcess`
  - Функции: `destroy()`
- **`kotlin/mods/eln/sim/process/destruct/DelayedDestruction.kt`** — классы: `DelayedDestruction`
  - Функции: `process(time: Double)`
- **`kotlin/mods/eln/sim/process/destruct/Mechanical.kt`** — классы: `ShaftSpeedWatchdog`
  - Функции: `getValue()`

### Пакет `mods.eln.simplenode` (16 файлов)
Простые полноблочные узлы (руды, базовые блоки без 6-сторонней разметки).

- **`java/mods/eln/simplenode/computerprobe/ComputerProbeBlock.java`** — классы: `ComputerProbeBlock`
  - Функции: `createNewTileEntity(World var1, int var2)`, `newNode()`, `getIcon(int side, int meta)`, `registerBlockIcons(IIconRegister register)`
- **`java/mods/eln/simplenode/computerprobe/ComputerProbeEntity.java`** — классы: `ComputerProbeEntity`
  - Функции: `getComponentName()`, `greet(Context context, Arguments args)`, `signalSetDir(Context context, Arguments args)`, `signalGetDir(Context context, Arguments args)`, `signalSetOut(Context context, Arguments args)`, `signalGetOut(Context context, Arguments args)`, `signalGetIn(Context context, Arguments args)`, `wirelessSet(Context context, Arguments args)`, `wirelessRemove(Context context, Arguments args)`, `wirelessRemoveAll(Context context, Arguments args)`, `wirelessGet(Context context, Arguments args)`, `getNode()`, `getNodeUuid()`
- **`java/mods/eln/simplenode/computerprobe/ComputerProbeNode.java`** — классы: `ComputerProbeNode`, `SlowProcess`, `WirelessTx`
  - Функции: `initialize()`, `process(double time)`, `wirelessRead(String channel, String aggregatorName)`, `onBreakBlock()`, `unload()`, `unregister()`, `getSideConnectionMask(Direction side, LRDU lrduA)`, `getThermalLoad(Direction side, LRDU lrduA, int mask)`, `getElectricalLoad(Direction side, LRDU lrduB, int mask)`, `getNodeUuid()`, `getNodeUuidStatic()`, `signalSetDir(Direction side, boolean highImpedance)`, `signalGetDir(Direction side)`, `signalSetOut(Direction side, double value)`, `signalGetOut(Direction side)`, `signalGetIn(Direction side)`, `wirelessSet(String channel, double value)`, `wirelessRemove(String channel)`, `wirelessRemoveAll()`, `wirelessGet(String channel, String aggregation)`, `signalSetDir(Context context, Arguments args)`, `signalGetDir(Context context, Arguments args)`, `signalSetOut(Context context, Arguments args)`, `signalGetOut(Context context, Arguments args)`, `signalGetIn(Context context, Arguments args)`, `wirelessSet(Context context, Arguments args)`, `wirelessRemove(Context context, Arguments args)`, `wirelessRemoveAll(Context context, Arguments args)`, `wirelessGet(Context context, Arguments args)`, `getType()`, `getMethodNames()`, `callMethod(IComputerAccess computer, ILuaContext context, int method, Object[] args)`, `attach(IComputerAccess computer)`, `detach(IComputerAccess computer)`, `equals(IPeripheral other)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `getCoordinate()`, `getRange()`, `getChannel()`, `getValue()`
- **`java/mods/eln/simplenode/test/TestBlock.java`** — классы: `TestBlock`
  - Функции: `createNewTileEntity(World var1, int meta)`, `newNode()`
- **`java/mods/eln/simplenode/test/TestEntity.java`** — классы: `TestEntity`
  - Функции: `getNodeUuid()`
- **`java/mods/eln/simplenode/test/TestNode.java`** — классы: `TestNode`
  - Функции: `getSideConnectionMask(Direction directionA, LRDU lrduA)`, `getThermalLoad(Direction directionA, LRDU lrduA, int mask)`, `getElectricalLoad(Direction directionB, LRDU lrduB, int mask)`, `getNodeUuid()`, `getNodeUuidStatic()`, `initialize()`
- **`kotlin/mods/eln/simplenode/ConduitBlock.kt`** — классы: `ConduitBlock`, `ConduitNode`, `ConduitEntity`
  - Функции: `createNewTileEntity(worldIn: World?, meta: Int)`, `newNode()`, `registerBlockIcons(reg: IIconRegister?)`, `isBlockSolid(worldIn: IBlockAccess?, x: Int, y: Int, z: Int, side: Int)`, `initialize()`, `getSideConnectionMask(side: Direction, lrdu: LRDU)`, `getElectricalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getThermalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getNodeUuidStatic()`
- **`kotlin/mods/eln/simplenode/DeviceProbe.kt`** — классы: `DeviceProbeBlock`, `DeviceProbeNode`, `ServerPinInformation`, `ClientPinInformation`, `class`, `class`, `DeviceProbeEntity`, `DeviceProbeGui`
  - Функции: `createNewTileEntity(world: World?, metadata: Int)`, `newNode()`, `registerBlockIcons(register: IIconRegister?)`, `getSideConnectionMask(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getElectricalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `initialize()`, `getNodeUuidStatic()`, `hasGui(side: Direction)`, `publishSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream, player: EntityPlayerMP?)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `writeToNetwork(stream: DataOutputStream)`, `readFromNetwork(stream: DataInputStream)`, `writeToNetwork(stream: DataOutputStream)`, `readFromNetwork(stream: DataInputStream)`, `intToDirectionalMode(int: Int)`, `intToPortMode(int: Int)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `serverPublishUnserialize(stream: DataInputStream)`, `drawBox(x: Int, y: Int, pinWidth: Int, buttonWidth: Int, dir: Direction)`, `initGui()`, `newHelper()`
- **`kotlin/mods/eln/simplenode/energyconverter/EnergyConverterElnToOtherBlock.kt`** — классы: `EnergyConverterElnToOtherBlock`
  - Функции: `createNewTileEntity(var1: World, var2: Int)`, `newNode()`, `getIcon(w: IBlockAccess, x: Int, y: Int, z: Int, side: Int)`, `getIcon(side: Int, meta: Int)`, `getElnIcon(@Suppress("UNUSED_PARAMETER")`, `registerBlockIcons(register: IIconRegister)`
- **`kotlin/mods/eln/simplenode/energyconverter/EnergyConverterElnToOtherDescriptor.kt`** — классы: `EnergyConverterElnToOtherDescriptor`
  - Функции: `applyTo(node: EnergyConverterElnToOtherNode)`
- **`kotlin/mods/eln/simplenode/energyconverter/EnergyConverterElnToOtherEntity.kt`** — классы: `EnergyConverterElnToOtherEntity`
  - Функции: `newGuiDraw(side: Direction, player: EntityPlayer)`, `serverPublishUnserialize(stream: DataInputStream)`, `emitsEnergyTo(receiver: TileEntity, direction: ForgeDirection)`, `getOfferedEnergy()`, `drawEnergy(amount: Double)`, `getSourceTier()`, `getOc()`, `node()`, `onConnect(node: Node)`, `onDisconnect(node: Node)`, `onMessage(message: Message)`, `canConnectEnergy(from: ForgeDirection)`, `receiveEnergy(from: ForgeDirection, maxReceive: Int, simulate: Boolean)`, `extractEnergy(from: ForgeDirection, maxExtract: Int, simulate: Boolean)`, `getEnergyStored(from: ForgeDirection)`, `getMaxEnergyStored(from: ForgeDirection)`, `updateEntity()`, `onLoaded()`, `invalidate()`, `onChunkUnload()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`
- **`kotlin/mods/eln/simplenode/energyconverter/EnergyConverterElnToOtherFireWallIc2.kt`** — классы: `EnergyConverterElnToOtherFireWallIc2`
  - Функции: `updateEntity(e: EnergyConverterElnToOtherEntity)`, `onLoaded(e: EnergyConverterElnToOtherEntity)`, `invalidate(e: EnergyConverterElnToOtherEntity)`, `onChunkUnload(e: EnergyConverterElnToOtherEntity)`
- **`kotlin/mods/eln/simplenode/energyconverter/EnergyConverterElnToOtherFireWallOc.kt`** — классы: `EnergyConverterElnToOtherFireWallOc`
  - Функции: `updateEntity()`, `onChunkUnload()`, `invalidate()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(@Suppress("UNUSED_PARAMETER")`, `constructor()`
- **`kotlin/mods/eln/simplenode/energyconverter/EnergyConverterElnToOtherFireWallRf.kt`** — классы: `EnergyConverterElnToOtherFireWallRf`
  - Функции: `updateEntity(e: EnergyConverterElnToOtherEntity)`
- **`kotlin/mods/eln/simplenode/energyconverter/EnergyConverterElnToOtherGui.kt`** — классы: `EnergyConverterElnToOtherGui`
  - Функции: `initGui()`, `syncVoltage()`, `selectedResistanceToSlider(selectedResistance: Double)`, `sliderToSelectedResistance(slider: Float)`, `guiObjectEvent(guiObject: IGuiObject)`, `preDraw(f: Float, x: Int, y: Int)`, `newHelper()`
- **`kotlin/mods/eln/simplenode/energyconverter/EnergyConverterElnToOtherNode.kt`** — классы: `EnergyConverterElnToOtherNode`, `class`, `class`
  - Функции: `getSideConnectionMask(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `getElectricalLoad(side: Direction, lrdu: LRDU, mask: Int)`, `initialize()`, `process(time: Double)`, `availableEnergyInModUnits(conversionRatio: Double)`, `drawEnergy(otherModEnergy: Double, conversionRatio: Double)`, `availableEnergyInModUnitsWithLimit(maximumModUnits: Double, conversionRatio: Double)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `hasGui(side: Direction)`, `publishSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream, player: EntityPlayerMP?)`

### Пакет `mods.eln.sixnode` (241 файлов)
Шестисторонние настенные/встраиваемые устройства (241 файл: кабели, реле, датчики, зарядники, лампы, часы, логика).

- **`java/mods/eln/sixnode/TreeResinCollector/TreeResinCollectorBlock.java`** — классы: `TreeResinCollectorBlock`
  - Функции: `isOpaqueCube()`, `getCollisionBoundingBoxFromPool(World par1World, int par2, int par3, int par4)`, `createNewTileEntity(World world, int a)`, `canPlaceBlockOnSide(World world, int x, int y, int z, int side)`, `onBlockPlaced(World world, int x, int y, int z, int side, float par6, float par7, float par8, int par9)`, `onBlockActivated(World par1World, int x, int y, int z, EntityPlayer par5EntityPlayer, int par6, float par7, float par8, float par9)`, `onNeighborBlockChange(World world, int x, int y, int z, Block b)`
- **`java/mods/eln/sixnode/TreeResinCollector/TreeResinCollectorDescriptor.java`** — классы: `TreeResinCollectorDescriptor`
  - Функции: `draw(float factor)`, `setParent(Item item, int damage)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `isWood(Block b)`, `isLeaf(Block b)`, `canBePlacedOnSide(EntityPlayer player, Coordinate c, Direction side)`
- **`java/mods/eln/sixnode/TreeResinCollector/TreeResinCollectorElement.java`** — классы: `TreeResinCollectorElement`, `TreeResinCollectorSlowProcess`
  - Функции: `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `initialize()`, `getProductPerSecond()`, `getProduct(double productPerSecond)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `process(double time)`, `networkSerialize(DataOutputStream stream)`
- **`java/mods/eln/sixnode/TreeResinCollector/TreeResinCollectorRender.java`** — классы: `TreeResinCollectorRender`
  - Функции: `draw()`, `publishUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/TreeResinCollector/TreeResinCollectorTileEntity.java`** — классы: `TreeResinCollectorTileEntity`
  - Функции: `onBlockActivated()`, `canUpdate()`, `updateEntity()`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`
- **`java/mods/eln/sixnode/batterycharger/BatteryChargerContainer.java`** — классы: `BatteryChargerContainer`, `BatterySlot`
  - Функции: `isItemValid(ItemStack itemStack)`, `getSlotStackLimit()`
- **`java/mods/eln/sixnode/batterycharger/BatteryChargerDescriptor.java`** — классы: `BatteryChargerDescriptor`
  - Функции: `setParent(Item item, int damage)`, `draw(boolean[] presence, boolean[] charged)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `applyTo(NbtElectricalLoad powerLoad)`, `setRp(Resistor powerload, boolean powerOn)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addRealismContext(List<String> list)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/batterycharger/BatteryChargerElement.java`** — классы: `BatteryChargerElement`, `BatteryChargerSlowProcess`
  - Функции: `getInventory()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `inventoryChanged()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `networkSerialize(DataOutputStream stream)`, `process(double time)`
- **`java/mods/eln/sixnode/batterycharger/BatteryChargerGui.java`** — классы: `BatteryChargerGui`
  - Функции: `initGui()`, `preDraw(float f, int x, int y)`, `newHelper()`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/sixnode/batterycharger/BatteryChargerRender.java`** — классы: `BatteryChargerRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `drawEntityItem(EntityItem entityItem, double x, double y, double z, float roty, float scale)`, `getCableRender(@NotNull LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `publishUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/currentrelay/CurrentRelay.kt`** — классы: `CurrentRelayDescriptor`, `CurrentRelayElement`, `CurrentRelayGateProcess`, `CurrentRelayGui`, `CurrentRelayRender`
  - Функции: `applyTo(load: ElectricalLoad)`, `applyTo(load: Resistor)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `shouldUseRenderHelper(type: ItemRenderType, item: ItemStack, helper: ItemRendererHelper)`, `handleRenderType(item: ItemStack, type: ItemRenderType)`, `shouldUseRenderHelperEln(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `renderItem(type: ItemRenderType, item: ItemStack, vararg data: Any)`, `draw(factor: Float)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`, `canBePlacedOnSide(side: Direction?, type: Int)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(stream: DataOutputStream)`, `refreshSwitchResistor()`, `initialize()`, `inventoryChanged()`, `computeElectricalLoad()`, `configThermalLoad(thermalLoad: ThermalLoad)`, `networkUnserialize(stream: DataInputStream)`, `hasGui()`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer?)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer?)`, `setOutput(value: Boolean)`, `initGui()`, `guiObjectEvent(`object`: IGuiObject?)`, `preDraw(f: Float, x: Int, y: Int)`, `newHelper()`, `draw()`, `refresh(deltaT: Float)`, `publishUnserialize(stream: DataInputStream)`, `clientToggleDefaultOutput()`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `getCableRender(lrdu: LRDU)`
- **`java/mods/eln/sixnode/diode/DiodeDescriptor.java`** — классы: `DiodeDescriptor`
  - Функции: `setParent(Item item, int damage)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `applyTo(ThermalLoad load)`, `applyTo(ElectricalLoad load)`, `applyTo(ResistorSwitch resistorSwitch)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addRealismContext(List<String> list)`, `draw()`
- **`java/mods/eln/sixnode/diode/DiodeElement.java`** — классы: `DiodeElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(@NotNull LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(@NotNull LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`
- **`java/mods/eln/sixnode/diode/DiodeFastProcess.java`** — классы: `DiodeFastProcess`
  - Функции: `rootSystemPreStepProcess()`
- **`java/mods/eln/sixnode/diode/DiodeRender.java`** — классы: `DiodeRender`
  - Функции: `draw()`, `publishUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/electricalalarm/ElectricalAlarmDescriptor.java`** — классы: `ElectricalAlarmDescriptor`
  - Функции: `setParent(Item item, int damage)`, `draw(boolean warm, float rotAlpha)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalalarm/ElectricalAlarmElement.java`** — классы: `ElectricalAlarmElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `setWarm(boolean value)`, `initialize()`, `getLightValue()`, `hasGui()`, `networkUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/electricalalarm/ElectricalAlarmGui.java`** — классы: `ElectricalAlarmGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/sixnode/electricalalarm/ElectricalAlarmRender.java`** — классы: `ElectricalAlarmRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `publishUnserialize(DataInputStream stream)`, `getCableRender(@NotNull LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalalarm/ElectricalAlarmSlowProcess.java`** — классы: `ElectricalAlarmSlowProcess`
  - Функции: `process(double time)`, `stopSound()`
- **`java/mods/eln/sixnode/electricalbreaker/ElectricalBreakerContainer.java`** — классы: `ElectricalBreakerContainer`
- **`java/mods/eln/sixnode/electricalbreaker/ElectricalBreakerCutProcess.java`** — классы: `ElectricalBreakerCutProcess`
  - Функции: `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/electricalbreaker/ElectricalBreakerDescriptor.java`** — классы: `ElectricalBreakerDescriptor`
  - Функции: `setParent(Item item, int damage)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw(float on, float distance)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalbreaker/ElectricalBreakerElement.java`** — классы: `ElectricalBreakerElement`
  - Функции: `getInventory()`, `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `setSwitchState(boolean state)`, `refreshSwitchResistor()`, `getSwitchState()`, `initialize()`, `inventoryChanged()`, `computeElectricalLoad()`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalbreaker/ElectricalBreakerGui.java`** — классы: `ElectricalBreakerGui`, `SelectedType`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/sixnode/electricalbreaker/ElectricalBreakerRender.java`** — классы: `ElectricalBreakerRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `getCableRender(@NotNull LRDU lrdu)`, `publishUnserialize(DataInputStream stream)`, `clientSetVoltageMin(float value)`, `clientSetVoltageMax(float value)`, `clientToogleSwitch()`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalcable/ElectricalCableDescriptor.java`** — классы: `ElectricalCableDescriptor`
  - Функции: `applyTo(ElectricalLoad electricalLoad, double rsFactor)`, `applyTo(ElectricalLoad electricalLoad)`, `applyTo(Resistor resistor)`, `applyTo(Resistor resistor, double factor)`, `applyTo(ThermalLoad thermalLoad)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addRealismContext(List list)`, `getNodeMask()`, `bindCableTexture()`
- **`java/mods/eln/sixnode/electricalcable/ElectricalCableElement.java`** — классы: `ElectricalCableElement`
  - Функции: `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(@NotNull LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(@NotNull LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`
- **`java/mods/eln/sixnode/electricalcable/ElectricalCableRender.java`** — классы: `ElectricalCableRender`
  - Функции: `drawCableAuto()`, `draw()`, `glListDraw()`, `glListEnable()`, `publishUnserialize(DataInputStream stream)`, `getCableRender(LRDU lrdu)`, `getCableDry(LRDU lrdu)`
- **`java/mods/eln/sixnode/electricaldatalogger/DataLogs.java`** — классы: `DataLogs`
  - Функции: `write(byte data)`, `reset()`, `size()`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`, `toString()`, `draw(float margeX, float margeY, String textHeader)`, `draw(byte[] value, int size, float samplingPeriod, float maxValue, float minValue, byte unitType, float margeX, float margeY, String textHeader)`, `getYstring(float factor, float maxValue, float minValue, byte unitType)`, `draw(NBTTagCompound nbt, float margeX, float margeY, String textHeader)`
- **`java/mods/eln/sixnode/electricaldatalogger/DataLogsPrintDescriptor.java`** — классы: `DataLogsPrintDescriptor`
  - Функции: `initializeStack(ItemStack stack, DataLogs logs)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`
- **`java/mods/eln/sixnode/electricaldatalogger/ElectricalDataLoggerContainer.java`** — классы: `ElectricalDataLoggerContainer`
- **`java/mods/eln/sixnode/electricaldatalogger/ElectricalDataLoggerDescriptor.java`** — классы: `ElectricalDataLoggerDescriptor`
  - Функции: `draw(DataLogs log, Direction side, LRDU front, int objPosMX, int objPosMZ, byte color)`, `setParent(Item item, int damage)`, `hasVolume()`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricaldatalogger/ElectricalDataLoggerElement.java`** — классы: `ElectricalDataLoggerElement`
  - Функции: `canBePlacedOnSide(Direction side, SixNodeDescriptor descriptor)`, `getInventory()`, `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `inventoryChanged()`, `computeElectricalLoad()`, `networkUnserialize(DataInputStream stream, EntityPlayerMP player)`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `sampleStackReset()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/electricaldatalogger/ElectricalDataLoggerGui.java`** — классы: `ElectricalDataLoggerGui`, `State`
  - Функции: `displayEntry()`, `configEntry()`, `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/sixnode/electricaldatalogger/ElectricalDataLoggerProcess.java`** — классы: `ElectricalDataLoggerProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/sixnode/electricaldatalogger/ElectricalDataLoggerRender.java`** — классы: `ElectricalDataLoggerRender`
  - Функции: `getCableRender(LRDU lrdu)`, `draw()`, `getCableRender(LRDU lrdu)`, `publishUnserialize(DataInputStream stream)`, `serverPacketUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricaldigitaldisplay/ElectricalDigitalDisplayDescriptor.java`** — классы: `ElectricalDigitalDisplayDescriptor`, `Style`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List<String> list, boolean par4)`, `bitToColor(int i)`, `draw(int value, boolean strobe, Style style)`, `draw(int value, boolean strobe, Style style, int dye)`, `draw(int value, boolean strobe, Style style, int dye, int dotconfig)`
- **`java/mods/eln/sixnode/electricaldigitaldisplay/ElectricalDigitalDisplayElement.java`** — классы: `ElectricalDigitalDisplayElement`
  - Функции: `initialize()`, `getElectricalLoad(@NotNull LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `multiMeterString()`, `thermoMeterString()`, `getConnectionMask(@NotNull LRDU lrdu)`, `hasGui()`, `networkUnserialize(DataInputStream stream)`, `networkSerialize(DataOutputStream stream)`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `getWaila()`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/electricaldigitaldisplay/ElectricalDigitalDisplayGui.java`** — классы: `ElectricalDigitalDisplayGui`
  - Функции: `newHelper()`, `initGui()`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/sixnode/electricaldigitaldisplay/ElectricalDigitalDisplayProcess.java`** — классы: `ElectricalDigitalDisplayProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/sixnode/electricaldigitaldisplay/ElectricalDigitalDisplayRender.java`** — классы: `ElectricalDigitalDisplayRender`
  - Функции: `getCableRender(LRDU lrdu)`, `draw()`, `publishUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalentitysensor/ElectricalEntitySensorContainer.java`** — классы: `ElectricalEntitySensorContainer`
- **`java/mods/eln/sixnode/electricalentitysensor/ElectricalEntitySensorDescriptor.java`** — классы: `ElectricalEntitySensorDescriptor`
  - Функции: `draw(boolean state, EntitySensorFilterDescriptor filter)`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalentitysensor/ElectricalEntitySensorElement.java`** — классы: `ElectricalEntitySensorElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `hasGui()`, `getInventory()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `inventoryChanged()`, `networkSerialize(DataOutputStream stream)`
- **`java/mods/eln/sixnode/electricalentitysensor/ElectricalEntitySensorGui.java`** — классы: `ElectricalEntitySensorGui`
  - Функции: `initGui()`, `newHelper()`
- **`java/mods/eln/sixnode/electricalentitysensor/ElectricalEntitySensorRender.java`** — классы: `ElectricalEntitySensorRender`
  - Функции: `draw()`, `publishUnserialize(DataInputStream stream)`, `getCableRender(@NotNull LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalentitysensor/ElectricalEntitySensorSlowProcess.java`** — классы: `ElectricalEntitySensorSlowProcess`
  - Функции: `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/electricalfiredetector/ElectricalFireDetectorDescriptor.java`** — классы: `ElectricalFireDetectorDescriptor`
  - Функции: `setParent(Item item, int damage)`, `draw(boolean firePresent)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalfiredetector/ElectricalFireDetectorElement.java`** — классы: `ElectricalFireDetectorElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `getElectricalLoad(@NotNull LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(@NotNull LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `networkSerialize(DataOutputStream stream)`, `hasGui()`, `getInventory()`, `inventoryChanged()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalfiredetector/ElectricalFireDetectorSlowProcess.java`** — классы: `ElectricalFireDetectorSlowProcess`
  - Функции: `getBatteryLevel()`, `process(double time)`
- **`java/mods/eln/sixnode/electricalgatesource/ElectricalGateSourceDescriptor.java`** — классы: `ElectricalGateSourceDescriptor`, `ObjType`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `setWithAutoReset()`, `draw(float factor, float distance, TileEntity e)`, `setParent(Item item, int damage)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalgatesource/ElectricalGateSourceElement.java`** — классы: `ElectricalGateSourceElement`, `AutoResetProcess`
  - Функции: `process(double time)`, `reset()`, `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `inventoryChanged()`, `computeElectricalLoad()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `networkUnserialize(DataInputStream stream)`, `hasGui()`
- **`java/mods/eln/sixnode/electricalgatesource/ElectricalGateSourceGui.java`** — классы: `ElectricalGateSourceGui`
  - Функции: `initGui()`, `syncVoltage()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/sixnode/electricalgatesource/ElectricalGateSourceRender.java`** — классы: `ElectricalGateSourceRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `publishUnserialize(DataInputStream stream)`, `getCableRender(@NotNull LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalgatesource/ElectricalGateSourceRenderObj.java`** — классы: `ElectricalGateSourceRenderObj`
  - Функции: `draw(float factor, float distance, TileEntity e)`
- **`java/mods/eln/sixnode/electricallightsensor/ElectricalLightSensorDescriptor.java`** — классы: `ElectricalLightSensorDescriptor`
  - Функции: `draw()`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricallightsensor/ElectricalLightSensorElement.java`** — классы: `ElectricalLightSensorElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`
- **`java/mods/eln/sixnode/electricallightsensor/ElectricalLightSensorRender.java`** — классы: `ElectricalLightSensorRender`
  - Функции: `draw()`, `getCableRender(LRDU lrdu)`
- **`java/mods/eln/sixnode/electricallightsensor/ElectricalLightSensorSlowProcess.java`** — классы: `ElectricalLightSensorSlowProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/sixnode/electricalmath/ElectricalMathContainer.java`** — классы: `ElectricalMathContainer`
- **`java/mods/eln/sixnode/electricalmath/ElectricalMathDescriptor.java`** — классы: `ElectricalMathDescriptor`
  - Функции: `setParent(Item item, int damage)`, `draw(float open, boolean ledOn[])`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `top(int y, GuiVerticalExtender extender, ItemStack stack)`, `bottom(int y, GuiVerticalExtender extender, ItemStack stack)`
- **`java/mods/eln/sixnode/electricalmath/ElectricalMathElement.java`** — классы: `ElectricalMathElement`, `GateInputSymbol`, `ElectricalMathElectricalProcess`, `DayTime`
  - Функции: `getValue()`, `getName()`, `process(double time)`, `preProcessEquation(String expression)`, `getValue()`, `getName()`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `inventoryChanged()`, `checkRedstone()`, `getInventory()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `networkSerialize(DataOutputStream stream)`, `networkUnserialize(DataInputStream stream, EntityPlayerMP player)`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/electricalmath/ElectricalMathGui.java`** — классы: `ElectricalMathGui`
  - Функции: `newHelper()`, `initGui()`, `guiObjectEvent(IGuiObject object)`, `postDraw(float f, int x, int y)`
- **`java/mods/eln/sixnode/electricalmath/ElectricalMathRender.java`** — классы: `ElectricalMathRender`
  - Функции: `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `publishUnserialize(DataInputStream stream)`, `draw()`, `refresh(float deltaT)`, `getCableRender(@NotNull LRDU lrdu)`
- **`java/mods/eln/sixnode/electricalredstoneinput/ElectricalRedstoneInputDescriptor.java`** — классы: `ElectricalRedstoneInputDescriptor`
  - Функции: `draw(int redstone)`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalredstoneinput/ElectricalRedstoneInputElement.java`** — классы: `ElectricalRedstoneInputElement`
  - Функции: `canConnectRedstone()`, `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `setWarm(boolean value)`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`
- **`java/mods/eln/sixnode/electricalredstoneinput/ElectricalRedstoneInputRender.java`** — классы: `ElectricalRedstoneInputRender`
  - Функции: `draw()`, `publishUnserialize(DataInputStream stream)`, `getCableRender(LRDU lrdu)`
- **`java/mods/eln/sixnode/electricalredstoneinput/ElectricalRedstoneInputSlowProcess.java`** — классы: `ElectricalRedstoneInputSlowProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/sixnode/electricalredstoneoutput/ElectricalRedstoneOutputDescriptor.java`** — классы: `ElectricalRedstoneOutputDescriptor`
  - Функции: `draw(int redstone)`, `setParent(Item item, int damage)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalredstoneoutput/ElectricalRedstoneOutputElement.java`** — классы: `ElectricalRedstoneOutputElement`
  - Функции: `isProvidingWeakPower()`, `refreshRedstone()`, `canConnectRedstone()`, `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`
- **`java/mods/eln/sixnode/electricalredstoneoutput/ElectricalRedstoneOutputRender.java`** — классы: `ElectricalRedstoneOutputRender`
  - Функции: `draw()`, `isProvidingWeakPower(Direction side)`, `publishUnserialize(DataInputStream stream)`, `getCableRender(LRDU lrdu)`
- **`java/mods/eln/sixnode/electricalredstoneoutput/ElectricalRedstoneOutputSlowProcess.java`** — классы: `ElectricalRedstoneOutputSlowProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/sixnode/electricalrelay/ElectricalRelayDescriptor.java`** — классы: `ElectricalRelayDescriptor`
  - Функции: `applyTo(ElectricalLoad load)`, `applyTo(Resistor load)`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw(float factor)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalrelay/ElectricalRelayElement.java`** — классы: `ElectricalRelayElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `setSwitchState(boolean state)`, `refreshSwitchResistor()`, `getSwitchState()`, `initialize()`, `inventoryChanged()`, `computeElectricalLoad()`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/electricalrelay/ElectricalRelayGateProcess.java`** — классы: `ElectricalRelayGateProcess`
  - Функции: `setOutput(boolean value)`
- **`java/mods/eln/sixnode/electricalrelay/ElectricalRelayGui.java`** — классы: `ElectricalRelayGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/sixnode/electricalrelay/ElectricalRelayRender.java`** — классы: `ElectricalRelayRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `publishUnserialize(DataInputStream stream)`, `clientToogleDefaultOutput()`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `getCableRender(LRDU lrdu)`
- **`java/mods/eln/sixnode/electricalsensor/ElectricalSensorContainer.java`** — классы: `ElectricalSensorContainer`
- **`java/mods/eln/sixnode/electricalsensor/ElectricalSensorDescriptor.java`** — классы: `ElectricalSensorDescriptor`
  - Функции: `draw()`, `setParent(Item item, int damage)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalsensor/ElectricalSensorElement.java`** — классы: `ElectricalSensorElement`
  - Функции: `sanitizeSensorType(int requestedType)`, `getInventory()`, `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `inventoryChanged()`, `computeElectricalLoad()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/electricalsensor/ElectricalSensorGui.java`** — классы: `ElectricalSensorGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/sixnode/electricalsensor/ElectricalSensorProcess.java`** — классы: `ElectricalSensorProcess`
  - Функции: `process(double time)`, `setOutput(double physical)`
- **`java/mods/eln/sixnode/electricalsensor/ElectricalSensorRender.java`** — классы: `ElectricalSensorRender`
  - Функции: `draw()`, `getCableRender(LRDU lrdu)`, `publishUnserialize(DataInputStream stream)`, `getCableRender(LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalsource/ElectricalSourceDescriptor.java`** — классы: `ElectricalSourceDescriptor`
  - Функции: `isSignalSource()`, `draw(boolean ledOn)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addRealismContext(List<String> list)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalsource/ElectricalSourceElement.java`** — классы: `ElectricalSourceElement`
  - Функции: `readFromNBT(@NotNull NBTTagCompound nbt)`, `canBePlacedOnSide(Direction side, int type)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/electricalsource/ElectricalSourceGui.java`** — классы: `ElectricalSourceGui`
  - Функции: `newHelper()`, `initGui()`, `textFieldNewValue(GuiTextFieldEln textField, String value)`
- **`java/mods/eln/sixnode/electricalsource/ElectricalSourceRender.java`** — классы: `ElectricalSourceRender`
  - Функции: `draw()`, `publishUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `getCableRender(@NotNull LRDU lrdu)`
- **`java/mods/eln/sixnode/electricalswitch/ElectricalSwitchDescriptor.java`** — классы: `ElectricalSwitchDescriptor`, `ObjType`
  - Функции: `setParent(Item item, int damage)`, `applyTo(ElectricalLoad load)`, `applyTo(Resistor resistor, boolean state)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw(float on, float distance, TileEntity e)`, `getNodeMask()`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalswitch/ElectricalSwitchElement.java`** — классы: `ElectricalSwitchElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `setSwitchState(boolean state)`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`
- **`java/mods/eln/sixnode/electricalswitch/ElectricalSwitchRender.java`** — классы: `ElectricalSwitchRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `getCableRender(LRDU lrdu)`, `glListDraw()`, `glListEnable()`, `publishUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/electricaltimeout/ElectricalTimeoutDescriptor.java`** — классы: `ElectricalTimeoutDescriptor`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `setParent(Item item, int damage)`, `draw(float left)`, `setTickSound(String tickSound, float tickVolume)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricaltimeout/ElectricalTimeoutElement.java`** — классы: `ElectricalTimeoutElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(@NotNull LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(@NotNull LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `set()`, `reset()`, `networkUnserialize(DataInputStream stream)`, `hasGui()`
- **`java/mods/eln/sixnode/electricaltimeout/ElectricalTimeoutGui.java`** — классы: `ElectricalTimeoutGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `newHelper()`
- **`java/mods/eln/sixnode/electricaltimeout/ElectricalTimeoutProcess.java`** — классы: `ElectricalTimeoutProcess`
  - Функции: `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/electricaltimeout/ElectricalTimeoutRender.java`** — классы: `ElectricalTimeoutRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `cameraDrawOptimisation()`, `publishUnserialize(DataInputStream stream)`, `getCableRender(LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalwatch/ElectricalWatchContainer.java`** — классы: `ElectricalWatchContainer`
- **`java/mods/eln/sixnode/electricalwatch/ElectricalWatchDescriptor.java`** — классы: `ElectricalWatchDescriptor`, `Kind`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List<String> list, boolean par4)`, `draw(float hour, float min, boolean isEnergyAvailable)`, `setParent(Item item, int damage)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalwatch/ElectricalWatchElement.java`** — классы: `ElectricalWatchElement`
  - Функции: `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `hasGui()`, `getInventory()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `inventoryChanged()`, `networkSerialize(DataOutputStream stream)`
- **`java/mods/eln/sixnode/electricalwatch/ElectricalWatchGui.java`** — классы: `ElectricalWatchGui`
  - Функции: `initGui()`, `newHelper()`
- **`java/mods/eln/sixnode/electricalwatch/ElectricalWatchRender.java`** — классы: `ElectricalWatchRender`
  - Функции: `draw()`, `publishUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalwatch/ElectricalWatchSlowProcess.java`** — классы: `ElectricalWatchSlowProcess`
  - Функции: `getBatteryLevel()`, `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/electricalweathersensor/ElectricalWeatherSensorDescriptor.java`** — классы: `ElectricalWeatherSensorDescriptor`
  - Функции: `draw()`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalweathersensor/ElectricalWeatherSensorElement.java`** — классы: `ElectricalWeatherSensorElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`
- **`java/mods/eln/sixnode/electricalweathersensor/ElectricalWeatherSensorRender.java`** — классы: `ElectricalWeatherSensorRender`
  - Функции: `draw()`, `getCableRender(@NotNull LRDU lrdu)`
- **`java/mods/eln/sixnode/electricalweathersensor/ElectricalWeatherSensorSlowProcess.java`** — классы: `ElectricalWeatherSensorSlowProcess`
  - Функции: `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/electricalwindsensor/ElectricalWindSensorDescriptor.java`** — классы: `ElectricalWindSensorDescriptor`
  - Функции: `draw(float alpha)`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `canBePlacedOnSide(EntityPlayer player, Direction side)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/electricalwindsensor/ElectricalWindSensorElement.java`** — классы: `ElectricalWindSensorElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `networkSerialize(DataOutputStream stream)`
- **`java/mods/eln/sixnode/electricalwindsensor/ElectricalWindSensorRender.java`** — классы: `ElectricalWindSensorRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `getCableRender(LRDU lrdu)`, `publishUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/electricalwindsensor/ElectricalWindSensorSlowProcess.java`** — классы: `ElectricalWindSensorSlowProcess`
  - Функции: `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/energymeter/EnergyMeterContainer.java`** — классы: `EnergyMeterContainer`
- **`java/mods/eln/sixnode/energymeter/EnergyMeterDescriptor.java`** — классы: `EnergyMeterDescriptor`
  - Функции: `setParent(Item item, int damage)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw(double energy, double time, int energyUnit, int timeUnit, boolean drawAll)`
- **`java/mods/eln/sixnode/energymeter/EnergyMeterElement.java`** — классы: `EnergyMeterElement`, `Mod`, `SlowProcess`
  - Функции: `getInventory()`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `setSwitchState(boolean state)`, `initialize()`, `inventoryChanged()`, `computeElectricalLoad()`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `process(double time)`
- **`java/mods/eln/sixnode/energymeter/EnergyMeterGui.java`** — классы: `EnergyMeterGui`, `SelectedType`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/sixnode/energymeter/EnergyMeterRender.java`** — классы: `EnergyMeterRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `getCableRender(@NotNull LRDU lrdu)`, `publishUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `serverPacketUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/genericcable/GenericCableDescriptor.java`** — классы: `GenericCableDescriptor`
  - Функции: `getNodeMask()`, `applyTo(ElectricalLoad electricalLoad, double rsFactor)`, `applyTo(ElectricalLoad electricalLoad)`, `applyTo(Resistor resistor)`, `applyTo(Resistor resistor, double factor)`, `applyTo(ThermalLoad thermalLoad)`, `getCableRender(ItemStack cable)`
- **`java/mods/eln/sixnode/groundcable/GroundCableContainer.java`** — классы: `GroundCableContainer`
- **`java/mods/eln/sixnode/groundcable/GroundCableDescriptor.java`** — классы: `GroundCableDescriptor`
  - Функции: `draw()`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addRealismContext(List<String> list)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/groundcable/GroundCableElement.java`** — классы: `GroundCableElement`
  - Функции: `readFromNBT(@NotNull NBTTagCompound nbt)`, `canBePlacedOnSide(Direction side, int type)`, `writeToNBT(NBTTagCompound nbt)`, `getInventory()`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `inventoryChanged()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/groundcable/GroundCableGui.java`** — классы: `GroundCableGui`, `SelectedType`
  - Функции: `initGui()`, `newHelper()`
- **`java/mods/eln/sixnode/groundcable/GroundCableRender.java`** — классы: `GroundCableRender`
  - Функции: `draw()`, `publishUnserialize(DataInputStream stream)`, `getCableRender(mods.eln.misc.LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/hub/HubContainer.java`** — классы: `HubContainer`
- **`java/mods/eln/sixnode/hub/HubDescriptor.java`** — классы: `HubDescriptor`
  - Функции: `draw(boolean[] connectionGrid)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addRealismContext(List<String> list)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/hub/HubElement.java`** — классы: `HubElement`
  - Функции: `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getInventory()`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `inventoryChanged()`, `setup()`, `getCableDescriptorFromLrdu(LRDU lrdu)`, `connectionIdToSide(int id)`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `networkUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/hub/HubGui.java`** — классы: `HubGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `drawConnection(int id, int color)`, `mouseClicked(int x, int y, int code)`, `isInto(int x, int y, int x0, int y0, int x1, int y1)`, `newHelper()`
- **`java/mods/eln/sixnode/hub/HubRender.java`** — классы: `HubRender`
  - Функции: `draw()`, `publishUnserialize(DataInputStream stream)`, `getCableRender(LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/lampsocket/LampSocketContainer.java`** — классы: `LampSocketContainer`
- **`java/mods/eln/sixnode/lampsocket/LampSocketDescriptor.java`** — классы: `LampSocketDescriptor`
  - Функции: `setInitialOrientation(float rotateDeg)`, `setUserRotationLibertyDegrees(boolean only180)`, `noCameraOpt()`, `setParent(net.minecraft.item.Item item, int damage)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `hasVolume()`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addRealismContext(List<String> list)`
- **`java/mods/eln/sixnode/lampsocket/LampSocketElement.java`** — классы: `LampSocketElement`
  - Функции: `getInventory()`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `networkUnserialize(DataInputStream stream)`, `setPoweredByLampSupply(boolean b)`, `disconnectJob()`, `connectJob()`, `inventoryChanged()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `canBePlacedOnSide(Direction side, int type)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `computeElectricalLoad()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `getLightValue()`, `destroy(EntityPlayerMP entityPlayer)`, `setIsConnectedToLampSupply(boolean value)`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/lampsocket/LampSocketGuiDraw.java`** — классы: `MachineGuiClientExample`, `LampSocketGuiDraw`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `drawGuiContainerForegroundLayer(int param1, int param2)`, `newHelper()`, `preDraw(float f, int x, int y)`
- **`java/mods/eln/sixnode/lampsocket/LampSocketObjRender.java`** — классы: `LampSocketObjRender`
  - Функции: `draw(LampSocketDescriptor descriptor, ItemRenderType type, double distanceToPlayer)`, `draw(LampSocketRender render, double distanceToPlayer)`
- **`java/mods/eln/sixnode/lampsocket/LampSocketRender.java`** — классы: `LampSocketRender`
  - Функции: `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `getInventory()`, `draw()`, `refresh(float deltaT)`, `setLight(byte newLight)`, `publishUnserialize(DataInputStream stream)`, `serverPacketUnserialize(DataInputStream stream)`, `getGrounded()`, `setGrounded(boolean grounded)`, `getCableRender(@NotNull LRDU lrdu)`, `clientSetGrounded(boolean value)`, `cameraDrawOptimisation()`
- **`java/mods/eln/sixnode/lampsocket/LampSocketStandardObjRender.java`** — классы: `LampSocketStandardObjRender`
  - Функции: `draw(LampSocketDescriptor descriptor, ItemRenderType type, double distanceToPlayer)`, `draw(LampSocketRender render, double distanceToPlayer)`, `draw(LRDU front, float alphaZ, byte light, boolean hasBulb, int color, double distanceToPlayer)`
- **`java/mods/eln/sixnode/lampsocket/LampSocketSuspendedObjRender.java`** — классы: `LampSocketSuspendedObjRender`
  - Функции: `draw(LampSocketDescriptor descriptor, ItemRenderType type, double distanceToPlayer)`, `draw(LampSocketRender render, double distanceToPlayer)`, `draw(LRDU front, float alphaZ, byte light, float pertuPy, float pertuPz, double distanceToPlayer)`
- **`java/mods/eln/sixnode/lampsocket/LampSocketType.java`** — классы: `LampSocketType`
- **`java/mods/eln/sixnode/lampsocket/LightBlock.java`** — классы: `LightBlock`
  - Функции: `collisionRayTrace(World world, int x, int y, int z, Vec3 start, Vec3 end)`, `getCollisionBoundingBoxFromPool(World par1World, int par2, int par3, int par4)`, `isOpaqueCube()`, `renderAsNormalBlock()`, `getRenderType()`, `getItemDropped(int p_149650_1_, Random p_149650_2_, int p_149650_3_)`, `quantityDropped(Random par1Random)`, `isReplaceable(IBlockAccess access, int x, int y, int z)`, `getLightValue(IBlockAccess world, int x, int y, int z)`, `createNewTileEntity(World arg0, int arg1)`, `breakBlock(World world, int x, int y, int z, Block arg4, int arg5)`, `getLightOpacity()`
- **`java/mods/eln/sixnode/lampsocket/LightBlockEntity.java`** — классы: `LightBlockEntity`, `LightBlockObserver`, `LightHandle`
  - Функции: `addObserver(LightBlockObserver observer)`, `removeObserver(LightBlockObserver observer)`, `lightBlockDestructor(Coordinate coord)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`, `addLight(int light, int timeout)`, `replaceLight(int oldLight, int newLight)`, `getLight()`, `lightManager()`, `updateEntity()`, `addLight(World w, int x, int y, int z, int light, int timeout)`, `addLight(Coordinate coord, int light, int timeout)`, `replaceLight(Coordonate coord, int oldLight, int newLight)`
- **`java/mods/eln/sixnode/lampsupply/LampSupplyContainer.java`** — классы: `LampSupplyContainer`
- **`java/mods/eln/sixnode/lampsupply/LampSupplyDescriptor.java`** — классы: `LampSupplyDescriptor`
  - Функции: `setParent(Item item, int damage)`, `draw(float openFactor)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addRealismContext(List<String> list)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/lampsupply/LampSupplyElement.java`** — классы: `LampSupplyElement`, `PowerSupplyChannelHandle`, `Entry`, `LampSupplySlowProcess`
  - Функции: `getInventory()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `process(double time)`, `channelRegister(LampSupplyElement tx, int id, String channel)`, `channelRemove(LampSupplyElement tx, int id, String channel)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `inventoryChanged()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `destroy(EntityPlayerMP entityPlayer)`, `unload()`, `unregister()`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `setupFromInventory()`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `networkSerialize(DataOutputStream stream)`, `addToRp(double r)`, `getChannelState(int channel)`, `getRange()`, `getRange(LampSupplyDescriptor desc, IInventory inventory2)`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/lampsupply/LampSupplyGui.java`** — классы: `LampSupplyGui`, `AggregatorBt`
  - Функции: `onMouseClicked()`, `idraw(int x, int y, float f)`, `initGui()`, `newHelper()`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/sixnode/lampsupply/LampSupplyRender.java`** — классы: `LampSupplyRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `getCableRender(@NotNull LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `publishUnserialize(DataInputStream stream)`, `newConnectionType(CableRenderType connectionType)`
- **`java/mods/eln/sixnode/modbusrtu/IModbusSlot.java`** — классы: `IModbusSlot`
  - Функции: `getOffset()`, `getSize()`, `getCoil(int id)`, `getInput(int id)`, `setCoil(int id, boolean value)`, `setHoldingRegister(int id, short value)`, `setInput(int id, boolean value)`, `setInputRegister(int id, short value)`, `writeCoil(int id, boolean value)`, `writeHoldingRegister(int id, short value)`
- **`java/mods/eln/sixnode/modbusrtu/ModbusNullSlot.java`** — классы: `ModbusNullSlot`
  - Функции: `getOffset()`, `getSize()`, `getCoil(int id)`, `getInput(int id)`, `setCoil(int id, boolean value)`, `setHoldingRegister(int id, short value)`, `setInput(int id, boolean value)`, `setInputRegister(int id, short value)`, `writeCoil(int id, boolean value)`, `writeHoldingRegister(int id, short value)`
- **`java/mods/eln/sixnode/modbusrtu/ModbusRtuDescriptor.java`** — классы: `ModbusRtuDescriptor`
  - Функции: `setParent(Item item, int damage)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw(float open, boolean activityLed, boolean errorLed)`
- **`java/mods/eln/sixnode/modbusrtu/ModbusRtuElement.java`** — классы: `ModbusRtuElement`, `ModbusRtuSlowProcess`
  - Функции: `process(double time)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `destroy(EntityPlayerMP entityPlayer)`, `unload()`, `unregister()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `networkSerialize(DataOutputStream stream)`, `sendTx1Syncronise(WirelessTxStatus tx)`, `sendRx1Syncronise(WirelessRxStatus rx)`, `sendRx1Connected(WirelessRxStatus rx)`, `onActivity()`, `onError()`, `networkUnserialize(DataInputStream stream, EntityPlayerMP player)`, `setName(String name)`, `setStation(int port)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `hasGui()`, `addToServer()`, `removeFromServer()`, `getModbusSlot(int id)`, `getCoil(int id)`, `getInput(int id)`, `getSlaveId()`, `setCoil(int id, boolean value)`, `setHoldingRegister(int id, short value)`
- **`java/mods/eln/sixnode/modbusrtu/ModbusRtuGui.java`** — классы: `ModbusRtuGui`, `WirelessTxDeleteListener`, `WirelessTxStatusListener`, `WirelessRxDeleteListener`, `WirelessRxStatusListener`
  - Функции: `initGui()`, `generateTxRd(int x, int y)`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `newHelper()`, `guiObjectEvent(IGuiObject object)`, `guiObjectEvent(IGuiObject object)`, `guiObjectEvent(IGuiObject object)`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/sixnode/modbusrtu/ModbusRtuRender.java`** — классы: `ModbusRtuRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `publishUnserialize(DataInputStream stream)`, `serverPacketUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `getCableRender(LRDU lrdu)`
- **`java/mods/eln/sixnode/modbusrtu/ModbusSlot.java`** — классы: `ModbusSlot`
  - Функции: `getSize()`, `getOffset()`, `writeCoil(int id, boolean value)`, `writeHoldingRegister(int id, short value)`
- **`java/mods/eln/sixnode/modbusrtu/NameId.java`** — классы: `NameId`
- **`java/mods/eln/sixnode/modbusrtu/ServerWirelessRxStatus.java`** — классы: `ServerWirelessRxStatus`
  - Функции: `delete()`, `isConnected()`, `readWireless()`, `getOffset()`, `getSize()`, `getCoil(int id)`, `getInput(int id)`, `setCoil(int id, boolean value)`, `setHoldingRegister(int id, short value)`, `setInput(int id, boolean value)`, `setInputRegister(int id, short value)`, `writeCoil(int id, boolean value)`, `writeHoldingRegister(int id, short value)`
- **`java/mods/eln/sixnode/modbusrtu/ServerWirelessTxStatus.java`** — классы: `ServerWirelessTxStatus`
  - Функции: `setName(String name)`, `delete()`, `getCoordinate()`, `getRange()`, `getChannel()`, `getValue()`, `setValue(double value)`, `getOffset()`, `getSize()`, `getCoil(int id)`, `getInput(int id)`, `setCoil(int id, boolean value)`, `setHoldingRegister(int id, short value)`, `setInput(int id, boolean value)`, `setInputRegister(int id, short value)`, `writeCoil(int id, boolean value)`, `writeHoldingRegister(int id, short value)`
- **`java/mods/eln/sixnode/modbusrtu/WirelessRxStatus.java`** — классы: `WirelessRxStatus`
  - Функции: `setUUID(int uuid)`, `writeTo(DataOutputStream packet)`, `readFrom(DataInputStream stream)`, `setName(String name)`, `setUuid(int uuid)`, `setId(int id)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/modbusrtu/WirelessTxStatus.java`** — классы: `WirelessTxStatus`
  - Функции: `setUUID(int uuid)`, `writeTo(DataOutputStream packet)`, `readFrom(DataInputStream stream)`, `setName(String name)`, `setId(int id)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/modbusrtu/modbusAnalogIoSlot.java`** — классы: `modbusAnalogIoSlot`
  - Функции: `getCoil(int id)`, `getInput(int id)`, `setCoil(int id, boolean value)`, `setHoldingRegister(int id, short value)`, `setInput(int id, boolean value)`, `setInputRegister(int id, short value)`
- **`java/mods/eln/sixnode/resistor/ResistorContainer.java`** — классы: `ResistorContainer`
- **`java/mods/eln/sixnode/resistor/ResistorDescriptor.java`** — классы: `ResistorDescriptor`
  - Функции: `getRsValue(IInventory inventory)`, `setParent(net.minecraft.item.Item item, int damage)`, `draw(float wiperPos)`, `shouldUseRenderHelper(IItemRenderer.ItemRenderType type, ItemStack item, IItemRenderer.ItemRendererHelper helper)`, `handleRenderType(ItemStack item, IItemRenderer.ItemRenderType type)`, `renderItem(IItemRenderer.ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List<String> list, boolean par4)`, `addRealismContext(List<String> list)`
- **`java/mods/eln/sixnode/resistor/ResistorElement.java`** — классы: `ResistorElement`
  - Функции: `networkSerialize(DataOutputStream stream)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `inventoryChanged()`, `setupPhysical()`, `getInventory()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/resistor/ResistorGui.java`** — классы: `ResistorGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/sixnode/resistor/ResistorRender.java`** — классы: `ResistorRender`
  - Функции: `publishUnserialize(DataInputStream stream)`, `draw()`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/rs485cable/Rs485CableDescriptor.java`** — классы: `Rs485CableDescriptor`
  - Функции: `setParent(Item item, int damage)`
- **`java/mods/eln/sixnode/rs485cable/Rs485CableElement.java`** — классы: `Rs485CableElement`
  - Функции: `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `thermoMeterString()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `initialize()`
- **`java/mods/eln/sixnode/rs485cable/Rs485CableRender.java`** — классы: `Rs485CableRender`
  - Функции: `draw()`, `glListDraw()`, `glListEnable()`, `getCableRender(@NotNull LRDU lrdu)`
- **`java/mods/eln/sixnode/thermalcable/ThermalCableDescriptor.java`** — классы: `ThermalCableDescriptor`
  - Функции: `addToData(boolean enable)`, `setParent(Item item, int damage)`, `getDescriptorFrom(ItemStack itemStack)`, `setThermalLoadFrom(ItemStack itemStack, ThermalLoad thermalLoad)`, `setThermalLoad(ThermalLoad thermalLoad)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addRealismContext(List<String> list)`
- **`java/mods/eln/sixnode/thermalcable/ThermalCableElement.java`** — классы: `ThermalCableElement`
  - Функции: `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`
- **`java/mods/eln/sixnode/thermalcable/ThermalCableRender.java`** — классы: `ThermalCableRender`
  - Функции: `drawCableAuto()`, `draw()`, `glListDraw()`, `glListEnable()`, `publishUnserialize(DataInputStream stream)`, `getCableRender(@NotNull LRDU lrdu)`, `getCableDry(LRDU lrdu)`
- **`java/mods/eln/sixnode/thermalsensor/ThermalSensorContainer.java`** — классы: `ThermalSensorContainer`
- **`java/mods/eln/sixnode/thermalsensor/ThermalSensorDescriptor.java`** — классы: `ThermalSensorDescriptor`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `setParent(Item item, int damage)`, `draw(boolean renderAdapter)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/thermalsensor/ThermalSensorElement.java`** — классы: `ThermalSensorElement`
  - Функции: `getInventory()`, `canBePlacedOnSide(Direction side, int type)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `initialize()`, `inventoryChanged()`, `computeElectricalLoad()`, `isItemThermalCable()`, `isItemElectricalCable()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/thermalsensor/ThermalSensorGui.java`** — классы: `ThermalSensorGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/sixnode/thermalsensor/ThermalSensorProcess.java`** — классы: `ThermalSensorProcess`
  - Функции: `process(double time)`, `setOutput(double physical)`
- **`java/mods/eln/sixnode/thermalsensor/ThermalSensorRender.java`** — классы: `ThermalSensorRender`
  - Функции: `draw()`, `getCableRender(LRDU lrdu)`, `publishUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `getCableRender(LRDU lrdu)`
- **`java/mods/eln/sixnode/tutorialsign/TutorialSignDescriptor.java`** — классы: `TutorialSignDescriptor`
  - Функции: `setupColor(float factor, float alpha)`, `draw(float factor)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`
- **`java/mods/eln/sixnode/tutorialsign/TutorialSignElement.java`** — классы: `TutorialSignElement`
  - Функции: `resetBalise()`, `getText(String balise)`, `setBalise(String name)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `setTextFile(String name)`, `writeToNBT(NBTTagCompound nbt)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `thermoMeterString()`, `networkSerialize(DataOutputStream stream)`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `initialize()`, `onBlockActivated(EntityPlayer entityPlayer, Direction side, float vx, float vy, float vz)`
- **`java/mods/eln/sixnode/tutorialsign/TutorialSignGui.java`** — классы: `TutorialSignGui`
  - Функции: `newHelper()`, `initGui()`, `textFieldNewValue(GuiTextFieldEln textField, String value)`
- **`java/mods/eln/sixnode/tutorialsign/TutorialSignOverlay.java`** — классы: `TutorialSignOverlay`
  - Функции: `render(RenderGameOverlayEvent.Text event)`
- **`java/mods/eln/sixnode/tutorialsign/TutorialSignRender.java`** — классы: `TutorialSignRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `publishUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/sixnode/wirelesssignal/IWirelessSignalSpot.java`** — классы: `IWirelessSignalSpot`
  - Функции: `getTx()`, `getSpot()`, `getCoordonate()`, `getRange()`
- **`java/mods/eln/sixnode/wirelesssignal/IWirelessSignalTx.java`** — классы: `IWirelessSignalTx`
  - Функции: `getCoordinate()`, `getRange()`, `getChannel()`, `getValue()`
- **`java/mods/eln/sixnode/wirelesssignal/WirelessSignalAnalyserItemDescriptor.java`** — классы: `WirelessSignalAnalyserItemDescriptor`
  - Функции: `onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side, float vx, float vy, float vz)`
- **`java/mods/eln/sixnode/wirelesssignal/WirelessUtils.java`** — классы: `WirelessUtils`, `WirelessSignalSpot`
  - Функции: `getTx(IWirelessSignalSpot root, HashMap<String, HashSet<IWirelessSignalTx>> txSet, HashMap<IWirelessSignalTx, Double> txStrength)`, `getTx(IWirelessSignalSpot from, HashMap<String, HashSet<IWirelessSignalTx>> txSet, HashMap<IWirelessSignalTx, Double> txStrength, HashSet<IWirelessSignalSpot> spotSet, boolean isRoot, double strength)`, `addTo(IWirelessSignalTx tx, double strength, Map<String, HashSet<IWirelessSignalTx>> reg, Map<IWirelessSignalTx, Double> txStrength)`, `buildSpot(Coordinate c, String channel, int range)`, `isInRange(Coordinate txC, Coordinate rxC, double range)`, `getVirtualDistance(Coordinate txC, Coordinate rxC, double distance)`, `getTx()`, `getSpot()`, `getCoordonate()`, `getRange()`
- **`java/mods/eln/sixnode/wirelesssignal/aggregator/BiggerAggregator.java`** — классы: `BiggerAggregator`
  - Функции: `aggregate(Collection<IWirelessSignalTx> txs)`
- **`java/mods/eln/sixnode/wirelesssignal/aggregator/IWirelessSignalAggregator.java`** — классы: `IWirelessSignalAggregator`
  - Функции: `aggregate(Collection<IWirelessSignalTx> txs)`
- **`java/mods/eln/sixnode/wirelesssignal/aggregator/SmallerAggregator.java`** — классы: `SmallerAggregator`
  - Функции: `aggregate(Collection<IWirelessSignalTx> txs)`
- **`java/mods/eln/sixnode/wirelesssignal/aggregator/ToogleAggregator.java`** — классы: `ToogleAggregator`
  - Функции: `aggregate(Collection<IWirelessSignalTx> txs)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/wirelesssignal/repeater/WirelessSignalRepeaterDescriptor.java`** — классы: `WirelessSignalRepeaterDescriptor`
  - Функции: `setParent(Item item, int damage)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw()`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List<String> list, boolean par4)`, `addRealismContext(List<String> list)`
- **`java/mods/eln/sixnode/wirelesssignal/repeater/WirelessSignalRepeaterElement.java`** — классы: `WirelessSignalRepeaterElement`
  - Функции: `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `globalBoot()`, `destroy(EntityPlayerMP entityPlayer)`, `unload()`, `unregister()`, `initialize()`, `readFromNBT(@NotNull NBTTagCompound nbt)`
- **`java/mods/eln/sixnode/wirelesssignal/repeater/WirelessSignalRepeaterProcess.java`** — классы: `WirelessSignalRepeaterProcess`
  - Функции: `process(double time)`, `getTx()`, `getSpot()`, `getCoordonate()`, `getRange()`
- **`java/mods/eln/sixnode/wirelesssignal/repeater/WirelessSignalRepeaterRender.java`** — классы: `WirelessSignalRepeaterRender`
  - Функции: `getCableRender(LRDU lrdu)`, `draw()`
- **`java/mods/eln/sixnode/wirelesssignal/rx/WirelessSignalRxDescriptor.java`** — классы: `WirelessSignalRxDescriptor`
  - Функции: `setParent(Item item, int damage)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw(boolean connection)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List<String> list, boolean par4)`, `addRealismContext(List<String> list)`
- **`java/mods/eln/sixnode/wirelesssignal/rx/WirelessSignalRxElement.java`** — классы: `WirelessSignalRxElement`
  - Функции: `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `setConnection(boolean connection)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `getCoordinate()`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `networkSerialize(DataOutputStream stream)`, `getAggregator()`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/wirelesssignal/rx/WirelessSignalRxGui.java`** — классы: `WirelessSignalRxGui`, `AggregatorBt`
  - Функции: `onMouseClicked()`, `idraw(int x, int y, float f)`, `initGui()`, `newHelper()`, `preDraw(float f, int x, int y)`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/sixnode/wirelesssignal/rx/WirelessSignalRxProcess.java`** — классы: `WirelessSignalRxProcess`
  - Функции: `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/sixnode/wirelesssignal/rx/WirelessSignalRxRender.java`** — классы: `WirelessSignalRxRender`
  - Функции: `getCableRender(@NotNull LRDU lrdu)`, `draw()`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `publishUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/wirelesssignal/source/WirelessSignalSourceDescriptor.java`** — классы: `WirelessSignalSourceDescriptor`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List<String> list, boolean par4)`, `draw(float factor, float distance, TileEntity e)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `setParent(Item item, int damage)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addRealismContext(List<String> list)`
- **`java/mods/eln/sixnode/wirelesssignal/source/WirelessSignalSourceElement.java`** — классы: `WirelessSignalSourceElement`, `AutoResetProcess`
  - Функции: `process(double time)`, `reset()`, `getElectricalLoad(@NotNull LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(@NotNull LRDU lrdu)`, `multiMeterString()`, `thermoMeterString()`, `getWaila()`, `initialize()`, `onBlockActivated(@NotNull EntityPlayer entityPlayer, @NotNull Direction side, float vx, float vy, float vz)`, `destroy(EntityPlayerMP entityPlayer)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `getCoordinate()`, `getRange()`, `getChannel()`, `getValue()`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `networkSerialize(DataOutputStream stream)`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/wirelesssignal/source/WirelessSignalSourceGui.java`** — классы: `WirelessSignalSourceGui`
  - Функции: `initGui()`, `newHelper()`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/sixnode/wirelesssignal/source/WirelessSignalSourceRender.java`** — классы: `WirelessSignalSourceRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `getCableRender(@NotNull LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `publishUnserialize(DataInputStream stream)`
- **`java/mods/eln/sixnode/wirelesssignal/tx/WirelessSignalTxDescriptor.java`** — классы: `WirelessSignalTxDescriptor`
  - Функции: `draw()`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `setParent(Item item, int damage)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getFrontFromPlace(@NotNull Direction side, @NotNull EntityPlayer player)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List<String> list, boolean par4)`, `addRealismContext(List<String> list)`
- **`java/mods/eln/sixnode/wirelesssignal/tx/WirelessSignalTxElement.java`** — классы: `WirelessSignalTxElement`, `LightningGlitchProcess`
  - Функции: `process(double time)`, `channelRegister(IWirelessSignalTx tx)`, `channelRemove(IWirelessSignalTx tx)`, `getElectricalLoad(LRDU lrdu, int mask)`, `getThermalLoad(@NotNull LRDU lrdu, int mask)`, `getConnectionMask(LRDU lrdu)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `destroy(EntityPlayerMP entityPlayer)`, `unload()`, `unregister()`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(@NotNull NBTTagCompound nbt)`, `getCoordinate()`, `getRange()`, `getChannel()`, `getValue()`, `networkUnserialize(DataInputStream stream)`, `hasGui()`, `networkSerialize(DataOutputStream stream)`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/sixnode/wirelesssignal/tx/WirelessSignalTxGui.java`** — классы: `WirelessSignalTxGui`
  - Функции: `initGui()`, `newHelper()`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/sixnode/wirelesssignal/tx/WirelessSignalTxRender.java`** — классы: `WirelessSignalTxRender`
  - Функции: `draw()`, `getCableRender(LRDU lrdu)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `publishUnserialize(DataInputStream stream)`
- **`kotlin/mods/eln/sixnode/AnalogChips.kt`** — классы: `AnalogChipDescriptor`, `AnalogChipElement`, `AnalogChipRender`, `AnalogFunction`, `OpAmp`, `PIDRegulator`, `PIDRegulatorElement`, `PIDRegulatorRender`, `PIDRegulatorGui`, `VoltageControlledSawtoothOscillator`, `VoltageControlledSineOscillator`, `Amplifier`, `AmplifierElement`, `AmplifierRender`, `AmplifierGui`, `VoltageControlledAmplifier`, `SummingUnit`, `SummingUnitElement`, `SummingUnitRender`, `SummingUnitGui`, `SampleAndHold`, `Filter`, `FilterElement`, `class`, `FilterRender`, `FilterGui`
  - Функции: `draw()`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`, `setParent(item: Item?, damage: Int)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>?, par4: Boolean)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `draw()`, `getCableRender(lrdu: LRDU)`, `process(inputs: Array<Double?>, deltaTime: Double)`, `getWaila(inputs: Array<Double?>, output: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(inputs: Array<Double?>, deltaTime: Double)`, `process(inputs: Array<Double?>, deltaTime: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `getWaila(inputs: Array<Double?>, output: Double)`, `hasGui()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `publishUnserialize(stream: DataInputStream)`, `initGui()`, `preDraw(f: Float, x: Int, y: Int)`, `guiObjectEvent(`object`: IGuiObject?)`, `newHelper()`, `process(inputs: Array<Double?>, deltaTime: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(inputs: Array<Double?>, deltaTime: Double)`, `process(inputs: Array<Double?>, deltaTime: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `getWaila(inputs: Array<Double?>, output: Double)`, `hasGui()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `publishUnserialize(stream: DataInputStream)`, `initGui()`, `newHelper()`, `process(inputs: Array<Double?>, deltaTime: Double)`, `getWaila(inputs: Array<Double?>, output: Double)`, `process(inputs: Array<Double?>, deltaTime: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `getWaila(inputs: Array<Double?>, output: Double)`, `hasGui()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `publishUnserialize(stream: DataInputStream)`, `initGui()`, `newHelper()`, `process(inputs: Array<Double?>, deltaTime: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(inputs: Array<Double?>, deltaTime: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `hasGui()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `publishUnserialize(stream: DataInputStream)`, `initGui()`, `guiObjectEvent(`object`: IGuiObject)`, `preDraw(f: Float, x: Int, y: Int)`, `newHelper()`
- **`kotlin/mods/eln/sixnode/ConduitCableDescriptor.kt`** — классы: `ConduitCableDescriptor`, `ConduitCableElement`, `ConduitCableRender`
  - Функции: `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `addRealismContext(list: MutableList<String>)`, `getNodeMask()`, `bindCableTexture()`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `getWaila()`, `multiMeterString()`, `thermoMeterString()`, `getCableRender(lrdu: LRDU)`, `glListEnable()`, `glListDraw()`, `draw()`, `drawCableAuto()`
- **`kotlin/mods/eln/sixnode/CurrentSourceSix.kt`** — классы: `CurrentSourceDescriptor`, `CurrentSourceElement`, `CurrentSourceGui`, `CurrentSourceRender`
  - Функции: `draw()`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `addRealismContext(list: MutableList<String?>)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `canBePlacedOnSide(player: EntityPlayer?, side: Direction)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `initialize()`, `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui()`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `newHelper()`, `initGui()`, `textFieldNewValue(textField: GuiTextFieldEln, value: String)`, `draw()`, `publishUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `getCableRender(lrdu: LRDU)`
- **`kotlin/mods/eln/sixnode/ElectricalFuse.kt`** — классы: `ElectricalFuseHolderDescriptor`, `ElectricalFuseHolderElement`, `ElectricalFuseHolderRender`
  - Функции: `setParent(item: Item?, damage: Int)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `draw(installedFuse: ElectricalFuseDescriptor?)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>?, par4: Boolean)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `networkSerialize(stream: DataOutputStream)`, `refreshSwitchResistor()`, `initialize()`, `computeElectricalLoad()`, `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `draw()`, `publishUnserialize(stream: DataInputStream)`
- **`kotlin/mods/eln/sixnode/ElectricalVuMeter.kt`** — классы: `ElectricalVuMeterDescriptor`, `class`, `ElectricalVuMeterElement`, `ElectricalVuMeterRender`, `ElectricalVuMeterSlowProcess`
  - Функции: `setParent(item: Item, damage: Int)`, `draw(factorArg: Float, entity: TileEntity?)`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `shouldUseRenderHelperEln(type: IItemRenderer.ItemRenderType?, item: ItemStack?, helper: IItemRenderer.ItemRendererHelper?)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`, `canBePlacedOnSide(player: EntityPlayer?, side: Direction)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(stream: DataOutputStream)`, `initialize()`, `draw()`, `refresh(deltaT: Float)`, `cameraDrawOptimisation()`, `publishUnserialize(stream: DataInputStream)`, `getCableRender(lrdu: LRDU)`, `process(time: Double)`
- **`kotlin/mods/eln/sixnode/EmergencyLamp.kt`** — классы: `EmergencyLampDescriptor`, `EmergencyLampElement`, `class`, `EmergencyLampRender`, `EmergencyLampGui`
  - Функции: `draw(onCeiling: Boolean = false, on: Boolean = false, mirrorSign: Boolean = false)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`, `initialize()`, `getConnectionMask(lrdu: LRDU)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `multiMeterString()`, `thermoMeterString()`, `getWaila()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `hasGui()`, `draw()`, `publishUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `getCableRender(lrdu: LRDU)`, `initGui()`, `guiObjectEvent(`object`: IGuiObject)`, `newHelper()`, `preDraw(f: Float, x: Int, y: Int)`
- **`kotlin/mods/eln/sixnode/LogicGate.kt`** — классы: `LogicGateDescriptor`, `LogicGateElement`, `LogicGateRender`, `LogicFunction`, `Not`, `And`, `Nand`, `Or`, `Nor`, `Xor`, `XNor`, `SchmittTrigger`, `Oscillator`, `TriggeredLogicFunction`, `DFlipFlop`, `JKFlipFlop`, `PalDescriptor`, `PalElement`, `PalRender`, `PalGui`, `Pal`
  - Функции: `draw()`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`, `setParent(item: Item?, damage: Int)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>?, par4: Boolean)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `draw()`, `getCableRender(lrdu: LRDU)`, `process(inputs: Array<Double?>)`, `process(inputs: List<Boolean?>)`, `getWaila(inputs: Array<Double?>, output: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(inputs: List<Boolean?>)`, `process(inputs: List<Boolean?>)`, `process(inputs: List<Boolean?>)`, `process(inputs: List<Boolean?>)`, `process(inputs: List<Boolean?>)`, `process(inputs: List<Boolean?>)`, `process(inputs: List<Boolean?>)`, `process(inputs: Array<Double?>)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(inputs: Array<Double?>)`, `getWaila(inputs: Array<Double?>, output: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(inputs: Array<Double?>)`, `process(inputs: List<Boolean?>)`, `onRisingEdge(inputs: List<Boolean?>, state: Boolean)`, `onFallingEdge(inputs: List<Boolean?>, state: Boolean)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `onRisingEdge(inputs: List<Boolean?>, state: Boolean)`, `onRisingEdge(inputs: List<Boolean?>, state: Boolean)`, `hasGui()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `publishUnserialize(stream: DataInputStream)`, `initGui()`, `preDraw(f: Float, x: Int, y: Int)`, `guiObjectEvent(sender: IGuiObject?)`, `newHelper()`, `process(inputs: List<Boolean?>)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`
- **`kotlin/mods/eln/sixnode/PortableNaN.kt`** — классы: `PortableNaNDescriptor`, `PortableNaNElement`, `PortableNaNRender`
  - Функции: `applyTo(electricalLoad: ElectricalLoad, rsFactor: Double)`, `applyTo(electricalLoad: ElectricalLoad)`, `applyTo(resistor: Resistor)`, `applyTo(resistor: Resistor, factor: Double)`, `applyTo(thermalLoad: ThermalLoad)`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `addRealismContext(list: MutableList<String>?)`, `getNodeMask()`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `initialize()`, `multiMeterString()`, `thermoMeterString()`, `getWaila()`, `drawCableAuto()`, `draw()`, `glListDraw()`, `glListEnable()`, `getCableRender(lrdu: LRDU)`
- **`kotlin/mods/eln/sixnode/PowerCapacitor.kt`** — классы: `PowerCapacitorSixDescriptor`, `PowerCapacitorSixElement`, `PowerCapacitorSixRender`, `PowerCapacitorSixGui`, `PowerCapacitorSixContainer`
  - Функции: `getCValue(cableCount: Int, nominalDielVoltage: Double)`, `getCValue(inventory: IInventory)`, `getUNominalValue(inventory: IInventory)`, `setParent(item: Item, damage: Int)`, `draw()`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `addRealismContext(list: MutableList<String>?)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`, `process(time: Double)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `inventoryChanged()`, `setupPhysical()`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `acceptsStack(stack: ItemStack)`, `newStackOfSize(size: Int)`, `acceptsStack(stack: ItemStack)`, `newStackOfSize(items: Int)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `draw()`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `guiObjectEvent(`object`: IGuiObject)`, `postDraw(f: Float, x: Int, y: Int)`, `newHelper()`
- **`kotlin/mods/eln/sixnode/PowerInductorSix.kt`** — классы: `PowerInductorSixDescriptor`, `PowerInductorSixElement`, `PowerInductorSixRender`, `PowerInductorSixGui`, `PowerInductorSixContainer`
  - Функции: `getlValue(cableCount: Int)`, `getlValue(inventory: IInventory)`, `getRsValue(inventory: IInventory)`, `setParent(item: Item, damage: Int)`, `draw()`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `addRealismContext(list: MutableList<String>?)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `inventoryChanged()`, `setupPhysical()`, `readFromNBT(nbt: NBTTagCompound)`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `acceptsStack(stack: ItemStack)`, `newStackOfSize(items: Int)`, `acceptsStack(stack: ItemStack)`, `newStackOfSize(items: Int)`, `acceptsStack(stack: ItemStack)`, `newStackOfSize(items: Int)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `draw()`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `guiObjectEvent(`object`: IGuiObject)`, `postDraw(f: Float, x: Int, y: Int)`, `newHelper()`
- **`kotlin/mods/eln/sixnode/PowerSinkSix.kt`** — классы: `PowerSinkDescriptor`, `PowerSinkElement`, `PowerSinkGui`, `PowerSinkRender`
  - Функции: `draw()`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `canBePlacedOnSide(player: EntityPlayer?, side: Direction)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `initialize()`, `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui()`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `newHelper()`, `initGui()`, `textFieldNewValue(textField: GuiTextFieldEln, value: String)`, `draw()`, `publishUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `getCableRender(lrdu: LRDU)`
- **`kotlin/mods/eln/sixnode/PowerSourceSix.kt`** — классы: `PowerSourceDescriptor`, `PowerSourceElement`, `PowerSourceGui`, `PowerSourceRender`
  - Функции: `draw()`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `canBePlacedOnSide(player: EntityPlayer?, side: Direction)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `initialize()`, `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui()`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `newHelper()`, `initGui()`, `textFieldNewValue(textField: GuiTextFieldEln, value: String)`, `draw()`, `publishUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `getCableRender(lrdu: LRDU)`
- **`kotlin/mods/eln/sixnode/Scanner.kt`** — классы: `ScannerDescriptor`, `class`, `ScannerElement`, `ScannerRender`
  - Функции: `draw(mode: ScanMode)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `fromByte(type: Byte)`, `scanBlock(scannedCoord: Coordinate, targetSide: ForgeDirection)`, `scanTileEntity(te: TileEntity, targetSide: ForgeDirection)`, `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `thermoMeterString()`, `initialize()`, `networkSerialize(stream: DataOutputStream)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `draw()`, `publishUnserialize(stream: DataInputStream)`, `getCableRender(lrdu: LRDU)`
- **`kotlin/mods/eln/sixnode/VariableInductorSix.kt`** — классы: `VariableInductorSixDescriptor`, `VariableInductorSixElement`, `VariableInductorSixRender`, `VariableInductorSixGui`, `VariableInductorSixContainer`
  - Функции: `setParent(item: Item, damage: Int)`, `draw()`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `addRealismContext(list: MutableList<String>?)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`, `getRsValue(inventory: IInventory)`, `getlValue(cableCount: Int)`, `inductanceFromControl(control: Double)`, `maxInductance()`, `minInductance()`, `process(time: Double)`, `forceUpdate()`, `update(force: Boolean)`, `controlNormalized()`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `initialize()`, `inventoryChanged()`, `setupPhysical()`, `readFromNBT(nbt: NBTTagCompound)`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `draw()`, `getCableRender(lrdu: LRDU)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `guiObjectEvent(`object`: IGuiObject)`, `newHelper()`
- **`kotlin/mods/eln/sixnode/currentcable/CurrentCable.kt`** — классы: `CurrentCableDescriptor`, `CurrentCableElement`, `CurrentCableRender`
  - Функции: `applyTo(electricalLoad: ElectricalLoad, rsFactor: Double)`, `applyTo(electricalLoad: ElectricalLoad)`, `applyTo(resistor: Resistor)`, `applyTo(resistor: Resistor, factor: Double)`, `applyTo(thermalLoad: ThermalLoad)`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `addRealismContext(list: MutableList<String>)`, `getNodeMask()`, `bindCableTexture()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `thermoMeterString()`, `networkSerialize(stream: DataOutputStream)`, `initialize()`, `drawCableAuto()`, `draw()`, `glListDraw()`, `glListEnable()`, `publishUnserialize(stream: DataInputStream)`, `getCableRender(lrdu: LRDU)`, `getCableDry(lrdu: LRDU?)`
- **`kotlin/mods/eln/sixnode/electricalcable/ElectricalSignalBusCableElement.kt`** — классы: `ElectricalSignalBusCableElement`
  - Функции: `initialize()`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getWaila()`, `multiMeterString()`, `newConnectionAt(connection: NodeConnection?, isA: Boolean)`
- **`kotlin/mods/eln/sixnode/electricalfiredetector/ElectricalFireDetectorContainer.kt`** — классы: `ElectricalFireDetectorContainer`
- **`kotlin/mods/eln/sixnode/electricalfiredetector/ElectricalFireDetectorGui.kt`** — классы: `ElectricalFireDetectorGui`
  - Функции: `newHelper()`
- **`kotlin/mods/eln/sixnode/electricalfiredetector/ElectricalFireDetectorRender.kt`** — классы: `ElectricalFireDetectorRender`
  - Функции: `getVolume()`, `draw()`, `publishUnserialize(stream: DataInputStream)`, `refresh(deltaT: Float)`, `getCableRender(lrdu: LRDU)`, `newGuiDraw(side: Direction, player: EntityPlayer)`
- **`kotlin/mods/eln/sixnode/lampsocket/LampSocketProcess.kt`** — классы: `LampSocketProcess`
  - Функции: `findBestSupply(here: Coordinate, forceUpdate: Boolean = false)`, `updateNearbyBlocks(growRate: Double, nominalLight: Double, actualLight: Int, deltaT: Double)`, `process(time: Double)`, `lampAgeFactor(voltage: Double)`, `rotateAroundZ(v: Vec3, par1: Float)`, `placeSpot(newLight: Int)`, `isOpaque(coord: Coordinate)`, `setLightAt(coord: Coordinate, value: Int)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`
- **`kotlin/mods/eln/sixnode/modbusrtu/IModbusSlave.kt`** — классы: `IModbusSlave`
  - Функции: `getCoil(address: Int)`, `setCoil(address: Int, value: Boolean)`, `getInput(address: Int)`, `getInputRegister(address: Int)`, `getHoldingRegister(address: Int)`, `setHoldingRegister(address: Int, value: Short)`
- **`kotlin/mods/eln/sixnode/modbusrtu/IllegalAddressException.kt`** — классы: `IllegalAddressException`
- **`kotlin/mods/eln/sixnode/modbusrtu/ModbusTcpServer.kt`** — классы: `ModbusTcpServer`
  - Функции: `start()`, `handle(output: OutputStream)`, `readCoils(slave: IModbusSlave, response: ByteBuffer)`, `readDiscreteInputs(slave: IModbusSlave, response: ByteBuffer)`, `readInputRegisters(slave: IModbusSlave, response: ByteBuffer)`, `readHoldingRegisters(slave: IModbusSlave, response: ByteBuffer)`, `writeSingleCoil(slave: IModbusSlave, response: ByteBuffer)`, `writeSingleRegister(slave: IModbusSlave, response: ByteBuffer)`, `writeMultipleCoils(slave: IModbusSlave, response: ByteBuffer)`, `writeMultipleRegisters(slave: IModbusSlave, response: ByteBuffer)`, `destroy()`, `start()`, `add(slave: IModbusSlave)`, `remove(slave: IModbusSlave)`, `destroy()`
- **`kotlin/mods/eln/sixnode/mqttmeter/MqttEnergyMeterContainer.kt`** — классы: `MqttEnergyMeterContainer`
- **`kotlin/mods/eln/sixnode/mqttmeter/MqttEnergyMeterElement.kt`** — классы: `MqttEnergyMeterElement`, `FlowSample`
  - Функции: `onBlockActivated(entityPlayer: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `inventoryChanged()`, `updateCable()`, `initialize()`, `multiMeterString()`, `getWaila()`, `destroy(entityPlayer: EntityPlayerMP?)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream, player: EntityPlayerMP?)`, `resetCounters()`, `toggleState()`, `ensureMeterId()`, `ensureDefaultServerName()`, `updateServerMatch()`, `mqttDisconnect()`, `handleCommand(command: MqttMeterCommand)`, `setEnabledState(enabled: Boolean)`, `process(time: Double)`, `sendStatsToClients()`, `publishToMqtt(flow: FlowSample)`, `captureFlow()`
- **`kotlin/mods/eln/sixnode/mqttmeter/MqttEnergyMeterGui.kt`** — классы: `MqttEnergyMeterGui`
  - Функции: `newHelper()`, `initGui()`, `guiObjectEvent(obj: IGuiObject)`, `preDraw(f: Float, mouseX: Int, mouseY: Int)`
- **`kotlin/mods/eln/sixnode/mqttmeter/MqttEnergyMeterRender.kt`** — классы: `MqttEnergyMeterRender`
  - Функции: `draw()`, `refresh(deltaT: Float)`, `getCableRender(lrdu: LRDU)`, `publishUnserialize(stream: DataInputStream)`, `serverPacketUnserialize(stream: DataInputStream?)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `isServerKnown()`
- **`kotlin/mods/eln/sixnode/mqttsignal/MqttSignalControllerContainer.kt`** — классы: `MqttSignalControllerContainer`
- **`kotlin/mods/eln/sixnode/mqttsignal/MqttSignalControllerDescriptor.kt`** — классы: `MqttSignalControllerDescriptor`
  - Функции: `setParent(item: Item, damage: Int)`, `draw(open: Float, ledState: BooleanArray)`, `handleRenderType(item: ItemStack, type: ItemRenderType)`, `shouldUseRenderHelper(type: ItemRenderType, item: ItemStack, helper: ItemRendererHelper)`, `shouldUseRenderHelperEln(type: ItemRenderType?, item: ItemStack?, helper: ItemRendererHelper?)`, `renderItem(type: ItemRenderType, item: ItemStack, vararg data: Any)`
- **`kotlin/mods/eln/sixnode/mqttsignal/MqttSignalControllerElement.kt`** — классы: `MqttSignalControllerElement`
  - Функции: `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `getWaila()`, `initialize()`, `destroy(entityPlayer: EntityPlayerMP?)`, `unload()`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream, player: EntityPlayerMP?)`, `ensureControllerId()`, `ensureDefaultServerName()`, `updateServerMatch()`, `refreshAllPortModes(silent: Boolean)`, `setPortMode(port: SignalPort, mode: SignalPortMode, silent: Boolean = false)`, `setDesiredVoltage(port: SignalPort, value: Double)`, `mqttDisconnect()`, `publishToMqtt()`, `handleCommand(command: MqttSignalControllerCommand)`, `process(time: Double)`, `defaultModeFor(@Suppress("UNUSED_PARAMETER")`
- **`kotlin/mods/eln/sixnode/mqttsignal/MqttSignalControllerGui.kt`** — классы: `MqttSignalControllerGui`
  - Функции: `newHelper()`, `initGui()`, `guiObjectEvent(obj: IGuiObject)`, `preDraw(f: Float, mouseX: Int, mouseY: Int)`, `tooltipForMode(mode: SignalPortMode)`, `modeLabel(mode: SignalPortMode)`, `colorFor(port: SignalPort)`, `packPortMode(port: SignalPort, mode: SignalPortMode)`
- **`kotlin/mods/eln/sixnode/mqttsignal/MqttSignalControllerRender.kt`** — классы: `MqttSignalControllerRender`
  - Функции: `publishUnserialize(stream: DataInputStream)`, `draw()`, `refresh(deltaT: Float)`, `getCableRender(lrdu: LRDU)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `getPortMode(port: SignalPort)`, `isServerKnown()`
- **`kotlin/mods/eln/sixnode/powersocket/PowerSocketDescriptor.kt`** — классы: `PowerSocketDescriptor`
  - Функции: `setParent(item: Item, damage: Int)`, `draw(color: Int = 0)`, `shouldUseRenderHelper(type: ItemRenderType, item: ItemStack, helper: ItemRendererHelper)`, `handleRenderType(item: ItemStack, type: ItemRenderType)`, `renderItem(type: ItemRenderType, item: ItemStack, vararg data: Any)`, `addRealismContext(list: MutableList<String?>)`, `getFrontFromPlace(side: Direction, player: EntityPlayer)`
- **`kotlin/mods/eln/sixnode/powersocket/PowerSocketElement.kt`** — классы: `PowerSocketElement`
  - Функции: `process(time: Double)`, `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `thermoMeterString()`, `initialize()`, `inventoryChanged()`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `networkUnserialize(stream: DataInputStream)`, `hasGui()`, `networkSerialize(stream: DataOutputStream)`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`
- **`kotlin/mods/eln/sixnode/powersocket/PowerSocketGui.kt`** — классы: `PowerSocketGui`
  - Функции: `initGui()`, `newHelper()`, `guiObjectEvent(`object`: IGuiObject)`
- **`kotlin/mods/eln/sixnode/powersocket/PowerSocketRender.kt`** — классы: `PowerSocketRender`
  - Функции: `drawCables()`, `draw()`, `refresh(deltaT: Float)`, `getCableRender(lrdu: LRDU)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `publishUnserialize(stream: DataInputStream)`
- **`kotlin/mods/eln/sixnode/signalinductor/SignalInductorDescriptor.kt`** — классы: `SignalInductorDescriptor`
  - Функции: `setParent(item: Item, damage: Int)`, `applyTo(load: ElectricalLoad?)`, `applyTo(inductor: Inductor)`
- **`kotlin/mods/eln/sixnode/signalinductor/SignalInductorElement.kt`** — классы: `SignalInductorElement`
  - Функции: `getElectricalLoad(lrdu: LRDU, mask: Int)`, `getThermalLoad(lrdu: LRDU, mask: Int)`, `getConnectionMask(lrdu: LRDU)`, `multiMeterString()`, `thermoMeterString()`, `initialize()`
- **`kotlin/mods/eln/sixnode/signalinductor/SignalInductorRender.kt`** — классы: `SignalInductorRender`
  - Функции: `draw()`

### Пакет `mods.eln.solver` (12 файлов)
Парсер и вычислитель математических и логических выражений (`Equation`, операторы, PID, интегратор, RC, RS-триггер).

- **`kotlin/mods/eln/solver/ConstSymbole.kt`** — классы: `ConstSymbole`
  - Функции: `getValue()`, `getName()`
- **`kotlin/mods/eln/solver/Constant.kt`** — классы: `Constant`
  - Функции: `getValue()`
- **`kotlin/mods/eln/solver/Equation.kt`** — классы: `Equation`, `Eguals`, `NotEguals`, `Bigger`, `Smaller`, `And`, `Or`, `Add`, `Sub`, `Mul`, `Div`, `Mod`, `Inv`, `Not`, `Bracket`, `Abs`, `Sin`, `Cos`, `Asin`, `Acos`, `Pow`, `Ramp`, `Integrator`, `IntegratorMinMax`, `Derivator`, `Pid`, `PidMinMax`, `Min`, `Max`, `Rs`, `RC`, `If`, `BatteryCharge`, `Scale`
  - Функции: `setUpDefaultOperatorAndMapper()`, `addMapper(priority: Int, mapper: IOperatorMapper)`, `addSymbol(symbolList: ArrayList<ISymbole>?)`, `preProcess(exp: String)`, `getDepthMax(list: LinkedList<Any>)`, `getValue()`, `getValue(deltaT: Double)`, `getValue()`, `getValue()`, `getValue()`, `getValue()`, `getValue()`, `getValue()`, `getValue()`, `getValue()`, `getValue()`, `getValue()`, `getValue()`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(time: Double)`, `setOperator(values: Array<IValue>)`, `getValue()`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(time: Double)`, `setOperator(values: Array<IValue>)`, `getValue()`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(time: Double)`, `setOperator(values: Array<IValue>)`, `getValue()`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(time: Double)`, `setOperator(values: Array<IValue>)`, `getValue()`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `process(time: Double)`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `setOperator(values: Array<IValue>)`, `getValue()`, `process(time: Double)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `setOperator(values: Array<IValue>)`, `getValue()`, `setOperator(values: Array<IValue>)`, `getValue()`, `isSymboleUsed(iSymbole: ISymbole)`, `readFromNBT(nbt: NBTTagCompound, str: String)`, `writeToNBT(nbt: NBTTagCompound, str: String)`
- **`kotlin/mods/eln/solver/IOperator.kt`** — классы: `IOperator`
  - Функции: `setOperator(values: Array<IValue>)`
- **`kotlin/mods/eln/solver/IOperatorMapper.kt`** — классы: `IOperatorMapper`
  - Функции: `newOperator(key: String, depthDelta: Int, arg: MutableList<Any>, argOffset: Int)`
- **`kotlin/mods/eln/solver/ISymbole.kt`** — классы: `ISymbole`
  - Функции: `getName()`
- **`kotlin/mods/eln/solver/IValue.kt`** — классы: `IValue`
  - Функции: `getValue()`
- **`kotlin/mods/eln/solver/OperatorAB.kt`** — классы: `OperatorAB`
  - Функции: `setOperator(values: Array<IValue>)`
- **`kotlin/mods/eln/solver/OperatorMapperA.kt`** — классы: `OperatorMapperA`
  - Функции: `newOperator(key: String, depthDelta: Int, arg: MutableList<Any>, argOffset: Int)`
- **`kotlin/mods/eln/solver/OperatorMapperAB.kt`** — классы: `OperatorMapperAB`
  - Функции: `newOperator(key: String, depthDelta: Int, arg: MutableList<Any>, argOffset: Int)`
- **`kotlin/mods/eln/solver/OperatorMapperBracket.kt`** — классы: `OperatorMapperBracket`
  - Функции: `newOperator(key: String, depthDelta: Int, arg: MutableList<Any>, argOffset: Int)`
- **`kotlin/mods/eln/solver/OperatorMapperFunc.kt`** — классы: `OperatorMapperFunc`
  - Функции: `newOperator(key: String, depthDelta: Int, arg: MutableList<Any>, argOffset: Int)`, `isFuncReady(list: List<Any?>, argOffset: Int)`, `removeFunc(list: MutableList<Any>, offset: Int)`

### Пакет `mods.eln.sound` (9 файлов)
Звуковая подсистема и генерация/воспроизведение звуков машин и разрядов.

- **`kotlin/mods/eln/sound/IPlayer.kt`** — классы: `IPlayer`
  - Функции: `play(cmd: SoundCommand)`, `stop(uuid: Int)`
- **`kotlin/mods/eln/sound/LoopedSound.kt`** — классы: `LoopedSound`
  - Функции: `getPositionedSoundLocation()`, `getXPosF()`, `getYPosF()`, `getZPosF()`, `canRepeat()`, `getAttenuationType()`, `getPitch()`, `getVolume()`, `isDonePlaying()`, `getRepeatDelay()`, `update()`
- **`kotlin/mods/eln/sound/LoopedSoundManager.kt`** — классы: `LoopedSoundManager`
  - Функции: `add(loop: LoopedSound?)`, `dispose()`, `sqDistDelta(cx: Double, cy: Double, cz: Double, px: Double, py: Double, pz: Double)`, `process(deltaT: Float)`
- **`kotlin/mods/eln/sound/SoundClient.kt`** — классы: `SoundClient`
  - Функции: `play(p: SoundCommand)`
- **`kotlin/mods/eln/sound/SoundClientEntity.kt`** — классы: `SoundClientEntity`
  - Функции: `isAlive()`, `kill()`
- **`kotlin/mods/eln/sound/SoundClientEventListener.kt`** — классы: `SoundClientEventListener`, `KillSound`
  - Функции: `event(e: PlaySoundSourceEvent)`, `kill()`
- **`kotlin/mods/eln/sound/SoundCommand.kt`** — классы: `SoundCommand`, `class`
  - Функции: `copy()`, `play()`, `set(c: Coordinate)`, `set(c: TileEntity)`, `set(x: Double, y: Double, z: Double, w: World?)`, `applyRange(range: Range?)`, `mediumRange()`, `smallRange()`, `verySmallRange()`, `longRange()`, `mulVolume(volume: Float, pitch: Float)`, `addUuid(uuid: Int)`, `writeTo(stream: DataOutputStream)`, `mulVolume(volume: Double)`, `applyNominalVolume(nominalVolume: Double)`, `mulBlockAttenuation(factor: Double)`, `fromStream(stream: DataInputStream, w: World?)`
- **`kotlin/mods/eln/sound/SoundServer.kt`** — классы: `SoundServer`
  - Функции: `play(p: SoundCommand)`
- **`kotlin/mods/eln/sound/SoundTrack.kt`** — классы: `SoundTrack`, `class`
  - Функции: `copy()`, `applyRange(range: Range?)`, `mediumRange()`, `smallRange()`, `longRange()`, `setVolume(volume: Float, pitch: Float)`, `addUuid(uuid: Int)`

### Пакет `mods.eln.transparentnode` (124 файлов)
Прозрачные/3D-устройства (124 файла: генераторы, турбины, трансформаторы, стационарные аккумуляторы, печи, станки).

- **`java/mods/eln/transparentnode/autominer/AutoMinerContainer.java`** — классы: `AutoMinerContainer`
  - Функции: `newSlots(IInventory inventory)`
- **`java/mods/eln/transparentnode/autominer/AutoMinerDescriptor.java`** — классы: `AutoMinerDescriptor`
  - Функции: `applyTo(ElectricalLoad load)`, `setParent(Item item, int damage)`, `mustHaveFloor()`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `draw(boolean lampState, float[] buttonsState, boolean[] ledsAState, boolean[] ledsPState)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `getPowerCoordonate(World w)`, `getSpawnDeltaX()`, `getSpawnDeltaY()`, `getSpawnDeltaZ()`
- **`java/mods/eln/transparentnode/autominer/AutoMinerElement.java`** — классы: `AutoMinerElement`
  - Функции: `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `onBreakElement()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `getInventory()`, `ghostDestroyed(int UUID)`, `networkSerialize(DataOutputStream stream)`, `setPowerOk(boolean b)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `pushLog(String log)`, `getWaila()`
- **`java/mods/eln/transparentnode/autominer/AutoMinerGuiDraw.java`** — классы: `AutoMinerGuiDraw`
  - Функции: `initGui()`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `guiObjectEvent(IGuiObject object)`, `newHelper()`
- **`java/mods/eln/transparentnode/autominer/AutoMinerPowerNode.java`** — классы: `AutoMinerPowerNode`
  - Функции: `initializeFromThat(@NotNull Direction front, @Nullable EntityLivingBase entityLiving, @Nullable ItemStack itemStack)`, `getSideConnectionMask(Direction directionA, LRDU lrduA)`, `getThermalLoad(Direction directionA, LRDU lrduA, int mask)`, `getElectricalLoad(Direction directionB, LRDU lrduB, int mask)`, `initializeFromNBT()`, `setElement(AutoMinerElement e)`, `writeToNBT(net.minecraft.nbt.NBTTagCompound nbt, String str)`, `readFromNBT(net.minecraft.nbt.NBTTagCompound nbt, String str)`
- **`java/mods/eln/transparentnode/autominer/AutoMinerRender.java`** — классы: `AutoMinerRender`
  - Функции: `getVolume()`, `pushLog(String string)`, `draw()`, `refresh(float deltaT)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `networkUnserialize(DataInputStream stream)`, `serverPacketUnserialize(DataInputStream stream)`, `cameraDrawOptimisation()`
- **`java/mods/eln/transparentnode/autominer/AutoMinerSlowProcess.java`** — классы: `AutoMinerSlowProcess`, `jobType`
  - Функции: `toggleSilkTouch()`, `isReadyToDrill()`, `isStorageReady()`, `process(double time)`, `getDropInventory()`, `drop(ItemStack stack)`, `isMinable(Block block)`, `setupJob()`, `setJob(jobType job)`, `checkIsOre(Coordinate coordinate)`, `onBreakElement()`, `destroyPipe()`, `dropPipe()`, `ghostDestroyed()`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/transparentnode/computercraftio/ComputerCraftIoDescriptor.java`** — классы: `ComputerCraftIoDescriptor`
  - Функции: `setParent(Item item, int damage)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw(int eggStackSize, float powerFactor)`
- **`java/mods/eln/transparentnode/computercraftio/ComputerCraftIoElement.java`** — классы: `ComputerCraftIoElement`
  - Функции: `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `getType()`, `getMethodNames()`, `attach(IComputerAccess computer)`, `detach(IComputerAccess computer)`, `equals(IPeripheral other)`, `getWaila()`
- **`java/mods/eln/transparentnode/computercraftio/ComputerCraftIoRender.java`** — классы: `ComputerCraftIoRender`
  - Функции: `draw()`
- **`java/mods/eln/transparentnode/computercraftio/PeripheralHandler.java`** — классы: `PeripheralHandler`
  - Функции: `getPeripheral(World world, int x, int y, int z, int side)`, `register()`
- **`java/mods/eln/transparentnode/eggincubator/EggIncubatorContainer.java`** — классы: `EggIncubatorContainer`
  - Функции: `getNode()`, `getRefreshRateDivider()`
- **`java/mods/eln/transparentnode/eggincubator/EggIncubatorDescriptor.java`** — классы: `EggIncubatorDescriptor`
  - Функции: `setParent(Item item, int damage)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw(int eggStackSize, float powerFactor)`, `applyTo(NbtElectricalLoad powerLoad)`, `setState(Resistor powerLoad, boolean enable)`, `addCollisionBoxesToList(AxisAlignedBB par5AxisAlignedBB, List list, World world, int x, int y, int z)`
- **`java/mods/eln/transparentnode/eggincubator/EggIncubatorElement.java`** — классы: `EggIncubatorElement`, `EggIncubatorProcess`
  - Функции: `resetEnergy()`, `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`, `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `inventoryChange(IInventory inventory)`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `getLightOpacity()`, `getInventory()`, `networkSerialize(DataOutputStream stream)`, `getWaila()`
- **`java/mods/eln/transparentnode/eggincubator/EggIncubatorGuiDraw.java`** — классы: `EggIncubatorGuiDraw`
  - Функции: `initGui()`, `preDraw(float f, int x, int y)`, `guiObjectEvent(IGuiObject object)`, `newHelper()`
- **`java/mods/eln/transparentnode/eggincubator/EggIncubatorInventory.java`** — классы: `EggIncubatorInventory`
  - Функции: `canInsertItem(int var1, ItemStack var2, int var3)`, `canExtractItem(int var1, ItemStack var2, int var3)`
- **`java/mods/eln/transparentnode/eggincubator/EggIncubatorRender.java`** — классы: `EggIncubatorRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `networkUnserialize(DataInputStream stream)`, `getCableRenderSide(@NotNull Direction side, @NotNull LRDU lrdu)`, `notifyNeighborSpawn()`
- **`java/mods/eln/transparentnode/electricalantennarx/ElectricalAntennaRxDescriptor.java`** — классы: `ElectricalAntennaRxDescriptor`
  - Функции: `setParent(Item item, int damage)`, `getFrontType()`, `mustHaveWallFrontInverse()`, `mustHaveFloor()`, `draw()`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/transparentnode/electricalantennarx/ElectricalAntennaRxElement.java`** — классы: `ElectricalAntennaRxElement`
  - Функции: `getSignal()`, `setPowerOut(double power)`, `rxDisconnect()`, `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `readFromNBT(NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `mustHaveFloor()`, `mustHaveCeiling()`, `mustHaveWall()`, `mustHaveWallFrontInverse()`, `networkSerialize(DataOutputStream stream)`, `getWaila()`
- **`java/mods/eln/transparentnode/electricalantennarx/ElectricalAntennaRxRender.java`** — классы: `ElectricalAntennaRxRender`
  - Функции: `draw()`, `networkUnserialize(DataInputStream stream)`, `getCableRenderSide(Direction side, LRDU lrdu)`, `notifyNeighborSpawn()`
- **`java/mods/eln/transparentnode/electricalantennarx/ElectricalAntennaRxSlowProcess.java`** — классы: `ElectricalAntennaRxSlowProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/transparentnode/electricalantennatx/ElectricalAntennaTxDescriptor.java`** — классы: `ElectricalAntennaTxDescriptor`
  - Функции: `setParent(Item item, int damage)`, `getFrontType()`, `mustHaveWallFrontInverse()`, `mustHaveFloor()`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw()`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/transparentnode/electricalantennatx/ElectricalAntennaTxElectricalProcess.java`** — классы: `ElectricalAntennaTxElectricalProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/transparentnode/electricalantennatx/ElectricalAntennaTxElement.java`** — классы: `ElectricalAntennaTxElement`
  - Функции: `txDisconnect()`, `getRxElement()`, `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `calculatePowerInRp()`, `initialize()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `readFromNBT(NBTTagCompound nbt)`, `writeToNBT(NBTTagCompound nbt)`, `onBreakElement()`, `mustHaveFloor()`, `mustHaveCeiling()`, `mustHaveWall()`, `mustHaveWallFrontInverse()`, `networkSerialize(DataOutputStream stream)`, `getWaila()`
- **`java/mods/eln/transparentnode/electricalantennatx/ElectricalAntennaTxRender.java`** — классы: `ElectricalAntennaTxRender`
  - Функции: `draw()`, `networkUnserialize(DataInputStream stream)`, `getCableRenderSide(Direction side, LRDU lrdu)`, `notifyNeighborSpawn()`
- **`java/mods/eln/transparentnode/electricalantennatx/ElectricalAntennaTxSlowProcess.java`** — классы: `ElectricalAntennaTxSlowProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/transparentnode/electricalfurnace/ElectricalFurnaceContainer.java`** — классы: `ElectricalFurnaceContainer`
  - Функции: `getNode()`, `getRefreshRateDivider()`
- **`java/mods/eln/transparentnode/electricalfurnace/ElectricalFurnaceDescriptor.java`** — классы: `ElectricalFurnaceDescriptor`
  - Функции: `applyTo(ThermalLoad load)`, `refreshTo(ThermalLoad load, double conductionFactor)`, `setParent(Item item, int damage)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/transparentnode/electricalfurnace/ElectricalFurnaceElement.java`** — классы: `ElectricalFurnaceElement`
  - Функции: `getInventory()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `inventoryChange(IInventory inventory)`, `setPhysicalValue()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `networkSerialize(java.io.DataOutputStream stream)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `setPowerOn(boolean value)`, `getWaila()`
- **`java/mods/eln/transparentnode/electricalfurnace/ElectricalFurnaceGuiDraw.java`** — классы: `ElectricalFurnaceGuiDraw`
  - Функции: `initGui()`, `syncVumeter()`, `preDraw(float f, int x, int y)`, `guiObjectEvent(IGuiObject object)`, `postDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/transparentnode/electricalfurnace/ElectricalFurnaceInventory.java`** — классы: `ElectricalFurnaceInventory`
  - Функции: `canInsertItem(int var1, ItemStack var2, int side)`, `canExtractItem(int var1, ItemStack var2, int side)`
- **`java/mods/eln/transparentnode/electricalfurnace/ElectricalFurnaceProcess.java`** — классы: `ElectricalFurnaceProcess`
  - Функции: `process(double time)`, `getPower()`, `smeltInit()`, `smeltCan()`, `getSmeltResult()`, `smeltItem()`, `processState()`, `processStatePerSecond()`
- **`java/mods/eln/transparentnode/electricalfurnace/ElectricalFurnaceRender.java`** — классы: `ElectricalFurnaceRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `networkUnserialize(DataInputStream stream)`, `clientSetPowerOn(boolean value)`, `clientSetTemperatureTarget(float value)`, `getPowerOn()`
- **`java/mods/eln/transparentnode/electricalmachine/CompressorDescriptor.java`** — классы: `CompressorDescriptor`, `CompressorDescriptorHandle`
  - Функции: `newDrawHandle()`, `volumeForRunningSound(float processState, float powerFactor)`, `refresh(float deltaT, ElectricalMachineRender render, Object handleO, EntityItem inEntity, EntityItem outEntity, float powerFactor, float processState)`, `powerLrdu(Direction side, Direction front)`
- **`java/mods/eln/transparentnode/electricalmachine/ElectricalMachineContainer.java`** — классы: `ElectricalMachineContainer`
  - Функции: `getSlot(IInventory inventory, ElectricalMachineDescriptor descriptor)`, `getNode()`, `getRefreshRateDivider()`
- **`java/mods/eln/transparentnode/electricalmachine/ElectricalMachineDescriptor.java`** — классы: `ElectricalMachineDescriptor`
  - Функции: `setRunningSound(String runningSound)`, `setEndSound(SoundCommand endSound)`, `volumeForRunningSound(float processState, float powerFactor)`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `applyTo(ElectricalLoad load)`, `applyTo(Resistor resistor)`, `applyTo(ElectricalStackMachineProcess machine)`, `applyTo(ThermalLoad load)`, `newDrawHandle()`, `powerLrdu(Direction side, Direction front)`, `drawCable()`, `getPowerCableRender()`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getDefaultHandle()`, `top(int y, GuiVerticalExtender extender, ItemStack stack)`, `bottom(int y, GuiVerticalExtender extender, ItemStack stack)`
- **`java/mods/eln/transparentnode/electricalmachine/ElectricalMachineElement.java`** — классы: `ElectricalMachineElement`
  - Функции: `getInventory()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `inventoryChange(IInventory inventory)`, `setPhysicalValue()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `networkSerialize(java.io.DataOutputStream stream)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `done(ElectricalStackMachineProcess who)`, `getWaila()`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/transparentnode/electricalmachine/ElectricalMachineGuiDraw.java`** — классы: `ElectricalMachineGuiDraw`
  - Функции: `initGui()`, `newHelper()`, `postDraw(float f, int x, int y)`
- **`java/mods/eln/transparentnode/electricalmachine/ElectricalMachineInventory.java`** — классы: `ElectricalMachineInventory`
  - Функции: `getDescriptor()`, `canInsertItem(int var1, ItemStack var2, int side)`, `canExtractItem(int var1, ItemStack var2, int side)`
- **`java/mods/eln/transparentnode/electricalmachine/ElectricalMachineRender.java`** — классы: `ElectricalMachineRender`
  - Функции: `getPitch()`, `getVolume()`, `draw()`, `refresh(float deltaT)`, `cameraDrawOptimisation()`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `networkUnserialize(DataInputStream stream)`, `notifyNeighborSpawn()`
- **`java/mods/eln/transparentnode/electricalmachine/ElectricalMachineSlowProcess.java`** — классы: `ElectricalMachineSlowProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/transparentnode/electricalmachine/MaceratorDescriptor.java`** — классы: `MaceratorDescriptor`, `MaceratorDescriptorHandle`
  - Функции: `newDrawHandle()`, `powerLrdu(Direction side, Direction front)`
- **`java/mods/eln/transparentnode/electricalmachine/MagnetizerDescriptor.java`** — классы: `MagnetizerDescriptor`, `MaceratorDescriptorHandle`
  - Функции: `newDrawHandle()`, `draw(ElectricalMachineRender render, Object handleO, EntityItem inEntity, EntityItem outEntity, float powerFactor, float processState)`, `refresh(float deltaT, ElectricalMachineRender render, Object handleO, EntityItem inEntity, EntityItem outEntity, float powerFactor, float processState)`, `drawCable()`, `getPowerCableRender()`
- **`java/mods/eln/transparentnode/electricalmachine/OldArcFurnaceDescriptor.java`** — классы: `OldArcFurnaceDescriptor`, `ArcFurnaceDescriptorHandle`
  - Функции: `newDrawHandle()`, `volumeForRunningSound(float processState, float powerFactor)`, `refresh(float deltaT, ElectricalMachineRender render, Object handleO, EntityItem inEntity, EntityItem outEntity, float powerFactor, float processState)`, `powerLrdu(Direction side, Direction front)`
- **`java/mods/eln/transparentnode/electricalmachine/PlateMachineDescriptor.java`** — классы: `PlateMachineDescriptor`, `PlateMachineDescriptorHandle`
  - Функции: `newDrawHandle()`, `draw(ElectricalMachineRender render, Object handleO, EntityItem inEntity, EntityItem outEntity, float powerFactor, float processState)`, `refresh(float deltaT, ElectricalMachineRender render, Object handleO, EntityItem inEntity, EntityItem outEntity, float powerFactor, float processState)`, `powerLrdu(Direction side, Direction front)`
- **`java/mods/eln/transparentnode/heatfurnace/HeatFurnaceContainer.java`** — классы: `HeatFurnaceContainer`
  - Функции: `filters()`, `getNode()`, `getRefreshRateDivider()`
- **`java/mods/eln/transparentnode/heatfurnace/HeatFurnaceDescriptor.java`** — классы: `HeatFurnaceDescriptor`
  - Функции: `setParent(Item item, int damage)`, `applyTo(ThermalLoad load)`, `applyTo(FurnaceProcess process)`, `draw(float tiroirFactor)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/transparentnode/heatfurnace/HeatFurnaceElement.java`** — классы: `HeatFurnaceElement`
  - Функции: `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `networkSerialize(DataOutputStream stream)`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `getInventory()`, `getControlExternal()`, `setControlExternal(boolean value)`, `getTakeFuel()`, `setTakeFuel(boolean value)`, `inventoryChange(IInventory inventory)`, `computeInventory()`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `getWaila()`
- **`java/mods/eln/transparentnode/heatfurnace/HeatFurnaceGuiDraw.java`** — классы: `HeatFurnaceGuiDraw`
  - Функции: `initGui()`, `syncVumeterGain()`, `syncVumeterHeat()`, `preDraw(float f, int x, int y)`, `guiObjectEvent(IGuiObject object)`, `postDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/transparentnode/heatfurnace/HeatFurnaceInventory.java`** — классы: `HeatFurnaceInventory`
  - Функции: `canInsertItem(int var1, ItemStack var2, int var3)`, `canExtractItem(int var1, ItemStack var2, int var3)`
- **`java/mods/eln/transparentnode/heatfurnace/HeatFurnaceInventoryProcess.java`** — классы: `HeatFurnaceInventoryProcess`
  - Функции: `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/transparentnode/heatfurnace/HeatFurnaceRender.java`** — классы: `HeatFurnaceRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `networkUnserialize(DataInputStream stream)`, `clientToogleControl()`, `clientToogleTakeFuel()`, `clientSetGain(float value)`, `clientSetTemperatureTarget(float value)`, `cameraDrawOptimisation()`
- **`java/mods/eln/transparentnode/heatfurnace/HeatFurnaceThermalProcess.java`** — классы: `HeatFurnaceThermalProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/transparentnode/powercapacitor/PowerCapacitorContainer.java`** — классы: `PowerCapacitorContainer`
- **`java/mods/eln/transparentnode/powercapacitor/PowerCapacitorDescriptor.java`** — классы: `PowerCapacitorDescriptor`
  - Функции: `getCValue(int cableCount, double nominalDielVoltage)`, `getCValue(IInventory inventory)`, `getUNominalValue(IInventory inventory)`, `setParent(net.minecraft.item.Item item, int damage)`, `draw()`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`
- **`java/mods/eln/transparentnode/powercapacitor/PowerCapacitorElement.java`** — классы: `PowerCapacitorElement`, `PunkProcess`
  - Функции: `process(double time)`, `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `inventoryChange(IInventory inventory)`, `setupPhysical()`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `networkSerialize(java.io.DataOutputStream stream)`, `getInventory()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/transparentnode/powercapacitor/PowerCapacitorGui.java`** — классы: `PowerCapacitorGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/transparentnode/powercapacitor/PowerCapacitorRender.java`** — классы: `PowerCapacitorRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `networkUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/transparentnode/powerinductor/PowerInductorContainer.java`** — классы: `PowerInductorContainer`
- **`java/mods/eln/transparentnode/powerinductor/PowerInductorDescriptor.java`** — классы: `PowerInductorDescriptor`
  - Функции: `getlValue(int cableCount)`, `getlValue(IInventory inventory)`, `getRsValue(IInventory inventory)`, `setParent(net.minecraft.item.Item item, int damage)`, `draw()`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`
- **`java/mods/eln/transparentnode/powerinductor/PowerInductorElement.java`** — классы: `PowerInductorElement`
  - Функции: `getElectricalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(@NotNull Direction side, @NotNull LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `inventoryChange(IInventory inventory)`, `setupPhysical()`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `networkSerialize(java.io.DataOutputStream stream)`, `getInventory()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/transparentnode/powerinductor/PowerInductorGui.java`** — классы: `PowerInductorGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/transparentnode/powerinductor/PowerInductorRender.java`** — классы: `PowerInductorRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `networkUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/transparentnode/solarpanel/SolarPanelContainer.java`** — классы: `SolarPanelContainer`
  - Функции: `getNode()`, `getRefreshRateDivider()`
- **`java/mods/eln/transparentnode/solarpanel/SolarPanelDescriptor.java`** — классы: `SolarPanelDescriptor`
  - Функции: `setParent(net.minecraft.item.Item item, int damage)`, `applyTo(ElectricalLoad load)`, `alphaTrunk(double alpha)`, `getFrontFromPlace(Direction side, EntityLivingBase entityLiving)`, `draw(float alpha, Direction front)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `addCollisionBoxesToList(AxisAlignedBB par5AxisAlignedBB, List list, World world, int x, int y, int z)`
- **`java/mods/eln/transparentnode/solarpanel/SolarPanelElement.java`** — классы: `SolarPanelElement`
  - Функции: `connectJob()`, `disconnectJob()`, `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `onBreakElement()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `networkSerialize(java.io.DataOutputStream stream)`, `getInventory()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `getWaila()`
- **`java/mods/eln/transparentnode/solarpanel/SolarPanelRender.java`** — классы: `SolarPanelRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `getCableRenderSide(@NotNull Direction side, @NotNull LRDU lrdu)`, `networkUnserialize(DataInputStream stream)`, `clientSetPannelAlpha(float value)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `cameraDrawOptimisation()`
- **`java/mods/eln/transparentnode/solarpanel/SolarPannelGuiDraw.java`** — классы: `SolarPannelGuiDraw`
  - Функции: `initGui()`, `syncVumeter()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/transparentnode/solarpanel/SolarPannelSlowProcess.java`** — классы: `SolarPannelSlowProcess`
  - Функции: `process(double time)`, `getSolarLight()`, `getSolarAlpha(World world)`, `getSolarAlpha()`
- **`java/mods/eln/transparentnode/teleporter/ITeleporter.java`** — классы: `ITeleporter`
  - Функции: `getTeleportCoordonate()`, `getName()`, `reservate()`, `reservateRefresh(boolean doorState, float processRatio)`
- **`java/mods/eln/transparentnode/teleporter/TeleporterDescriptor.java`** — классы: `TeleporterDescriptor`
  - Функции: `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List<String> list, boolean par4)`, `getBB(Coordinate c, Direction front)`, `getTeleportCoordonate(Direction front, Coordinate c)`, `setParent(Item item, int damage)`, `draw()`, `getPowerCoordonate(World w)`, `getSpawnDeltaX()`, `setChargeSound(String sound, float volume)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`
- **`java/mods/eln/transparentnode/teleporter/TeleporterElement.java`** — классы: `TeleporterElement`, `TeleporterSlowProcess`
  - Функции: `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `hasGui()`, `initialize()`, `onBreakElement()`, `unload()`, `unregister()`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `setState(byte state)`, `reservate()`, `reservateRefresh(boolean doorState, float processRatio)`, `process(double time)`, `getTargetCount(String str)`, `getTarget(String str)`, `networkSerialize(DataOutputStream stream)`, `getTeleportCoordonate()`, `getName()`, `getWaila()`
- **`java/mods/eln/transparentnode/teleporter/TeleporterGui.java`** — классы: `TeleporterGui`
  - Функции: `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `newHelper()`
- **`java/mods/eln/transparentnode/teleporter/TeleporterPowerNode.java`** — классы: `TeleporterPowerNode`
  - Функции: `getSideConnectionMask(Direction directionA, LRDU lrduA)`, `getThermalLoad(Direction directionA, LRDU lrduA, int mask)`, `getElectricalLoad(Direction directionB, LRDU lrduB, int mask)`, `initializeFromNBT()`, `setElement(TeleporterElement e)`
- **`java/mods/eln/transparentnode/teleporter/TeleporterRender.java`** — классы: `TeleporterRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `networkUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `serverPacketUnserialize(DataInputStream stream)`, `cameraDrawOptimisation()`
- **`java/mods/eln/transparentnode/thermaldissipatoractive/ThermalDissipatorActiveDescriptor.java`** — классы: `ThermalDissipatorActiveDescriptor`
  - Функции: `applyTo(ThermalLoad load)`, `setParent(net.minecraft.item.Item item, int damage)`, `applyTo(ElectricalLoad load, Resistor r)`, `draw(float alpha)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`
- **`java/mods/eln/transparentnode/thermaldissipatoractive/ThermalDissipatorActiveElement.java`** — классы: `ThermalDissipatorActiveElement`
  - Функции: `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `networkSerialize(DataOutputStream stream)`, `getWaila()`
- **`java/mods/eln/transparentnode/thermaldissipatoractive/ThermalDissipatorActiveRender.java`** — классы: `ThermalDissipatorActiveRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `networkUnserialize(DataInputStream stream)`
- **`java/mods/eln/transparentnode/thermaldissipatoractive/ThermalDissipatorActiveSlowProcess.java`** — классы: `ThermalDissipatorActiveSlowProcess`
  - Функции: `process(double time)`
- **`java/mods/eln/transparentnode/thermaldissipatorpassive/ThermalDissipatorPassiveDescriptor.java`** — классы: `ThermalDissipatorPassiveDescriptor`
  - Функции: `applyTo(ThermalLoad load)`, `setParent(net.minecraft.item.Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `draw()`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`
- **`java/mods/eln/transparentnode/thermaldissipatorpassive/ThermalDissipatorPassiveElement.java`** — классы: `ThermalDissipatorPassiveElement`
  - Функции: `getElectricalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(@NotNull Direction side, @NotNull LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `getWaila()`
- **`java/mods/eln/transparentnode/thermaldissipatorpassive/ThermalDissipatorPassiveRender.java`** — классы: `ThermalDissipatorPassiveRender`
  - Функции: `draw()`
- **`java/mods/eln/transparentnode/turbine/TurbineDescriptor.java`** — классы: `TurbineDescriptor`
  - Функции: `applyTo(ThermalLoad load)`, `setParent(Item item, int damage)`, `applyTo(ElectricalLoad load)`, `draw()`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`
- **`java/mods/eln/transparentnode/turbine/TurbineElectricalProcess.java`** — классы: `TurbineElectricalProcess`
  - Функции: `process(double time)`, `rootSystemPreStepProcess()`
- **`java/mods/eln/transparentnode/turbine/TurbineElement.java`** — классы: `TurbineElement`
  - Функции: `connectJob()`, `disconnectJob()`, `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `getLightOpacity()`, `networkSerialize(DataOutputStream stream)`, `getWaila()`
- **`java/mods/eln/transparentnode/turbine/TurbineRender.java`** — классы: `TurbineRender`
  - Функции: `getVolume()`, `getPitch()`, `draw()`, `getCableRenderSide(@NotNull Direction side, @NotNull LRDU lrdu)`, `networkUnserialize(DataInputStream stream)`, `refresh(float deltaT)`
- **`java/mods/eln/transparentnode/turbine/TurbineThermalProcess.java`** — классы: `TurbineThermalProcess`
  - Функции: `getEfficiency()`, `process(double time)`
- **`java/mods/eln/transparentnode/turret/TurretContainer.java`** — классы: `TurretContainer`
- **`java/mods/eln/transparentnode/turret/TurretDescriptor.java`** — классы: `TurretDescriptor`, `Properties`
  - Функции: `getProperties()`, `setParent(Item item, int damage)`, `addInformation(ItemStack itemStack, EntityPlayer entityPlayer, List list, boolean par4)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `shouldUseRenderHelper(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `shouldUseRenderHelperEln(ItemRenderType type, ItemStack item, ItemRendererHelper helper)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `draw(TurretRender render)`
- **`java/mods/eln/transparentnode/turret/TurretElement.java`** — классы: `TurretElement`
  - Функции: `getDescriptor()`, `getTurretAngle()`, `setTurretAngle(float angle)`, `getGunPosition()`, `setGunPosition(float position)`, `setGunElevation(float elevation)`, `setSeekMode(boolean seekModeEnabled)`, `shoot()`, `isTargetReached()`, `setEnabled(boolean armed)`, `isEnabled()`, `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `networkSerialize(DataOutputStream stream)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `hasGui()`, `getInventory()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `inventoryChange(IInventory inventory)`, `getWaila()`, `readConfigTool(NBTTagCompound compound, EntityPlayer invoker)`, `writeConfigTool(NBTTagCompound compound, EntityPlayer invoker)`
- **`java/mods/eln/transparentnode/turret/TurretGui.java`** — классы: `TurretGui`
  - Функции: `initGui()`, `preDraw(float f, int x, int y)`, `newHelper()`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/transparentnode/turret/TurretMechanicsSimulation.java`** — классы: `TurretMechanicsSimulation`
  - Функции: `getTurretAngle()`, `getTurretTargetAngle()`, `setTurretAngle(float angle)`, `getGunPosition()`, `getGunTargetPosition()`, `setGunPosition(float position)`, `getGunElevation()`, `getGunTargetElevation()`, `setGunElevation(float elevation)`, `inSeekMode()`, `setSeekMode(boolean seekModeEnabled)`, `isTargetReached()`, `isShooting()`, `shoot()`, `isEnabled()`, `setEnabled(boolean enabled)`, `process(double time)`
- **`java/mods/eln/transparentnode/turret/TurretRender.java`** — классы: `TurretRender`
  - Функции: `getTurretAngle()`, `getGunPosition()`, `getGunElevation()`, `isShooting()`, `isEnabled()`, `clientToggleFilterMeaning()`, `clientSetChargePower(float power)`, `draw()`, `refresh(float deltaT)`, `networkUnserialize(DataInputStream stream)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`
- **`java/mods/eln/transparentnode/turret/TurretSlowProcess.java`** — классы: `TurretSlowProcess`, `IdleState`, `ActiveState`, `DamageState`, `WaitState`, `SeekingState`, `AimingState`, `ShootState`
  - Функции: `enter()`, `state(double time)`, `leave()`, `enter()`, `state(double time)`, `leave()`, `enter()`, `state(double time)`, `leave()`, `enter()`, `state(double time)`, `leave()`, `enter()`, `state(double time)`, `leave()`, `enter()`, `state(double time)`, `leave()`, `enter()`, `state(double time)`, `leave()`, `process(double time)`
- **`java/mods/eln/transparentnode/waterturbine/WaterTurbineContainer.java`** — классы: `WaterTurbineContainer`
  - Функции: `getNode()`, `getRefreshRateDivider()`
- **`java/mods/eln/transparentnode/waterturbine/WaterTurbineDescriptor.java`** — классы: `WaterTurbineDescriptor`
  - Функции: `setParent(net.minecraft.item.Item item, int damage)`, `draw(float alpha)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`, `getWaterCoordonate(World w)`, `checkCanPlace(Coordinate coord, Direction front)`, `checkCanPlaceWater(Coordinate coord, Direction front)`
- **`java/mods/eln/transparentnode/waterturbine/WaterTurbineElement.java`** — классы: `WaterTurbineElement`
  - Функции: `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `setPhysicalValue()`, `getInventory()`, `hasGui()`, `newContainer(@NotNull Direction side, @NotNull EntityPlayer player)`, `networkSerialize(DataOutputStream stream)`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `getWaila()`
- **`java/mods/eln/transparentnode/waterturbine/WaterTurbineGuiDraw.java`** — классы: `WaterTurbineGuiDraw`
  - Функции: `initGui()`, `newHelper()`
- **`java/mods/eln/transparentnode/waterturbine/WaterTurbineRender.java`** — классы: `WaterTurbineRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `newGuiDraw(@NotNull Direction side, @NotNull EntityPlayer player)`, `cameraDrawOptimisation()`, `networkUnserialize(DataInputStream stream)`
- **`java/mods/eln/transparentnode/waterturbine/WaterTurbineSlowProcess.java`** — классы: `WaterTurbineSlowProcess`
  - Функции: `process(double time)`, `getWaterFactor()`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`java/mods/eln/transparentnode/windturbine/WindTurbineDescriptor.java`** — классы: `WindTurbineDescriptor`
  - Функции: `setParent(net.minecraft.item.Item item, int damage)`, `setGhostGroup(GhostGroup ghostGroup)`, `draw(float alpha, boolean haloState)`, `handleRenderType(ItemStack item, ItemRenderType type)`, `renderItem(ItemRenderType type, ItemStack item, Object... data)`
- **`java/mods/eln/transparentnode/windturbine/WindTurbineElement.java`** — классы: `WindTurbineElement`
  - Функции: `getElectricalLoad(Direction side, LRDU lrdu)`, `getThermalLoad(@NotNull Direction side, @NotNull LRDU lrdu)`, `getConnectionMask(Direction side, LRDU lrdu)`, `multiMeterString(@NotNull Direction side)`, `thermoMeterString(@NotNull Direction side)`, `initialize()`, `setPhysicalValue()`, `onBlockActivated(EntityPlayer player, Direction side, float vx, float vy, float vz)`, `networkSerialize(DataOutputStream stream)`, `writeToNBT(NBTTagCompound nbt)`, `readFromNBT(NBTTagCompound nbt)`, `getWaila()`
- **`java/mods/eln/transparentnode/windturbine/WindTurbineRender.java`** — классы: `WindTurbineRender`
  - Функции: `draw()`, `refresh(float deltaT)`, `cameraDrawOptimisation()`, `networkUnserialize(DataInputStream stream)`
- **`java/mods/eln/transparentnode/windturbine/WindTurbineSlowProcess.java`** — классы: `WindTurbineSlowProcess`
  - Функции: `getWind()`, `setWind(double wind)`, `process(double time)`, `readFromNBT(NBTTagCompound nbt, String str)`, `writeToNBT(NBTTagCompound nbt, String str)`
- **`kotlin/mods/eln/transparentnode/ArcFurnace.kt`** — классы: `ArcFurnaceDescriptor`, `ArcFurnaceElement`, `ArcFurnaceRender`, `ArcFurnaceContainer`, `ArcFurnaceGui`
  - Функции: `draw(front: Direction)`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `shouldUseRenderHelperEln(type: IItemRenderer.ItemRenderType?, item: ItemStack?, helper: IItemRenderer.ItemRendererHelper?)`, `multiMeterString(side: Direction)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `initialize()`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `draw()`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `newHelper()`
- **`kotlin/mods/eln/transparentnode/DcDc.kt`** — классы: `DcDcDescriptor`, `DcDcElement`, `DcDcProcess`, `DcDcRender`, `DcDcGui`, `DcDcContainer`
  - Функции: `setParent(item: Item, damage: Int)`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `addRealismContext(list: MutableList<String>?)`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `draw(core: Obj3D.Obj3DPart?, priCableNbr: Int, secCableNbr: Int, hasCasing: Boolean, doorOpen: Float)`, `disconnectJob()`, `connectJob()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `initialize()`, `computeInventory()`, `inventoryChange(inventory: IInventory?)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `getLightOpacity()`, `onGroundedChangedByClient()`, `networkSerialize(stream: DataOutputStream)`, `getWaila()`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `process(time: Double)`, `getVolume()`, `draw()`, `networkUnserialize(stream: DataInputStream)`, `getCableRenderSide(side: Direction, lrdu: LRDU)`, `notifyNeighborSpawn()`, `refresh(deltaT: Float)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `newHelper()`
- **`kotlin/mods/eln/transparentnode/Fabricator.kt`** — классы: `FabricatorDescriptor`, `FabricatorElement`, `class`, `class`, `FabricatorProcess`, `FabricatorRender`, `FabricatorGui`, `class`, `FabricatorContainer`, `FabricatorInventory`
  - Функции: `draw(isRunning: Boolean = false)`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>?, par4: Boolean)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `getWaila()`, `initialize()`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `process(time: Double)`, `draw()`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `networkUnserialize(stream: DataInputStream)`, `newHelper()`, `initGui()`, `postDraw(f: Float, x: Int, y: Int)`, `guiObjectEvent(obj: IGuiObject?)`, `getSlot(inventory: IInventory, @Suppress("UNUSED_PARAMETER")`, `getAccessibleSlotsFromSide(side: Int)`, `canInsertItem(slot: Int, stack: ItemStack?, side: Int)`, `canExtractItem(slot: Int, stack: ItemStack?, side: Int)`
- **`kotlin/mods/eln/transparentnode/Floodlight.kt`** — классы: `BasicFloodlightDescriptor`, `BasicFloodlightElement`, `BasicFloodlightRender`, `MotorizedFloodlightDescriptor`, `MotorizedFloodlightElement`, `MotorizedFloodlightRender`
  - Функции: `draw(front: Direction, x: Double, y: Double)`, `thermoMeterString(side: Direction)`, `multiMeterString(side: Direction)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `initialize()`, `draw()`, `refresh(deltaT: Float)`, `draw(front: Direction, x: Double, y: Double)`, `thermoMeterString(side: Direction)`, `multiMeterString(side: Direction)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `initialize()`, `draw()`, `refresh(deltaT: Float)`
- **`kotlin/mods/eln/transparentnode/FuelGenerator.kt`** — классы: `FuelGeneratorDescriptor`, `FuelGeneratorElement`, `FuelGeneratorRender`, `FuelGeneratorSlowProcess`
  - Функции: `EfficiencyFactorVsLoadFactor(loadFactor: Double)`, `setParent(item: net.minecraft.item.Item, damage: Int)`, `draw(on: Boolean = false)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `initialize()`, `networkSerialize(stream: DataOutputStream)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `readFromNBT(nbt: NBTTagCompound)`, `writeToNBT(nbt: NBTTagCompound)`, `getWaila()`, `getVolume()`, `getPitch()`, `draw()`, `cameraDrawOptimisation()`, `networkUnserialize(stream: DataInputStream)`, `refresh(deltaT: Float)`, `process(time: Double)`
- **`kotlin/mods/eln/transparentnode/FuelHeatFurnace.kt`** — классы: `FuelHeatFurnaceDescriptor`, `FuelHeatFurnaceElement`, `FuelHeatFurnaceRender`, `FuelHeatFurnaceContainer`, `FuelHeatFurnaceGui`
  - Функции: `setParent(item: Item, damage: Int)`, `draw(installedBurner: Int? = null, on: Boolean = false, heating: Boolean = false)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `process(time: Double)`, `getHit()`, `setCmd(cmd: Double)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `getFluidHandler()`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `initialize()`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `networkSerialize(stream: DataOutputStream)`, `networkUnserialize(stream: DataInputStream)`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `hasGui()`, `getWaila()`, `inventoryChange(inventory: IInventory?)`, `newContainer(side: Direction, player: EntityPlayer)`, `getPitch()`, `getVolume()`, `draw()`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `networkUnserialize(stream: DataInputStream)`, `initGui()`, `preDraw(f: Float, x: Int, y: Int)`, `guiObjectEvent(sender: IGuiObject?)`, `newHelper()`
- **`kotlin/mods/eln/transparentnode/LargeRheostat.kt`** — классы: `LargeRheostatDescriptor`, `LargeRheostatElement`, `LargeRheostatRender`, `LargeRheostatGUI`
  - Функции: `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>?, par4: Boolean)`, `addRealismContext(list: MutableList<String>?)`, `getRsValue(inventory: IInventory)`, `draw(position: Float = 0f)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `process(time: Double)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `setupPhysical()`, `inventoryChange(inventory: IInventory?)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `initialize()`, `networkSerialize(stream: DataOutputStream)`, `hasGui()`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `newContainer(side: Direction, player: EntityPlayer)`, `getWaila()`, `draw()`, `refresh(deltaT: Float)`, `networkUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `postDraw(f: Float, x: Int, y: Int)`, `newHelper()`
- **`kotlin/mods/eln/transparentnode/LegacyDcDc.kt`** — классы: `LegacyDcDcDescriptor`, `LegacyDcDcElement`, `LegacyDcDcProcess`, `LegacyDcDcRender`, `LegacyDcDcGui`, `LegacyDcDcContainer`
  - Функции: `setParent(item: Item, damage: Int)`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `draw(core: Obj3D.Obj3DPart?, priCableNbr: Int, secCableNbr: Int, hasCasing: Boolean, doorOpen: Float)`, `disconnectJob()`, `connectJob()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `initialize()`, `computeInventory()`, `inventoryChange(inventory: IInventory?)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `getLightOpacity()`, `onGroundedChangedByClient()`, `networkSerialize(stream: DataOutputStream)`, `getWaila()`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `process(time: Double)`, `getVolume()`, `draw()`, `networkUnserialize(stream: DataInputStream)`, `getCableRenderSide(side: Direction, lrdu: LRDU)`, `notifyNeighborSpawn()`, `refresh(deltaT: Float)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `newHelper()`
- **`kotlin/mods/eln/transparentnode/NixieTube.kt`** — классы: `NixieTubeDescriptor`, `NixieTubeElement`, `NixieTubeRender`
  - Функции: `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>?, par4: Boolean)`, `addRealismContext(list: MutableList<String>?)`, `draw(_digit: Int, blank: Boolean, _dots: Int)`, `getFrontFromPlace(side: Direction, entityLiving: EntityLivingBase?)`, `process(time: Double)`, `initialize()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `networkSerialize(stream: DataOutputStream)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `thermoMeterString(side: Direction)`, `multiMeterString(side: Direction)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `getWaila()`, `draw()`, `networkUnserialize(stream: DataInputStream)`, `getCableRenderSide(side: Direction, lrdu: LRDU)`
- **`kotlin/mods/eln/transparentnode/StreetLightWall.kt`** — классы: `StreetLightWallDescriptor`, `StreetLightWallElement`, `StreetLightWallElementProcess`, `StreetLightWallRender`
  - Функции: `draw(front: Direction, powered: Boolean)`, `thermoMeterString(side: Direction)`, `multiMeterString(side: Direction)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `initialize()`, `networkSerialize(stream: DataOutputStream)`, `findBestSupply(here: Coordinate, forceUpdate: Boolean = false)`, `process(time: Double)`, `networkUnserialize(stream: DataInputStream)`, `draw()`, `cameraDrawOptimisation()`
- **`kotlin/mods/eln/transparentnode/ThermalHeatExchanger.kt`** — классы: `ThermalHeatExchangerDescriptor`, `ThermalPairing`, `ThermalHeatExchangerElement`, `ThermalHeatExchangerRender`
  - Функции: `draw()`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `addInformation(itemStack: ItemStack?, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `mustHaveFloor()`, `mustHaveCeiling()`, `mustHaveWall()`, `mustHaveWallFrontInverse()`, `moveFluidProcess(outputFluid: Fluid, maxMbInputPerTick: Int, ratio: Double, minTemp: Double?, maxTemp: Double?)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `getWaila()`, `writeToNBT(nbt: NBTTagCompound)`, `readFromNBT(nbt: NBTTagCompound)`, `initialize()`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `getFluidHandler()`, `draw()`
- **`kotlin/mods/eln/transparentnode/VariableDcDc.kt`** — классы: `VariableDcDcDescriptor`, `VariableDcDcElement`, `VariableDcDcProcess`, `VariableDcDcRender`, `VariableDcDcGui`, `VariableDcDcContainer`
  - Функции: `setParent(item: Item, damage: Int)`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer, list: MutableList<String>, par4: Boolean)`, `addRealismContext(list: MutableList<String>?)`, `shouldUseRenderHelper(type: IItemRenderer.ItemRenderType, item: ItemStack, helper: IItemRenderer.ItemRendererHelper)`, `handleRenderType(item: ItemStack, type: IItemRenderer.ItemRenderType)`, `renderItem(type: IItemRenderer.ItemRenderType, item: ItemStack, vararg data: Any)`, `draw(core: Obj3D.Obj3DPart?, priCableNbr: Int, secCableNbr: Int, hasCasing: Boolean, doorOpen: Float)`, `disconnectJob()`, `connectJob()`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `initialize()`, `computeInventory()`, `inventoryChange(inventory: IInventory?)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui()`, `newContainer(side: Direction, player: EntityPlayer)`, `getLightOpacity()`, `onGroundedChangedByClient()`, `networkSerialize(stream: DataOutputStream)`, `getWaila()`, `readConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `writeConfigTool(compound: NBTTagCompound, invoker: EntityPlayer)`, `process(time: Double)`, `getVolume()`, `draw()`, `networkUnserialize(stream: DataInputStream)`, `getCableRenderSide(side: Direction, lrdu: LRDU)`, `notifyNeighborSpawn()`, `refresh(deltaT: Float)`, `newGuiDraw(side: Direction, player: EntityPlayer)`, `newHelper()`
- **`kotlin/mods/eln/transparentnode/battery/BatteryDescriptor.kt`** — классы: `BatteryDescriptor`
  - Функции: `draw(plus: Boolean, minus: Boolean)`, `setParent(item: Item, damage: Int)`, `applyTo(resistor: Resistor)`, `applyTo(battery: BatteryProcess)`, `applyTo(load: ElectricalLoad, @Suppress("UNUSED_PARAMETER")`, `applyTo(load: ThermalLoad)`, `applyTo(process: BatterySlowProcess)`, `getDefaultNBT()`, `addInformation(itemStack: ItemStack, entityPlayer: EntityPlayer?, list: MutableList<String>, par4: Boolean)`, `addRealismContext(list: MutableList<String>?)`, `getName(stack: ItemStack)`, `getChargeInTag(stack: ItemStack)`, `getLifeInTag(stack: ItemStack)`, `getEnergy(charge: Double, life: Double)`, `handleRenderType(item: ItemStack, type: ItemRenderType)`, `shouldUseRenderHelper(type: ItemRenderType, item: ItemStack, helper: ItemRendererHelper)`, `renderItem(type: ItemRenderType, item: ItemStack, vararg data: Any)`, `onEntityItemUpdate(entityItem: EntityItem)`, `setRenderSpec(renderSpec: String)`, `setCurrentDrop(currentDropVoltage: Double, currentDropFactor: Double)`
- **`kotlin/mods/eln/transparentnode/battery/BatteryElement.kt`** — классы: `BatteryElement`
  - Функции: `getElectricalLoad(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `multiMeterString(side: Direction)`, `thermoMeterString(side: Direction)`, `networkSerialize(stream: DataOutputStream)`, `initialize()`, `reconnect()`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `hasGui()`, `readItemStackNBT(nbt: NBTTagCompound?)`, `getItemStackNBT()`, `getWaila()`
- **`kotlin/mods/eln/transparentnode/battery/BatteryGuiDraw.kt`** — классы: `BatteryGuiDraw`
  - Функции: `initGui()`, `guiObjectEvent(`object`: IGuiObject)`, `preDraw(f: Float, x: Int, y: Int)`, `postDraw(f: Float, x: Int, y: Int)`, `newHelper()`
- **`kotlin/mods/eln/transparentnode/battery/BatteryRender.kt`** — классы: `BatteryRender`
  - Функции: `draw()`, `networkUnserialize(stream: DataInputStream)`, `newGuiDraw(side: Direction, player: EntityPlayer)`
- **`kotlin/mods/eln/transparentnode/festive/ChristmasTree.kt`** — классы: `ChristmasTreeDescriptor`, `ChristmasTreeRender`
  - Функции: `draw(front: Direction, delta: Int, powered: Boolean)`, `networkUnserialize(stream: DataInputStream)`, `draw()`, `refresh(deltaT: Float)`, `cameraDrawOptimisation()`
- **`kotlin/mods/eln/transparentnode/festive/FestiveElement.kt`** — классы: `FestiveElement`, `FestiveElementProcess`
  - Функции: `thermoMeterString(side: Direction)`, `multiMeterString(side: Direction)`, `getElectricalLoad(side: Direction, lrdu: LRDU)`, `onBlockActivated(player: EntityPlayer, side: Direction, vx: Float, vy: Float, vz: Float)`, `getConnectionMask(side: Direction, lrdu: LRDU)`, `getThermalLoad(side: Direction, lrdu: LRDU)`, `initialize()`, `networkSerialize(stream: DataOutputStream)`, `findBestSupply(here: Coordinate, forceUpdate: Boolean = false)`, `process(time: Double)`
- **`kotlin/mods/eln/transparentnode/festive/HolidayCandle.kt`** — классы: `HolidayCandleDescriptor`, `HolidayCandleRender`
  - Функции: `draw(front: Direction, powered: Boolean)`, `networkUnserialize(stream: DataInputStream)`, `draw()`
- **`kotlin/mods/eln/transparentnode/festive/StringLights.kt`** — классы: `StringLightsDescriptor`, `StringLightsRender`
  - Функции: `draw(front: Direction, powered: Boolean)`, `mustHaveWall()`, `mustHaveFloor()`, `addCollisionBoxesToList(par5AxisAlignedBB: AxisAlignedBB, list: MutableList<AxisAlignedBB>, world: World?, x: Int, y: Int, z: Int)`, `networkUnserialize(stream: DataInputStream)`, `draw()`

### Пакет `mods.eln.wiki` (8 файлов)
Внутриигровая энциклопедия/справка (WikiData, страницы описания предметов и блоков).

- **`java/mods/eln/wiki/Data.java`** — классы: `Data`
  - Функции: `add(String str, ItemStack stack)`, `addLight(ItemStack stack)`, `addMachine(ItemStack stack)`, `addWiring(ItemStack stack)`, `addThermal(ItemStack stack)`, `addEnergy(ItemStack stack)`, `addUtilities(ItemStack stack)`, `addSignal(ItemStack stack)`, `addOre(ItemStack stack)`, `addPortable(ItemStack stack)`, `addResource(ItemStack stack)`, `addUpgrade(ItemStack stack)`
- **`java/mods/eln/wiki/Default.java`** — классы: `Default`
  - Функции: `newHelper()`, `initGui()`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/wiki/GuiGroup.java`** — классы: `GuiGroup`
  - Функции: `add(IGuiObject o)`, `remove(IGuiObject o)`, `getxOffset()`, `getYOffset()`, `objectListCopy()`, `idraw(int x, int y, float f)`, `idraw2(int x, int y)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `translate(int x, int y)`, `guiObjectEvent(IGuiObject object)`, `getYMax()`
- **`java/mods/eln/wiki/GuiItemStack.java`** — классы: `GuiItemStack`
  - Функции: `idraw(int x, int y, float f)`, `idraw2(int x, int y)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `translate(int x, int y)`, `getYMax()`
- **`java/mods/eln/wiki/GuiVerticalExtender.java`** — классы: `GuiVerticalExtender`
  - Функции: `getSliderPosition()`, `setSliderPosition(float position)`, `refreshRange()`, `add(IGuiObject o)`, `remove(IGuiObject o)`, `getxOffset()`, `getYOffset()`, `objectListCopy()`, `idraw(int x, int y, float f)`, `idraw2(int x, int y)`, `ikeyTyped(char key, int code)`, `imouseClicked(int x, int y, int code)`, `imouseMove(int x, int y)`, `imouseMovedOrUp(int x, int y, int witch)`, `translate(int x, int y)`, `guiObjectEvent(IGuiObject object)`, `getYMax()`
- **`java/mods/eln/wiki/ItemDefault.java`** — классы: `ItemDefault`, `IPlugIn`
  - Функции: `top(int y, GuiVerticalExtender extender, ItemStack stack)`, `bottom(int y, GuiVerticalExtender extender, ItemStack stack)`, `initGui()`, `guiObjectEvent(IGuiObject object)`
- **`java/mods/eln/wiki/Root.java`** — классы: `Root`
  - Функции: `initGui()`, `addStackGroupe(List<ItemStack> list, String name, int y)`
- **`java/mods/eln/wiki/Search.java`** — классы: `Search`
  - Функции: `searchStack(String text)`, `initGui()`, `guiObjectEvent(IGuiObject object)`, `preDraw(float f, int x, int y)`, `postDraw(float f, int x, int y)`, `newHelper()`

