# Project Dependency Graph

- **Files indexed:** 66
- **Internal dependency edges:** 36
- **Entry points / Rules / Skills:** 10

## Entry Points & Key Roots
- `.agents/skills/codebase-graph/SKILL.md` (skill)
- `.agents/skills/codebase-graph/scripts/build_graph.py` (entry-point)
- `.agents/skills/git-feature-changelog/SKILL.md` (skill)
- `.agents/skills/git-feature-changelog/scripts/check_release_ready.py` (entry-point)
- `.agents/skills/project-onboarding/SKILL.md` (skill)
- `AGENTS.md` (rule)
- `reference/eln-1.7.10/AGENTS.md` (rule)
- `reference/eln-1.7.10/script/extract_benchmark_stats.py` (entry-point)
- `scripts/generate_gui_textures.py` (entry-point)
- `scripts/port_obj_model.py` (entry-point)

## Dependency Map (Mermaid)

```mermaid
flowchart LR
    N0["AGENTS.md"]
    N1["CHANGELOG.md"]
    N2["PROJECT_IDEA.md"]
    N3["README.md"]
    N4[".agents/skills/codebase-graph/SKILL.md"]
    N5[".agents/skills/codebase-graph/references/github-graph-tools.md"]
    N7[".agents/skills/git-feature-changelog/SKILL.md"]
    N9[".agents/skills/project-onboarding/SKILL.md"]
    N10["docs/ARCHITECTURE.md"]
    N11["docs/CODE_ANALYSIS.md"]
    N12["docs/GUI_STYLE_GUIDE.md"]
    N13["docs/PHYSICS_RULES.md"]
    N14["docs/PONDER_AND_WIKI_TASKS.md"]
    N15["docs/PORTING_STATUS.md"]
    N16["docs/PRESENTATION_FMMAWR.md"]
    N17["docs/PRESENTATION_HECK43.md"]
    N18["docs/RELEASING.md"]
    N19["docs/SIMULATION_API.md"]
    N21["reference/eln-1.7.10/CONTRIBUTING.md"]
    N22["reference/eln-1.7.10/LICENSE.md"]
    N23["reference/eln-1.7.10/README.md"]
    N26["reference/eln-1.7.10/docs/credits.md"]
    N38["reference/eln-1.7.10/docs/examples/README.md"]
    N39["reference/eln-1.7.10/docs/examples/metric-prefixes.md"]
    N40["reference/eln-1.7.10/docs/examples/parallel-branch-currents/README.md"]
    N41["reference/eln-1.7.10/docs/examples/rc-charging/README.md"]
    N42["reference/eln-1.7.10/docs/examples/rlc/README.md"]
    N43["reference/eln-1.7.10/docs/examples/series-voltage-drops/README.md"]
    N47["reference/eln2/LICENSE.md"]
    N48["reference/eln2/README.md"]
    N64["scripts/generate_gui_textures.py"]
    N65["scripts/port_obj_model.py"]
    N0 --> N1
    N0 --> N2
    N0 --> N3
    N0 --> N10
    N1 --> N7
    N1 --> N9
    N1 --> N0
    N1 --> N2
    N1 --> N3
    N1 --> N10
    N1 --> N11
    N1 --> N12
    N1 --> N13
    N1 --> N14
    N1 --> N15
    N1 --> N16
    N1 --> N17
    N1 --> N18
    N1 --> N19
    N1 --> N64
    N1 --> N65
    N3 --> N10
    N4 --> N5
    N7 --> N1
    N9 --> N1
    N9 --> N2
    N10 --> N15
    N23 --> N21
    N23 --> N22
    N23 --> N26
    N38 --> N39
    N38 --> N40
    N38 --> N41
    N38 --> N42
    N38 --> N43
    N48 --> N47
```

## Nodes & Chains

### `AGENTS.md` (rule)
- **Depends on:** `CHANGELOG.md`, `PROJECT_IDEA.md`, `README.md`, `docs/ARCHITECTURE.md`
- **Used by:** `CHANGELOG.md`

### `CHANGELOG.md` (doc)
- **Depends on:** `.agents/skills/git-feature-changelog/SKILL.md`, `.agents/skills/project-onboarding/SKILL.md`, `AGENTS.md`, `PROJECT_IDEA.md`, `README.md`, `docs/ARCHITECTURE.md`, `docs/CODE_ANALYSIS.md`, `docs/GUI_STYLE_GUIDE.md`, `docs/PHYSICS_RULES.md`, `docs/PONDER_AND_WIKI_TASKS.md`, `docs/PORTING_STATUS.md`, `docs/PRESENTATION_FMMAWR.md`, `docs/PRESENTATION_HECK43.md`, `docs/RELEASING.md`, `docs/SIMULATION_API.md`, `scripts/generate_gui_textures.py`, `scripts/port_obj_model.py`
- **Used by:** `.agents/skills/git-feature-changelog/SKILL.md`, `.agents/skills/project-onboarding/SKILL.md`, `AGENTS.md`

### `PROJECT_IDEA.md` (doc)
- **Used by:** `.agents/skills/project-onboarding/SKILL.md`, `AGENTS.md`, `CHANGELOG.md`

### `README.md` (doc)
- **Depends on:** `docs/ARCHITECTURE.md`
- **Used by:** `AGENTS.md`, `CHANGELOG.md`

### `.agents/skills/codebase-graph/SKILL.md` (skill)
- **Depends on:** `.agents/skills/codebase-graph/references/github-graph-tools.md`

### `.agents/skills/codebase-graph/references/github-graph-tools.md` (doc)
- **Used by:** `.agents/skills/codebase-graph/SKILL.md`

### `.agents/skills/codebase-graph/scripts/build_graph.py` (entry-point)
- **Symbols:** `def find_repo_root`, `def iter_project_files`, `def resolve_rel_path`, `def parse_python_file`, `def parse_js_file`, `def parse_markdown_file`, `def build_graph`, `def render_markdown`, `def query_node`, `def main`
- **External:** `__future__`, `argparse`, `ast`, `json`, `os`, `pathlib`, `re`, `typing`

### `.agents/skills/git-feature-changelog/SKILL.md` (skill)
- **Depends on:** `CHANGELOG.md`
- **Used by:** `CHANGELOG.md`

### `.agents/skills/git-feature-changelog/scripts/check_release_ready.py` (entry-point)
- **Symbols:** `def run_git`, `def find_root`, `def main`
- **External:** `__future__`, `pathlib`, `subprocess`, `sys`

### `.agents/skills/project-onboarding/SKILL.md` (skill)
- **Depends on:** `CHANGELOG.md`, `PROJECT_IDEA.md`
- **Used by:** `CHANGELOG.md`

### `docs/ARCHITECTURE.md` (doc)
- **Depends on:** `docs/PORTING_STATUS.md`
- **Used by:** `AGENTS.md`, `CHANGELOG.md`, `README.md`

### `docs/CODE_ANALYSIS.md` (doc)
- **Used by:** `CHANGELOG.md`

### `docs/GUI_STYLE_GUIDE.md` (doc)
- **Used by:** `CHANGELOG.md`

### `docs/PHYSICS_RULES.md` (doc)
- **Used by:** `CHANGELOG.md`

### `docs/PONDER_AND_WIKI_TASKS.md` (doc)
- **Used by:** `CHANGELOG.md`

### `docs/PORTING_STATUS.md` (doc)
- **Used by:** `CHANGELOG.md`, `docs/ARCHITECTURE.md`

### `docs/PRESENTATION_FMMAWR.md` (doc)
- **Used by:** `CHANGELOG.md`

### `docs/PRESENTATION_HECK43.md` (doc)
- **Used by:** `CHANGELOG.md`

### `docs/RELEASING.md` (doc)
- **Used by:** `CHANGELOG.md`

### `docs/SIMULATION_API.md` (doc)
- **Used by:** `CHANGELOG.md`

### `reference/eln-1.7.10/AGENTS.md` (rule)

### `reference/eln-1.7.10/CONTRIBUTING.md` (doc)
- **Used by:** `reference/eln-1.7.10/README.md`

### `reference/eln-1.7.10/LICENSE.md` (doc)
- **Used by:** `reference/eln-1.7.10/README.md`

### `reference/eln-1.7.10/README.md` (doc)
- **Depends on:** `reference/eln-1.7.10/CONTRIBUTING.md`, `reference/eln-1.7.10/LICENSE.md`, `reference/eln-1.7.10/docs/credits.md`

### `reference/eln-1.7.10/docs/biome-climate-schema.md` (doc)

### `reference/eln-1.7.10/docs/changelog.md` (doc)

### `reference/eln-1.7.10/docs/credits.md` (doc)
- **Used by:** `reference/eln-1.7.10/README.md`

### `reference/eln-1.7.10/docs/electrical-api-v1.md` (doc)

### `reference/eln-1.7.10/docs/explosions.md` (doc)

### `reference/eln-1.7.10/docs/id-mappings.md` (doc)

### `reference/eln-1.7.10/docs/mna-double-double-benchmarks.md` (doc)

### `reference/eln-1.7.10/docs/modrinth.md` (doc)

### `reference/eln-1.7.10/docs/mqtt-signal-controller.md` (doc)

### `reference/eln-1.7.10/docs/mqttmeter.md` (doc)

### `reference/eln-1.7.10/docs/placement.md` (doc)

### `reference/eln-1.7.10/docs/power-tier-audit.md` (doc)

### `reference/eln-1.7.10/docs/signal-system-audit.md` (doc)

### `reference/eln-1.7.10/docs/sim-metrics-mqtt.md` (doc)

### `reference/eln-1.7.10/docs/examples/README.md` (doc)
- **Depends on:** `reference/eln-1.7.10/docs/examples/metric-prefixes.md`, `reference/eln-1.7.10/docs/examples/parallel-branch-currents/README.md`, `reference/eln-1.7.10/docs/examples/rc-charging/README.md`, `reference/eln-1.7.10/docs/examples/rlc/README.md`, `reference/eln-1.7.10/docs/examples/series-voltage-drops/README.md`

### `reference/eln-1.7.10/docs/examples/metric-prefixes.md` (doc)
- **Used by:** `reference/eln-1.7.10/docs/examples/README.md`

### `reference/eln-1.7.10/docs/examples/parallel-branch-currents/README.md` (doc)
- **Used by:** `reference/eln-1.7.10/docs/examples/README.md`

### `reference/eln-1.7.10/docs/examples/rc-charging/README.md` (doc)
- **Used by:** `reference/eln-1.7.10/docs/examples/README.md`

### `reference/eln-1.7.10/docs/examples/rlc/README.md` (doc)
- **Used by:** `reference/eln-1.7.10/docs/examples/README.md`

### `reference/eln-1.7.10/docs/examples/series-voltage-drops/README.md` (doc)
- **Used by:** `reference/eln-1.7.10/docs/examples/README.md`

### `reference/eln-1.7.10/script/blender_export.py` (python-module)
- **External:** `bpy`, `os`

### `reference/eln-1.7.10/script/extract_benchmark_stats.py` (entry-point)
- **Symbols:** `def main`, `def build_summary`
- **External:** `csv`, `os`, `pathlib`, `xml`

### `reference/eln-1.7.10/script/desheet/sheetToSprites.py` (python-module)
- **External:** `PIL`, `numpy`

### `reference/eln2/LICENSE.md` (doc)
- **Used by:** `reference/eln2/README.md`

### `reference/eln2/README.md` (doc)
- **Depends on:** `reference/eln2/LICENSE.md`

### `reference/eln2/.github/CODE_OF_CONDUCT.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/datasets/guidelines.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/datasets/air_thermal_conductivity/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/datasets/lead_acid_12v/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/datasets/minecraft_temperature/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/datasets/rads/human/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/sounds/autoclave/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/sounds/blacksmithing/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/sounds/crusher/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/sounds/extruder/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/sounds/steam_release/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/textures/block/ore_overlay.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/textures/gui/container/src.md` (doc)

### `reference/eln2/src/main/resources/assets/eln2/textures/item/raw_ore_overlay.md` (doc)

### `reference/eln2/src/main/resources/data/eln2/fluid.md` (doc)

### `scripts/generate_gui_textures.py` (entry-point)
- **Symbols:** `class Canvas`, `def draw_mc_box`, `def draw_mc_slot`, `def draw_recessed_bay`, `def draw_player_inventory`, `def draw_screw`, `def build_heat_furnace_concept1`, `def draw_wooden_inventory_drawer`, `def draw_hazard_stripe`, `def build_fuel_generator_concept1`, `def build_electrical_breaker_concept1`, `def build_electrical_machine_concept2`, `def build_lamp_socket_concept3`, `def build_electrical_furnace_concept1`, `def build_battery_charger_concept1`
- **Used by:** `CHANGELOG.md`
- **External:** `__future__`, `pathlib`, `struct`, `zlib`

### `scripts/port_obj_model.py` (entry-point)
- **Symbols:** `def to_snake_case`, `class ObjFace`, `class ObjData`, `def parse_obj`, `def rotate_y_around`, `def rotate_y_normal`, `def transform_point`, `def transform_normal`, `def convert_obj`, `def convert_mtl`, `def write_wrapper_json`, `def main`
- **Used by:** `CHANGELOG.md`
- **External:** `__future__`, `argparse`, `dataclasses`, `json`, `math`, `pathlib`, `re`, `shutil`
