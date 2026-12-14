---
name: project-onboarding
description: >-
  Mandatory onboarding procedure to run at the start of every new chat or
  session in this workspace. Analyzes the project graph, git branch/status,
  idea, and latest changelog without reading every file blindly.
---

# Project Onboarding (Новый чат)

Выполняй этот чеклист **один раз на задачу в главном агенте**, прежде чем предлагать изменения или распределять работу.

> Разработчики и QA не повторяют полный onboarding: они проверяют только состояние Git (`git status -sb`, `git branch --show-current`) и работают по технической спецификации от главного агента.

## Шаги
1. **Прочитай граф проекта**:
   Изучи [PROJECT_GRAPH.md](../../cache/PROJECT_GRAPH.md), чтобы видеть структуру, точки входа и связи между файлами. Перестраивать граф (`python .agents/skills/codebase-graph/scripts/build_graph.py --summary`) при старте не нужно, если файл актуален (граф обновляется интегратором перед слиянием в `dev`).
2. **Проверь состояние Git**:
   ```bash
   git status -sb
   git branch --show-current
   ```
3. **Сверься с идеей и последними изменениями**:
   - При первом знакомстве или архитектурных вопросах прочитай [PROJECT_IDEA.md](../../../PROJECT_IDEA.md) и верхнюю часть [CHANGELOG.md](../../../CHANGELOG.md).
4. **Дай краткую сводку пользователю** (если он не задал узкий вопрос, где это лишнее):
   - Текущая ветка Git
   - Сколько файлов/связей в графе
   - Готовность к работе.
