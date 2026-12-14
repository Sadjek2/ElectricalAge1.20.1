---
name: git-feature-changelog
description: >-
  Use this skill whenever starting a new feature/fix (must create a new git
  branch), committing changes, or preparing a git push/release (must update
  CHANGELOG.md and verify release readiness).
---

# Git Feature Branch & Mandatory Changelog

Этот скилл обеспечивает строгую Git-дисциплину: **каждая фича — отдельная ветка**, а **перед слиянием в `dev` или `main` — обязательное обновление `CHANGELOG.md`**.

## 1. Старт новой фичи или фикса
Никогда не пиши фичи прямо в `main` / `master` и не создавай ветку от произвольной текущей ветки — всегда от актуального `origin/dev`:
```bash
git fetch origin
git checkout dev
git pull --ff-only origin dev
git checkout -b feat/<short-feature-name>
# или fix/<short-fix-name>, docs/<name>, chore/<name>
git push -u origin <branch-name>
```
Промежуточные коммиты и пуши рабочей ветки **не требуют** обновления `CHANGELOG.md` или перестроения графа.

## 2. Перед слиянием в `dev` / `main`
1. Обнови граф проекта (если менялась структура файлов или импорты):
   ```bash
   python .agents/skills/codebase-graph/scripts/build_graph.py --summary
   ```
2. Обязательно обнови [CHANGELOG.md](../../../CHANGELOG.md) — добавь описание изменений в секцию `## [Unreleased]` или новую версию `## [x.y.z] - YYYY-MM-DD` (подразделы `Added`, `Changed`, `Fixed`, `Removed`).
3. Запусти проверку готовности к выкладке:
   ```bash
   python .agents/skills/git-feature-changelog/scripts/check_release_ready.py
   ```
4. Сделай коммит по стандарту Conventional Commits и пуш:
   ```bash
   git add -A
   git commit -m "feat: краткое описание"
   git push -u origin <branch-name>
   ```
