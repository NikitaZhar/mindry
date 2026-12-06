#!/usr/bin/env bash
# Принятые книги целиком (§131): после каждой правки разбора их прогон сравнивается с эталоном книги — правка не должна
# сломать уже проверенное (условие владельца 06.12.2026). Книга становится принятой по решению владельца; её строка —
# сюда, эталон — в docs/next-step.md.
# Запуск из корня проекта:  scripts/pdf-accepted.sh library-src/regression/<папка>
set -euo pipefail
OUT="${1:?Укажите папку, например library-src/regression/acc131}"
BOOK=scripts/pdf-book.sh

# Boyarsky 830 — главы 1–14 и ответы (§122), эталон library-src/regression/full130.
"$BOOK" "$OUT" boyarsky-830-full "Boyarsky Selikoff OCP Oracle Certified Professional Java SE 21 Exam 1Z0-830.pdf" \
    76 141 189 264 349 417 499 595 645 710 764 852 933 1018 1122 1204

echo "Готово: принятые книги — в $OUT"
