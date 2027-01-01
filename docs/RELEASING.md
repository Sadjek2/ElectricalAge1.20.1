# Руководство по релизу ElectricalAge 1.20.1

Этот документ описывает упаковку, проверку и публикацию релизных сборок ElectricalAge для Minecraft 1.20.1 (Forge).

## 1. Подготовка релиза
1. Убедитесь, что все изменения слиты в `dev` и проходят CI (`.github/workflows/ci.yml`: `./gradlew test build`).
2. Проверьте версию в `gradle.properties` (`mod_version`) и обновите `CHANGELOG.md` (секция `[1.0.0]` / дата релиза).
3. Убедитесь, что отладочные блоки (`test_transformer`, `test_capacitor`) скрыты из творческих вкладок (они остаются зарегистрированными для совместимости со старыми мирами и `/give`).
4. Выполните локальную проверку готовности:
   ```bash
   ./gradlew test build
   python .agents/skills/git-feature-changelog/scripts/check_release_ready.py
   ```
5. Итоговый релизный JAR (со встроенными Jar-in-Jar зависимостями Ponder и Flywheel) формируется в:
   `build/libs/eln-1.20.1-<version>-all.jar`

## 2. Настройка секретов для Modrinth и CurseForge
В настройках GitHub-репозитория (`Settings -> Secrets and variables -> Actions`):

| Тип | Имя | Назначение |
|---|---|---|
| Secret | `MODRINTH_TOKEN` | API-токен Modrinth с правом публикации версий |
| Variable | `MODRINTH_PROJECT_ID` | ID/slug проекта на Modrinth |
| Secret | `CURSEFORGE_TOKEN` | API-токен CurseForge |
| Variable | `CURSEFORGE_PROJECT_ID` | Числовой ID проекта на CurseForge |

## 3. Автоматическая публикация через GitHub Actions
Workflow `.github/workflows/release.yml` запускается при создании тега формата `v*` (например, `v1.0.0`) или вручную через **Actions -> Release -> Run workflow**:

```bash
git checkout main
git merge --no-ff dev
git tag -a v1.0.0 -m "Release v1.0.0"
git push origin main --tags
```

Workflow автоматически:
1. Выполняет `./gradlew test build` на JDK 17.
2. Создаёт GitHub Release с прикреплённым `.jar` и текстом из `CHANGELOG.md`.
3. Публикует сборку на Modrinth и CurseForge (если настроены соответствующие токены и ID проекта).
