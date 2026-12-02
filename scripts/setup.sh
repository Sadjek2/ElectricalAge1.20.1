#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
REFERENCE_DIR="$REPO_ROOT/reference/eln-1.7.10"
REFERENCE_REPO="https://github.com/age-series/ElectricalAge.git"
REFERENCE_COMMIT="23a0d986"

SKIP_TEST="${SKIP_TEST:-0}"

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

echo "==> 2. Проверка референса ELN 1.7.10 ($REFERENCE_COMMIT)"
if [ ! -d "$REFERENCE_DIR" ]; then
    mkdir -p "$(dirname "$REFERENCE_DIR")"
    git clone "$REFERENCE_REPO" "$REFERENCE_DIR"
    git -C "$REFERENCE_DIR" checkout "$REFERENCE_COMMIT"
    echo "OK: референс развёрнут на коммите $REFERENCE_COMMIT"
else
    echo "OK: $REFERENCE_DIR уже существует"
fi

if [ "$SKIP_TEST" != "1" ]; then
    echo "==> 3. Проверка сборки и unit-тестов Gradle"
    chmod +x "$REPO_ROOT/gradlew"
    (cd "$REPO_ROOT" && ./gradlew test --no-daemon)
fi

echo "Готово! Окружение ElectricalAge 1.20.1 проверено."
