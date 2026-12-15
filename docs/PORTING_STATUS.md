# Статус портирования блоков (1.7.10 -> 1.20.1)

Документ отслеживает перенос блоков и устройств из оригинального мода **Electrical Age (`reference/eln-1.7.10`)** в порт для **Minecraft 1.20.1 (Forge)** (`src/main/java/mods/eln/`).

> **Актуально на:** 2026-12-14 (ветка `dev`).  
> **Зарегистрировано блоков в 1.20.1:** 34 (включая 6 рудных блоков, 1 технический мультиблок `solar_panel_ghost` и 2 тестовых MNA-блока `test_transformer`, `test_capacitor`).

---

## Легенда
- `[x]` — **Перенесён** (блок зарегистрирован и работает в 1.20.1).
- `[~]` — **Перенесён частично** (перенесены базовые варианты, но не все тиры/модификации из 1.7.10).
- `[ ]` — **Не перенесён** (ожидает портирования).

---

## 1. Кабели, шины и коммутация соединений

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[~]` | **Electrical Cable** (Signal, LV 50V, MV 200V, HV 800V, VHV, Creative) | `eln:copper_cable` | `blocks/CopperCableBlock.java` — сейчас один базовый медный кабель (Dynamic BakedModel); остальные уровни напряжения и сигнальный кабель не разделены |
| `[ ]` | **Signal Bus Cable** | — | Сигнальная шина (`sixnode/electricalcable`) |
| `[ ]` | **Current Cable** (Low, Medium, High) | — | Токоограничивающие кабели (`sixnode/currentcable`) |
| `[ ]` | **Thermal Cable** (Copper Thermal Cable) | — | Теплопроводный кабель (`sixnode/thermalcable`) |
| `[ ]` | **Ground Cable** | — | Заземление (`sixnode/groundcable`) |
| `[ ]` | **Hub** | — | Распределительный хаб (`sixnode/hub`) |
| `[ ]` | **Power Socket** (Type J, Type E) | — | Розетки (`sixnode/powersocket`) |
| `[ ]` | **Conduit** | — | Кабель-канал (`sixnode` / `simplenode`) |

---

## 2. Источники энергии и генераторы

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **50V Fuel Generator** | `eln:fuel_generator_50v` | `blocks/FuelGeneratorBlock.java` + GUI + звук |
| `[x]` | **200V Fuel Generator** | `eln:fuel_generator_200v` | `blocks/FuelGeneratorBlock.java` + GUI + звук |
| `[x]` | **Small Solar Panel** | `eln:solar_panel_small` | `solar/SolarPanelBlock.java` |
| `[x]` | **Small Rotating Solar Panel** | `eln:solar_panel_small_rotating` | `solar/SolarPanelBlock.java` (слежение за солнцем) |
| `[x]` | **2x3 Solar Panel** | `eln:solar_panel_2x3` | `solar/SolarPanelBlock.java` + `eln:solar_panel_ghost` |
| `[x]` | **2x3 Rotating Solar Panel** | `eln:solar_panel_2x3_rotating` | `solar/SolarPanelBlock.java` + `eln:solar_panel_ghost` |
| `[x]` | **Generator** (механическое динамо 200V) | `eln:mechanical_generator` | `mechanical/MechanicalGeneratorBlock.java` |
| `[x]` | **DC Generator** *(базовый источник 1.20.1)* | `eln:dc_generator` | `blocks/DcGeneratorBlock.java` + GUI |
| `[ ]` | **Turbine** (50V, 200V, Steam, Gas) | — | `transparentnode/turbine` |
| `[ ]` | **Large Steam Turbine / Large Gas Turbine / Large Generator** | — | Крупные мультиблочные турбины и генератор |
| `[ ]` | **Wind Turbine / Large Wind Turbine** | — | Ветрогенераторы (`transparentnode/windturbine`) |
| `[ ]` | **Water Turbine** | — | Гидротурбина (`transparentnode/waterturbine`) |
| `[ ]` | **Electrical Source / Signal Source / Current Source** | — | Творческие источники (`sixnode/electricalsource`) |

---

## 3. Накопители, защита и силовая электроника

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[~]` | **Battery Charger** (Weak 50V, 50V, 200V) | `eln:battery_charger` | `battery/BatteryChargerBlock.java` (50V 4-слотовый зарядник + `portable_battery`) |
| `[ ]` | **Battery** (Cost, Capacity, Voltage, Current, Life, Single-use, Experimental) | — | Стационарные блоки аккумуляторов (`transparentnode/battery`) |
| `[x]` | **Power Capacitor** | `eln:power_capacitor` | `capacitor/PowerCapacitorBlock.java` + GUI |
| `[ ]` | **Power Inductor / Signal 20H Inductor / Variable Inductor** | — | Индуктивности (`sixnode/signalinductor`, `transparentnode/powerinductor`) |
| `[~]` | **Transformer** (Legacy DC-DC, Variable DC-DC, DC-DC Converter) | `eln:voltage_transformer` | `transformer/TransformerBlock.java` (силовой трансформатор 50/200/800В с GUI) |
| `[x]` | **Electrical Breaker** | `eln:electrical_breaker` | `breaker/ElectricalBreakerBlock.java` + GUI |
| `[ ]` | **Electrical Fuse Holder** (LV/MV/HV/VHV предохранители) | — | Держатель предохранителей (`sixnode`) |
| `[x]` | **Diode** (10A, 25A, Signal) | `eln:diode`, `eln:diode_25a`, `eln:diode_signal` | `relaydiode/DiodeBlock.java` |
| `[~]` | **Electrical Relay** (LV 50V, MV 200V, HV 800V, VHV, Signal 5V) | `eln:electrical_relay`, `eln:electrical_relay_signal` | `relaydiode/ElectricalRelayBlock.java` (пока LV 50V и Signal 5V; MV/HV/VHV не добавлены) |
| `[ ]` | **Current Relay** (Low, Medium, High) | — | Токовое реле (`sixnode/currentrelay`) |
| `[~]` | **Electrical Switch** (LV, MV, HV, VHV, Signal, Signal LED) | `eln:switch_block` | `blocks/SwitchBlock.java` (один базовый рубильник с анимацией рычага) |
| `[ ]` | **Power Resistor / Rheostat / Large Rheostat / Thermistor** | — | Резисторы и реостаты (`sixnode/resistor`, `transparentnode`) |
| `[ ]` | **Thermal Dissipator** (Small Passive, Small Active, 200V Active) | — | Радиаторы охлаждения (`transparentnode/thermaldissipator*`) |
| `[ ]` | **Thermal Heat Exchanger** | — | Теплообменник (`transparentnode/themralheatexchanger`) |

---

## 4. Освещение

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[~]` | **Lamp Socket** (A, B Projector, Robust, Flat, Simple, Fluorescent, Street Light, Sconce, Suspended, Long Suspended) | `eln:lamp` | `blocks/LampBlock.java` (одна 50В лампа с 6-сторонним креплением; остальные корпуса не перенесены) |
| `[ ]` | **Lamp Supply** | — | Блок питания ламп (`sixnode/lampsupply`) |
| `[ ]` | **StreetLightWall** | — | Настенный уличный фонарь |
| `[ ]` | **Basic Floodlight / Motorized Floodlight** | — | Прожекторы (в 1.7.10 были закомментированы) |
| `[ ]` | **Christmas Tree / Holiday Candle / String Lights** | — | Праздничное освещение (`transparentnode/festive`) |

---

## 5. Печи, машины и переработка

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Electrical Furnace** | `eln:electrical_furnace` | `furnace/ElectricalFurnaceBlock.java` + GUI + апгрейды |
| `[ ]` | **Heat Furnace** (Stone Heat Furnace, Fuel Heat Furnace) | — | Тепловые печи (`transparentnode/heatfurnace`) |
| `[ ]` | **Macerator** (50V, 200V) | — | Дробилка (`transparentnode/electricalmachine`) |
| `[ ]` | **Arc Furnace** (Old 800V, 800V) | — | Дуговая печь (`transparentnode/electricalmachine`) |
| `[ ]` | **Compressor** (50V, 200V) | — | Компрессор (`transparentnode/electricalmachine`) |
| `[ ]` | **Magnetizer** (50V, 200V) | — | Намагничиватель (`transparentnode/electricalmachine`) |
| `[ ]` | **Plate Machine** (50V, 200V) | — | Прокатный станок (`transparentnode/electricalmachine`) |
| `[ ]` | **Fabricator** | — | Фабрикатор (`transparentnode/electricalmachine`) |
| `[ ]` | **Egg Incubator** (50V) | — | Инкубатор (`transparentnode/eggincubator`) |
| `[ ]` | **Auto Miner** | — | Автошахтёр (`transparentnode/autominer`) |
| `[ ]` | **Tree Resin Collector** | — | Сборщик смолы (`sixnode/TreeResinCollector`) |
| `[ ]` | **800V Defence Turret** | — | Турель (`transparentnode/turret`) |
| `[ ]` | **Experimental Transporter (Teleporter)** | — | Телепортер (`transparentnode/teleporter`) |

---

## 6. Механика (валы, моторы и передачи)

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Simple Shaft / Fixed Shaft** | `eln:simple_shaft` | `mechanical/SimpleShaftBlock.java` |
| `[x]` | **Crank Shaft** | `eln:crankable_shaft` | `mechanical/CrankableShaftBlock.java` |
| `[x]` | **Generator** (динамо на валу) | `eln:mechanical_generator` | `mechanical/MechanicalGeneratorBlock.java` |
| `[ ]` | **Joint / Joint Hub / Vertical Hub** | — | Угловые соединения и хабы (`mechanical/`) |
| `[ ]` | **Clutch** | — | Муфта сцепления (`mechanical/Clutch.kt`) |
| `[ ]` | **Flywheel** | — | Маховик (`mechanical/Flywheel.kt`) |
| `[ ]` | **Tachometer** | — | Тахометр (`mechanical/Tachometer.kt`) |
| `[ ]` | **Shaft Motor / Large Shaft Motor / Radial Motor** | — | Электродвигатели (`mechanical/Motor.kt`, `RadialMotor.kt`) |
| `[ ]` | **Rolling Shaft Machine** | — | Прокатная машина на валу (`mechanical/RollingShaftMachine.kt`) |

---

## 7. Датчики, логика, приборы и автоматизация

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Redstone-to-Voltage Converter** | `eln:electrical_redstone_input` | `redstoneio/ElectricalRedstoneInputBlock.java` |
| `[x]` | **Voltage-to-Redstone Converter** | `eln:electrical_redstone_output` | `redstoneio/ElectricalRedstoneOutputBlock.java` |
| `[ ]` | **Logic Chips** (NOT, AND, NAND, OR, NOR, XOR, XNOR, PAL, Schmitt Trigger, D Flip Flop, Oscillator, JK Flip Flop) | — | `sixnode/logicgate` |
| `[ ]` | **Analog Chips** (OpAmp, PID Regulator, Amplifier, VCA, Summing Unit, Sample & Hold, Lowpass Filter) | — | `sixnode/electricalmath` |
| `[ ]` | **Signal Controls** (Trimmer, Signal Switch, Signal Button, Wireless Button, Wireless Switch) | — | `sixnode/electricalgatesource` |
| `[ ]` | **Signal Processor / Electrical Timer** | — | `sixnode/electricaltimeout`, `sixnode/electricalmath` |
| `[ ]` | **Sensors** (Daylight, Light, Weather, Anemometer, Entity, Fire Detector, Fire Buzzer, Scanner, Electrical/Voltage Probe, Thermal/Temperature Probe) | — | `sixnode/electrical*sensor`, `thermalsensor` |
| `[ ]` | **Meters & Displays** (Energy Meter, Advanced Energy Meter, Analog/Digital Watch, Digital Display, Nixie Tube, Analog/LED/Multicolor vuMeter, Data Logger / Modern / Industrial) | — | `sixnode/energymeter`, `electricalwatch`, `electricaldigitaldisplay`, `electricaldatalogger` |
| `[ ]` | **Alarms** (Nuclear Alarm, Standard Alarm) | — | `sixnode/electricalalarm` |
| `[ ]` | **Wireless Signal** (TX, RX, Repeater) & **Electrical Antenna** (Low/Med/High TX/RX) | — | `sixnode/wirelesssignal`, `transparentnode/electricalantenna*` |
| `[ ]` | **Integrations & Protocols** (MQTT Energy Meter, MQTT Signal Controller, Modbus RTU, ComputerProbe, ComputerCraft IO) | — | `sixnode/mqtt*`, `modbusrtu`, `simplenode/computerprobe`, `transparentnode/computercraftio` |

---

## 8. ЛЭП и высоковольтные сети (`GridNode`)

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[ ]` | **Utility Pole / Utility Pole w/DC-DC Converter / Direct Utility Pole** | — | Опоры ЛЭП (`gridnode/electricalpole`) |
| `[ ]` | **Transmission Tower** | — | Высоковольтная вышка ЛЭП (`gridnode/electricalpole`) |
| `[ ]` | **Grid DC-DC Converter** | — | Сетевой преобразователь (`gridnode/transformer`) |
| `[ ]` | **Grid Switch** | — | Сетевой разъединитель (`gridnode/GridSwitch.kt`) |

---

## 9. Железная дорога (`Railroad`)

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[ ]` | **Overhead Lines** | — | Контактная сеть над путями (`railroad/OverheadLines.kt`) |
| `[ ]` | **Under Track Power** | — | Питание под рельсами (`railroad/UnderTrackPower.kt`) |

---

## 10. Руды, жидкости и прочие блоки

| Статус | Устройство / блок | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Lead Ore** | `eln:lead_ore`, `eln:deepslate_lead_ore` | `ore/ElnOreBlock.java` + worldgen |
| `[x]` | **Tungsten Ore** | `eln:tungsten_ore`, `eln:deepslate_tungsten_ore` | `ore/ElnOreBlock.java` + worldgen |
| `[x]` | **Cinnabar Ore** | `eln:cinnabar_ore`, `eln:deepslate_cinnabar_ore` | `ore/ElnOreBlock.java` + worldgen |
| `[x]` | **Copper Ore** *(из 1.7.10)* | *(ванильный `minecraft:copper_ore`)* | В 1.20.1 используется ванильная медь через Forge-теги |
| `[ ]` | **Fluids** (`hot_water`, `cold_water`) | — | Жидкости (`fluid/BlockElnFluid.kt`, `ElnFluidRegistry.kt`) |
| `[ ]` | **Arc Clay Block** | — | Блок для дуговой печи (`block/ArcClayBlock.kt`) |
| `[ ]` | **Energy Converter (Eln to Other)** | — | Конвертер энергии (`simplenode/energyconverter`) |
| `[ ]` | **Tutorial Sign** | — | Информационная табличка (`sixnode/tutorialsign`) |
| `[x]` | **Test Transformer / Test Capacitor** *(1.20.1)* | `eln:test_transformer`, `eln:test_capacitor` | Отладочные MNA-блоки порта 1.20.1 (`blocks/Test*Block.java`) |
