# ElectricalAge (Minecraft 1.20.1 Forge Port)

Порт классического индустриального мода **[Electrical Age (ELN)](https://github.com/age-series/ElectricalAge)** на **Minecraft 1.20.1 (Forge)**.

## Суть проекта
Перенос оригинального мода **Electrical Age** с Minecraft 1.7.10 на **Minecraft 1.20.1** на чистой **Java 17** с сохранением ключевой философии реалистичной электротехники и физики:
- честная симуляция электрических цепей (напряжение, ток, сопротивление, мощность, потери в проводах, перегрузки и перегорание компонентов);
- тепловые процессы, охлаждение и физические ограничения оборудования;
- кабели, генераторы, трансформаторы, аккумуляторы, логика/автоматика, освещение и измерительные приборы (мультиметр, осциллограф и др.);
- строгая изоляция математического ядра симуляции (`sim/`, `solver/`) от API Minecraft/Forge для быстрого модульного тестирования.

## Стек технологий
- **Платформа:** Minecraft `1.20.1` + **Minecraft Forge** (`47.3.0`)
- **Язык:** **Java 17** (без зависимости от Kotlin for Forge)
- **Система сборки:** **Gradle 8.8 Wrapper** + **ForgeGradle 6**
- **Тестирование:** **JUnit 5** (быстрые тесты ядра симуляции без запуска клиента) и Forge GameTests

## Сборка и запуск
На Windows используйте `.\gradlew.bat`, на Linux/macOS — `./gradlew`:

```bash
# Запустить unit-тесты (JUnit 5)
./gradlew test

# Собрать .jar мода (результат в build/libs/)
./gradlew build

# Запустить тестовый клиент Minecraft 1.20.1 с модом
./gradlew runClient

# Запустить выделенный тестовый сервер
./gradlew runServer
```

> При первом запуске Gradle автоматически скачает зависимости Forge и настроит Java 17 toolchain.

## Конфигурация
После первого запуска Forge создаёт `config/eln-common.toml` (в dev-окружении — `run/config/eln-common.toml`). Секция `simulation`: `electricalFrequency` (по умолчанию `20.0` Гц), `electricalInterSystemOverSampling` (`50`), `thermalFrequency` (`400.0` Гц). Параметры читаются при создании мирового симулятора, поэтому изменения применяются после перезапуска мира/сервера.

## Ветвление и разработка
- `main` — **только стабильный, проверенный и рабочий код** (сборка и тесты проходят).
- `dev` — основная ветка разработки порта.
- Отдельные фичи и исправления разрабатываются в ветках (`feat/...`, `fix/...`, `docs/...`, `chore/...`), проходят проверку (`./gradlew test build`) и сначала интегрируются в `dev`, а в `main` попадают только после полной проверки работоспособности.

## Структура репозитория
- `src/main/java/mods/eln/` — исходный код мода на Java 17 (подробнее в [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)).
- `src/test/java/mods/eln/` — модульные тесты JUnit 5.
- `build.gradle`, `gradle.properties`, `settings.gradle` — конфигурация сборки ForgeGradle.
- `docs/` — техническая документация и архитектура.
- `CHANGELOG.md` — история заметных изменений в формате Keep a Changelog.
- `PROJECT_IDEA.md` — концепция и принципы портирования.
- `AGENTS.md` — правила работы AI-агента над проектом.
- `reference/eln-1.7.10/` *(в `.gitignore`, локально)* — референсная копия ElectricalAge 1.7.10 ([`TheBuilderBoy76/ElectricalAge`](https://github.com/TheBuilderBoy76/ElectricalAge)).
- `reference/eln2/` *(в `.gitignore`, локально)* — технический справочник по решениям под Forge 1.20.1 ([`age-series/ElectricalAge2`](https://github.com/age-series/ElectricalAge2)).

### Референсные репозитории
На новом ПК референсы автоматически скачиваются скриптами `scripts/setup.ps1` (Windows) или `scripts/setup.sh` (Linux/macOS), либо вручную из корня проекта:

```bash
git clone --depth 1 https://github.com/TheBuilderBoy76/ElectricalAge.git reference/eln-1.7.10
git clone --depth 1 https://github.com/age-series/ElectricalAge2.git reference/eln2
```

Для обновления уже скачанных референсов:

```bash
git -C reference/eln-1.7.10 pull
git -C reference/eln2 pull
```

## Ссылки
- **Оригинальный репозиторий мода (Minecraft 1.7.10):** https://github.com/age-series/ElectricalAge
- **Репозиторий порта (Minecraft 1.20.1):** https://github.com/Sadjek2/ElectricalAge1.20.1
- **канбан доска проекта:** https://github.com/users/Heck43/projects/2/views/1
