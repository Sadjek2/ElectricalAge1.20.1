# Project Dependency Graph

- **Files indexed:** 25
- **Internal dependency edges:** 22
- **Entry points / Rules / Skills:** 7

## Entry Points & Key Roots
- `.agents/skills/codebase-graph/SKILL.md` (skill)
- `.agents/skills/codebase-graph/scripts/build_graph.py` (entry-point)
- `.agents/skills/git-feature-changelog/SKILL.md` (skill)
- `.agents/skills/git-feature-changelog/scripts/check_release_ready.py` (entry-point)
- `.agents/skills/project-onboarding/SKILL.md` (skill)
- `AGENTS.md` (rule)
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
    N12["docs/PHYSICS_RULES.md"]
    N13["docs/SIMULATION_API.md"]
    N14["reference/eln-1.7.10/CONTRIBUTING.md"]
    N15["reference/eln-1.7.10/LICENSE.md"]
    N16["reference/eln-1.7.10/README.md"]
    N18["reference/eln-1.7.10/docs/credits.md"]
    N24["scripts/port_obj_model.py"]
    N0 --> N1
    N0 --> N2
    N0 --> N3
    N0 --> N10
    N0 --> N12
    N0 --> N13
    N1 --> N0
    N1 --> N2
    N1 --> N3
    N1 --> N10
    N1 --> N11
    N1 --> N12
    N1 --> N13
    N1 --> N24
    N3 --> N10
    N4 --> N5
    N7 --> N1
    N9 --> N1
    N9 --> N2
    N16 --> N14
    N16 --> N15
    N16 --> N18
```

## Nodes & Chains

### `AGENTS.md` (rule)
- **Depends on:** `CHANGELOG.md`, `PROJECT_IDEA.md`, `README.md`, `docs/ARCHITECTURE.md`, `docs/PHYSICS_RULES.md`, `docs/SIMULATION_API.md`
- **Used by:** `CHANGELOG.md`

### `CHANGELOG.md` (doc)
- **Depends on:** `AGENTS.md`, `PROJECT_IDEA.md`, `README.md`, `docs/ARCHITECTURE.md`, `docs/CODE_ANALYSIS.md`, `docs/PHYSICS_RULES.md`, `docs/SIMULATION_API.md`, `scripts/port_obj_model.py`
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

### `.agents/skills/git-feature-changelog/scripts/check_release_ready.py` (entry-point)
- **Symbols:** `def run_git`, `def find_root`, `def main`
- **External:** `__future__`, `pathlib`, `subprocess`, `sys`

### `.agents/skills/project-onboarding/SKILL.md` (skill)
- **Depends on:** `CHANGELOG.md`, `PROJECT_IDEA.md`

### `docs/ARCHITECTURE.md` (doc)
- **Used by:** `AGENTS.md`, `CHANGELOG.md`, `README.md`

### `docs/CODE_ANALYSIS.md` (doc)
- **Used by:** `CHANGELOG.md`

### `docs/PHYSICS_RULES.md` (doc)
- **Used by:** `AGENTS.md`, `CHANGELOG.md`

### `docs/SIMULATION_API.md` (doc)
- **Used by:** `AGENTS.md`, `CHANGELOG.md`

### `reference/eln-1.7.10/CONTRIBUTING.md` (doc)
- **Used by:** `reference/eln-1.7.10/README.md`

### `reference/eln-1.7.10/LICENSE.md` (doc)
- **Used by:** `reference/eln-1.7.10/README.md`

### `reference/eln-1.7.10/README.md` (doc)
- **Depends on:** `reference/eln-1.7.10/CONTRIBUTING.md`, `reference/eln-1.7.10/LICENSE.md`, `reference/eln-1.7.10/docs/credits.md`

### `reference/eln-1.7.10/docs/changelog.md` (doc)

### `reference/eln-1.7.10/docs/credits.md` (doc)
- **Used by:** `reference/eln-1.7.10/README.md`

### `reference/eln-1.7.10/docs/explosions.md` (doc)

### `reference/eln-1.7.10/docs/mqtt-signal-controller.md` (doc)

### `reference/eln-1.7.10/docs/mqttmeter.md` (doc)

### `reference/eln-1.7.10/script/blender_export.py` (python-module)
- **External:** `bpy`, `os`

### `reference/eln-1.7.10/script/desheet/sheetToSprites.py` (python-module)
- **External:** `PIL`, `numpy`

### `scripts/port_obj_model.py` (entry-point)
- **Symbols:** `def to_snake_case`, `class ObjFace`, `class ObjData`, `def parse_obj`, `def rotate_y_around`, `def rotate_y_normal`, `def transform_point`, `def transform_normal`, `def convert_obj`, `def convert_mtl`, `def write_wrapper_json`, `def main`
- **Used by:** `CHANGELOG.md`
- **External:** `__future__`, `argparse`, `dataclasses`, `json`, `math`, `pathlib`, `re`, `shutil`
