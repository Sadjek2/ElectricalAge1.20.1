#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ELN1_DIR="$REPO_ROOT/reference/eln-1.7.10"
ELN1_REPO="https://github.com/TheBuilderBoy76/ElectricalAge.git"
ELN2_DIR="$REPO_ROOT/reference/eln2"
ELN2_REPO="https://github.com/age-series/ElectricalAge2.git"

SKIP_TEST="${SKIP_TEST:-0}"

ensure_reference_repo() {
    local name="$1"
    local dir="$2"
    local repo="$3"
    if [ ! -d "$dir" ]; then
        mkdir -p "$(dirname "$dir")"
        echo "Клонирую $name ($repo) в $dir..."
        git clone --depth 1 "$repo" "$dir"
        echo "OK: $name развёрнут"
    else
        echo "OK: $dir уже существует"
    fi
}

echo "==> 1. Проверка базовых утилит"
for cmd in git java python3; do
    if ! command -v "$cmd" >/dev/null 2>&1; then
        echo "ОШИБКА: '$cmd' не найден. Установите его через пакетный менеджер вашей ОС." >&2
        exit 1
    fi
done

JAVA_VER="$(java -version 2>&1 | head -n 1)"
echo "Java: $JAVA_VER"
if [[ "$JAVA_VER" != *"\"17."* ]]; then
    echo "ПРЕДУПРЕЖДЕНИЕ: рекомендуется JDK 17 (Forge 1.20.1)." >&2
fi

if command -v gh >/dev/null 2>&1; then
    echo "GitHub CLI: $(gh --version | head -n 1)"
else
    echo "ПРЕДУПРЕЖДЕНИЕ: 'gh' (GitHub CLI) не установлен (опционально для работы с Issues/Projects)."
fi

echo "==> 2. Проверка референсов (reference/eln-1.7.10 и reference/eln2)"
ensure_reference_repo "ELN 1.7.10 (TheBuilderBoy76/ElectricalAge)" "$ELN1_DIR" "$ELN1_REPO"
ensure_reference_repo "ELN2 1.20.1 (age-series/ElectricalAge2)" "$ELN2_DIR" "$ELN2_REPO"

if [ "$SKIP_TEST" != "1" ]; then
    echo "==> 3. Проверка сборки и unit-тестов Gradle"
    chmod +x "$REPO_ROOT/gradlew"
    (cd "$REPO_ROOT" && ./gradlew test --no-daemon)
fi

echo "Готово! Окружение ElectricalAge 1.20.1 проверено."
