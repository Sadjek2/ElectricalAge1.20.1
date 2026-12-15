# Задачи по 3D-гайдам (Ponder) и внутриигровой Wiki

Документ для распределения оставшейся работы между двумя агентами.  
**Правила для каждого агента:**
1. **Ponder (`ElnPonderScenes.java` + `ElnPonderPlugin.java`):**
   - Для каждой новой сцены скопировать `assets/eln/ponder/base_7x7.nbt` в `assets/eln/ponder/<scene_id>.nbt` и выставлять нужные блоки через `scene.world().setBlock(...)`.
   - Привязывать к сцене **все** релевантные блоки/предметы из `*Registries.java`, чтобы удержание `W` в инвентаре/JEI работало на каждом устройстве.
2. **Wiki (`WikiRegistry.java` + `en_us.json` + `ru_ru.json`):**
   - Для каждой страницы добавить запись в `WikiRegistry.java` и 6 ключей в оба файла локализации (`title`, `summary`, `specs`, `ports`, `guide`, `warning`).
   - Обязательно проверять паритет ключей (`./gradlew test`, тест `L10nParityTest`).

---

## Уже готово (не трогать)
- **Ponder (9 сцен):** `thermal_power_chain`, `fluid_closed_loop`, `fuel_generator_guide`, `lighting_wireless_guide`, `grid_pole_guide`, `mechanical_shaft_guide`, `voltage_protection_guide`, `energy_storage_guide`, `solar_cooling_guide`.
- **Wiki:** базовые страницы (`basics_electricity`, `basics_ports`, `dc_generator`, `fuel_generator`, `solar_panel`, `copper_cable`, `switch_block`, `power_capacitor`, `lamp`, `electrical_furnace`, `diode`, `electrical_relay`, `redstone_io`, `multimeter`, `solar_tracker`) + Бач 1 (`voltage_transformer`, `electrical_breaker`, `electrical_fuse_holder`, `storage_battery`, `battery_charger`, `thermal_dissipator`, `hv_cables`).

---

## Часть А — Машины, переработка и 800В-устройства (Агент 1)

### 1. Ponder 3D-сцены
1. **`electrical_machines_guide`** — станки и ускорение:
   - Блоки: `MachineRegistries.MACHINE_ITEMS` (`macerator_*`, `compressor_*`, `plate_machine_*`, `magnetizer_*`), `MACHINE_BOOSTER`, `MechanicalRegistries.ROLLING_SHAFT_MACHINE_ITEM`, `FurnaceRegistries` (`electrical_furnace` + апгрейды).
   - Что показать: питание 50В/200В, слот ускорителя `machine_booster`, отличие механического прокатного станка (`rolling_shaft_machine`) от электрических, апгрейды печи.
2. **`advanced_hv_machines_guide`** — мощные 200В/800В установки:
   - Блоки: `arc_furnace_800v`, `fabricator`, `auto_miner`, `defence_turret_800v`, `teleporter`.
   - Что показать: питание от 800В/200В линии через трансформатор, каналы телепортера (0–9), зону работы автошахтёра и турели.
3. **`bio_and_floodlight_guide`** — фермерство и прожекторы:
   - Блоки: `egg_incubator` (50В), `tree_resin_collector`, `basic_floodlight` (50В), `motorized_floodlight` (200В), праздничное освещение (`christmas_tree`, `holiday_candle`, `string_lights`).
   - Что показать: размещение `tree_resin_collector` вплотную к стволу дерева, питание инкубатора и прожекторов.

### 2. Страницы Wiki (`WikiRegistry.java` + `en_us`/`ru_ru`)
- `electrical_machines` (дробитель, компрессор, прокатка пластин, намагничиватель, `machine_booster`)
- `rolling_shaft_machine` (механический прокатный станок на валах)
- `heat_power` (тепловая печь `heat_furnace`, турбина `heat_turbine`, теплообменник `thermal_heat_exchanger`, `thermal_cable`)
- `fluid_system` (`fluid_tank`, `fluid_pipe`, режимы автовывода)
- `mechanical_system` (валы, муфта `clutch`, маховик `flywheel`, динамо, мотор, ветро/гидротурбина, тахометр)
- `lighting_system` (`lamp_supply`, 7 корпусов `LampSocket`, 6 типов ламп, прожекторы)
- `grid_poles` (опоры ЛЭП `utility_pole`, `direct_utility_pole`, `utility_pole_transformer`, `transmission_tower`)
- `arc_furnace_and_fabricator` (дуговая печь 800В и фабрикатор 200В)
- `autominer_turret_teleporter` (автошахтёр, турель 800В, телепортер 800В)
- `egg_incubator_and_resin` (инкубатор 50В и сборщик смолы)

---

## Часть Б — Логика 0–5В, коммутация, датчики, ЖД и интеграции (Агент 2)

### 1. Ponder 3D-сцены
1. **`logic_and_signals_guide`** — аналоговая логика `0–5 В` и датчики:
   - Блоки: `LogicRegistries.GATE_ITEMS` (`not_gate`..`oscillator`), `SIGNAL_TRIMMER_ITEM`, `SensorRegistries.SENSOR_ITEMS` (температура, напряжение, ток, свет, присутствие и др.), `RedstoneIoRegistries` (`electrical_redstone_input`/`output`), `CableRegistries.SPECIAL_CABLE_ITEMS` (`signal_cable`).
   - Что показать: задатчик `signal_trimmer` (0–5 В) -> логический элемент -> реле/редстоун-выход, а также снятие показаний датчиками.
2. **`passives_and_switching_guide`** — коммутация и пассивные элементы:
   - Блоки: `PassivesRegistries` (`cable_hub`, `power_socket`, `power_resistor`, `rheostat`, `thermistor`, `signal_inductor`, `power_inductor`, `electrical_relay_mv/hv/vhv`, `current_relay`, `hv_switch_200v/800v`, `creative_voltage_source`, `creative_current_source`).
   - Что показать: развязку веток через `cable_hub`, ограничение тока резистором/реостатом, управление силовой нагрузкой через реле и высоковольтный разъединитель.
3. **`railroad_and_integration_guide`** — ж/д электрика, FE-конвертер и MQTT:
   - Блоки: `RailroadRegistries` (`under_track_power`, `overhead_lines`, `electric_minecart`), `IntegrationRegistries.FE_CONVERTER_ITEM`, `MqttRegistries` (`mqtt_energy_meter`, `mqtt_signal_controller`).
   - Что показать: питание рельсов снизу и контактной сетью сверху для электро-вагонетки; двунаправленный обмен `ELN <-> Forge Energy` через `fe_converter`; базовое подключение MQTT-счётчика и контроллера.

### 2. Страницы Wiki (`WikiRegistry.java` + `en_us`/`ru_ru`)
- `logic_gates` (10 логических элементов 6-стороннего крепления и таблица истинности)
- `signal_trimmer` (аналоговый задатчик `0.0–5.0 В`)
- `sensors` (все датчики `mods.eln.sensors` и преобразование величин в сигнал `0–5 В`)
- `passives_resistors_inductors` (резисторы, реостат, термистор, индуктивности, `cable_hub`, `power_socket`)
- `hv_switches_and_relays` (ВВ-разъединители 200В/800В, силовые реле MV/HV/VHV, токовое реле)
- `creative_sources` (`creative_voltage_source`, `creative_current_source` для стендов и тестов)
- `electric_railroad` (`under_track_power`, `overhead_lines`, `electric_minecart`)
- `fe_converter` (конвертер `ELN <-> Forge Energy`, `2.5 FE/Дж`, КПД `0.90`)
- `mqtt_telemetry` (`mqtt_energy_meter`, `mqtt_signal_controller`, настройка `ElnConfig`)

---

## Примечание по старым записям Wiki
В `WikiRegistry.java` осталась устаревшая ссылка `test_transformer` (можно удалить или перенаправить на `voltage_transformer` при финальной интеграции).
