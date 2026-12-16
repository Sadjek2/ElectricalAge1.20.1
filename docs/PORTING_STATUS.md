# Статус портирования блоков (1.7.10 -> 1.20.1)

Документ отслеживает перенос блоков и устройств из оригинального мода **Electrical Age (`reference/eln-1.7.10`)** в порт для **Minecraft 1.20.1 (Forge)** (`src/main/java/mods/eln/`).

> **Актуально на:** 2026-12-16 (ветка `dev`).  
> **Примечание:** Таблица обновлена по фактическому состоянию всех реестров `*Registries.java` в `src/main/java/mods/eln/`.

---

## Легенда
- `[x]` — **Перенесён** (блок зарегистрирован и работает в 1.20.1).
- `[~]` — **Перенесён частично** (перенесены базовые варианты, но не все тиры/модификации из 1.7.10).
- `[ ]` — **Не перенесён** (ожидает портирования).

---

## 1. Кабели, шины и коммутация соединений

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[~]` | **Electrical Cable** (Signal, LV 50V, MV 200V, HV 800V, VHV, Creative) | `eln:copper_cable`, `eln:hv_cable_200v`, `eln:hv_cable_800v`, `eln:hv_cable_3200v` | `blocks/CopperCableBlock.java`, `cable/CableRegistries.java` — базовый медный и ВВ-кабели 200/800/3200 В; сигнальный и креат. кабели не выделены |
| `[ ]` | **Signal Bus Cable / RS485 Cable** | — | Сигнальная шина (`sixnode/electricalcable`, `rs485cable`) |
| `[ ]` | **Current Cable** (Low, Medium, High) | — | Токоограничивающие кабели (`sixnode/currentcable`) |
| `[x]` | **Thermal Cable** (Copper Thermal Cable) | `eln:thermal_cable` | `thermal/ThermalCableBlock.java` |
| `[ ]` | **Ground Cable** | — | Заземление (`sixnode/groundcable`) |
| `[ ]` | **Hub** | — | Распределительный хаб (`sixnode/hub`) |
| `[ ]` | **Power Socket** (Type J, Type E) | — | Розетки (`sixnode/powersocket`) |
| `[ ]` | **Conduit** | — | Кабель-канал (`sixnode` / `simplenode`) |

---

## 2. Источники энергии и генераторы

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **50V Fuel Generator** | `eln:fuel_generator_50v` | `blocks/FuelGeneratorBlock.java` + GUI + `PreciseFluidTank` (`GASOLINE`) + звук |
| `[x]` | **200V Fuel Generator** | `eln:fuel_generator_200v` | `blocks/FuelGeneratorBlock.java` + GUI + `PreciseFluidTank` (`GASOLINE`) + звук |
| `[x]` | **Small Solar Panel** | `eln:solar_panel_small` | `solar/SolarPanelBlock.java` |
| `[x]` | **Small Rotating Solar Panel** | `eln:solar_panel_small_rotating` | `solar/SolarPanelBlock.java` (слежение за солнцем) |
| `[x]` | **2x3 Solar Panel** | `eln:solar_panel_2x3` | `solar/SolarPanelBlock.java` + `eln:solar_panel_ghost` |
| `[x]` | **2x3 Rotating Solar Panel** | `eln:solar_panel_2x3_rotating` | `solar/SolarPanelBlock.java` + `eln:solar_panel_ghost` |
| `[x]` | **Generator** (механическое динамо 200V) | `eln:mechanical_generator` | `mechanical/MechanicalGeneratorBlock.java` |
| `[x]` | **DC Generator** *(базовый источник 1.20.1)* | `eln:dc_generator` | `blocks/DcGeneratorBlock.java` + GUI |
| `[x]` | **Turbine** (50V, 200V) | `eln:heat_turbine_50v`, `eln:heat_turbine_200v` | `thermal/HeatTurbineBlock.java` |
| `[ ]` | **Large Steam Turbine / Large Gas Turbine / Large Generator** | — | Крупные мультиблочные турбины и генератор |
| `[~]` | **Wind Turbine / Large Wind Turbine** | `eln:wind_turbine` | `mechanical/WindTurbineBlock.java` (200В / 2500 Вт; Large Wind Turbine не добавлен) |
| `[x]` | **Water Turbine** | `eln:water_turbine` | `mechanical/WaterTurbineBlock.java` (50В / 30 Вт) |
| `[ ]` | **Electrical Source / Signal Source / Current Source** | — | Творческие источники (`sixnode/electricalsource`) |

---

## 3. Накопители, защита и силовая электроника

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[~]` | **Battery Charger** (Weak 50V, 50V, 200V) | `eln:battery_charger` | `battery/BatteryChargerBlock.java` (50V 4-слотовый зарядник + `portable_battery`) |
| `[x]` | **Battery** (стационарные аккумуляторы) | `eln:storage_battery_50v`, `eln:storage_battery_200v` | `storagebattery/StorageBatteryBlock.java` + GUI |
| `[x]` | **Power Capacitor** | `eln:power_capacitor` | `capacitor/PowerCapacitorBlock.java` + GUI |
| `[ ]` | **Power Inductor / Signal 20H Inductor / Variable Inductor** | — | Индуктивности (`sixnode/signalinductor`, `transparentnode/powerinductor`) |
| `[~]` | **Transformer** (Legacy DC-DC, Variable DC-DC, DC-DC Converter) | `eln:voltage_transformer` | `transformer/TransformerBlock.java` (силовой трансформатор 50/200/800В с GUI) |
| `[x]` | **Electrical Breaker** | `eln:electrical_breaker` | `breaker/ElectricalBreakerBlock.java` + GUI |
| `[x]` | **Electrical Fuse Holder** (предохранители) | `eln:electrical_fuse_holder` | `fuse/FuseHolderBlock.java` + `electrical_fuse_*` + `blown_electrical_fuse` |
| `[x]` | **Diode** (10A, 25A, Signal) | `eln:diode`, `eln:diode_25a`, `eln:diode_signal` | `relaydiode/DiodeBlock.java` |
| `[~]` | **Electrical Relay** (LV 50V, MV 200V, HV 800V, VHV, Signal 5V) | `eln:electrical_relay`, `eln:electrical_relay_signal` | `relaydiode/ElectricalRelayBlock.java` (LV 50V и Signal 5V; MV/HV/VHV не добавлены) |
| `[ ]` | **Current Relay** (Low, Medium, High) | — | Токовое реле (`sixnode/currentrelay`) |
| `[~]` | **Electrical Switch** (LV, MV, HV, VHV, Signal, Signal LED) | `eln:switch_block` | `blocks/SwitchBlock.java` (базовый рубильник с анимацией рычага) |
| `[ ]` | **Power Resistor / Rheostat / Large Rheostat / Thermistor** | — | Резисторы и реостаты (`sixnode/resistor`, `transparentnode`) |
| `[x]` | **Thermal Dissipator** (Passive, Active) | `eln:thermal_dissipator_passive`, `eln:thermal_dissipator_active` | `cooling/ThermalDissipatorBlock.java` |
| `[x]` | **Thermal Heat Exchanger** | `eln:thermal_heat_exchanger` | `thermal/ThermalHeatExchangerBlock.java` |

---

## 4. Освещение

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Lamp Socket** (7 корпусов + 6 типов ламп) | `eln:classic_lamp_socket`, `eln:simple_lamp_socket`, `eln:flat_lamp_socket`, `eln:fluorescent_lamp_socket`, `eln:robust_lamp_socket`, `eln:sconce_lamp_socket`, `eln:street_light`, `eln:lamp` | `lighting/LampSocketBlock.java`, `lighting/LampBulbItem.java`, `blocks/LampBlock.java` |
| `[x]` | **Lamp Supply** | `eln:lamp_supply` | `lighting/LampSupplyBlock.java` (3 беспроводных канала) + GUI |
| `[ ]` | **Basic Floodlight / Motorized Floodlight** | — | Прожекторы (`transparentnode/floodlight`) |
| `[ ]` | **Christmas Tree / Holiday Candle / String Lights** | — | Праздничное освещение (`transparentnode/festive`) |

---

## 5. Печи, машины и переработка

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Electrical Furnace** | `eln:electrical_furnace` | `furnace/ElectricalFurnaceBlock.java` + GUI + апгрейды |
| `[x]` | **Heat Furnace** (Stone Heat Furnace) | `eln:heat_furnace` | `thermal/HeatFurnaceBlock.java` + GUI + `CombustionChamberItem` |
| `[x]` | **Macerator** (50V, 200V) | `eln:macerator_50v`, `eln:macerator_200v` | `machines/ElectricalMachineBlock.java` + JEI |
| `[ ]` | **Arc Furnace** (Old 800V, 800V) | — | Дуговая печь (`transparentnode/electricalmachine`) |
| `[x]` | **Compressor** (50V, 200V) | `eln:compressor_50v`, `eln:compressor_200v` | `machines/ElectricalMachineBlock.java` + JEI |
| `[x]` | **Magnetizer** (50V, 200V) | `eln:magnetizer_50v`, `eln:magnetizer_200v` | `machines/ElectricalMachineBlock.java` + JEI |
| `[x]` | **Plate Machine** (50V, 200V) | `eln:plate_machine_50v`, `eln:plate_machine_200v` | `machines/ElectricalMachineBlock.java` + JEI |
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
| `[x]` | **Joint / Joint Hub / Vertical Hub** | `eln:joint_hub`, `eln:vertical_hub` | `mechanical/JointHubBlock.java`, `VerticalHubBlock.java` |
| `[x]` | **Clutch** | `eln:clutch` | `mechanical/ClutchBlock.java` |
| `[x]` | **Flywheel** | `eln:flywheel` | `mechanical/FlywheelBlock.java` |
| `[x]` | **Tachometer** | `eln:tachometer` | `mechanical/TachometerBlock.java` + GUI |
| `[~]` | **Shaft Motor / Large Shaft Motor / Radial Motor** | `eln:electrical_motor` | `mechanical/ElectricalMotorBlock.java` (200В / 2 кВт; Large/Radial не добавлены) |
| `[x]` | **Rolling Shaft Machine** | `eln:rolling_shaft_machine` | `mechanical/RollingShaftMachineBlock.java` + GUI |

---

## 7. Датчики, логика, приборы и автоматизация

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Redstone-to-Voltage Converter** | `eln:electrical_redstone_input` | `redstoneio/ElectricalRedstoneInputBlock.java` |
| `[x]` | **Voltage-to-Redstone Converter** | `eln:electrical_redstone_output` | `redstoneio/ElectricalRedstoneOutputBlock.java` |
| `[~]` | **Logic Chips** (NOT, AND, NAND, OR, NOR, XOR, XNOR, Schmitt Trigger, D Flip Flop, Oscillator) | `eln:*_gate` (10 вентилей) | `logic/LogicGateBlock.java` (PAL и JK Flip Flop не добавлены) |
| `[ ]` | **Analog Chips** (OpAmp, PID Regulator, Amplifier, VCA, Summing Unit, Sample & Hold, Lowpass Filter) | — | `sixnode/electricalmath` |
| `[~]` | **Signal Controls** (Trimmer, Signal Switch, Signal Button, Wireless Button, Wireless Switch) | `eln:signal_trimmer` | `logic/SignalTrimmerBlock.java` (кнопки и беспроводные элементы не добавлены) |
| `[ ]` | **Signal Processor / Electrical Timer** | — | `sixnode/electricaltimeout`, `sixnode/electricalmath` |
| `[~]` | **Sensors** (Daylight, Light, Electrical/Voltage, Thermal/Temperature) | `eln:voltage_sensor`, `eln:electrical_sensor`, `eln:temperature_sensor`, `eln:thermal_sensor`, `eln:light_sensor`, `eln:daylight_sensor` | `sensors/SensorBlock.java` + GUI (Weather, Wind, Entity, Fire, Humidity не добавлены) |
| `[ ]` | **Meters & Displays** (Energy Meter, Advanced Energy Meter, Watch, Digital Display, Nixie Tube, Data Logger) | — | `sixnode/energymeter`, `electricalwatch`, `electricaldigitaldisplay`, `electricaldatalogger` |
| `[ ]` | **Alarms** (Nuclear Alarm, Standard Alarm) | — | `sixnode/electricalalarm` |
| `[ ]` | **Wireless Signal** (TX, RX, Repeater) & **Electrical Antenna** | — | `sixnode/wirelesssignal`, `transparentnode/electricalantenna*` |
| `[~]` | **Integrations & Protocols** (MQTT Energy Meter, MQTT Signal Controller, JEI, Jade, Ponder, FE) | `eln:mqtt_energy_meter`, `eln:mqtt_signal_controller`, `eln:fe_converter` | `mqtt/`, `integration/` (JEI, Jade, Forge Energy), `client/ponder/` (Modbus RTU, ComputerProbe, ComputerCraft IO не добавлены) |

---

## 8. ЛЭП и высоковольтные сети (`GridNode`)

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Utility Pole / Utility Pole w/Transformer / Direct Utility Pole** | `eln:utility_pole`, `eln:utility_pole_transformer`, `eln:direct_utility_pole` | `gridnode/GridPoleBlock.java` + `GridPoleBlockEntityRenderer` |
| `[x]` | **Transmission Tower** | `eln:transmission_tower` | `gridnode/GridPoleBlock.java` |
| `[ ]` | **Grid DC-DC Converter** | — | Сетевой преобразователь (`gridnode/transformer`) |
| `[ ]` | **Grid Switch** | — | Сетевой разъединитель (`gridnode/GridSwitch.kt`) |

---

## 9. Железная дорога (`Railroad`)

| Статус | Устройство в 1.7.10 | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Overhead Lines** | `eln:overhead_lines` | `railroad/OverheadLinesBlock.java` |
| `[x]` | **Under Track Power** | `eln:under_track_power` | `railroad/UnderTrackPowerBlock.java` + `electric_minecart` |

---

## 10. Руды, жидкости и прочие блоки

| Статус | Устройство / блок | Реализация в 1.20.1 (`eln:*`) | Пакет / примечание |
|---|---|---|---|
| `[x]` | **Lead Ore** | `eln:lead_ore`, `eln:deepslate_lead_ore` | `ore/ElnOreBlock.java` + worldgen |
| `[x]` | **Tungsten Ore** | `eln:tungsten_ore`, `eln:deepslate_tungsten_ore` | `ore/ElnOreBlock.java` + worldgen |
| `[x]` | **Cinnabar Ore** | `eln:cinnabar_ore`, `eln:deepslate_cinnabar_ore` | `ore/ElnOreBlock.java` + worldgen |
| `[x]` | **Copper Ore** *(из 1.7.10)* | *(ванильный `minecraft:copper_ore`)* | В 1.20.1 используется ванильная медь через Forge-теги |
| `[x]` | **Fluids & Tanks/Pipes** (`hot_water`, `cold_water`, `gasoline`, `diesel`, `steam`) | `eln:fluid_tank`, `eln:fluid_pipe`, вёдра и жидкости | `fluid/FluidRegistries.java`, `FluidTankBlock.java`, `FluidPipeBlock.java` |
| `[ ]` | **Arc Clay Block** | — | Блок для дуговой печи (`block/ArcClayBlock.kt`) |
| `[x]` | **Energy Converter (Eln <-> FE)** | `eln:fe_converter` | `integration/FeConverterBlock.java` + GUI |
| `[ ]` | **Tutorial Sign** | — | Информационная табличка (`sixnode/tutorialsign`) |
| `[x]` | **Ghost Proxy / Replicator** | `eln:ghost_block`, `eln:replicator` | `ghost/GhostBlock.java`, `entity/ReplicatorEntity.java` |
| `[x]` | **Test Transformer / Test Capacitor** *(1.20.1)* | `eln:test_transformer`, `eln:test_capacitor` | Отладочные MNA-блоки порта 1.20.1 (`blocks/Test*Block.java`) |
