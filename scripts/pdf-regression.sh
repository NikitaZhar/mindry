#!/usr/bin/env bash
# Регрессия разбора PDF: одни и те же страницы всех книг из library-src → Markdown в папку (по файлу на книгу).
# Прогон до изменения разбора — эталон, после — новая версия; ассистент сравнивает их по каждой книге.
# Запуск из корня проекта:  scripts/pdf-regression.sh library-src/regression/base
# Папка в library-src/ — не попадает в git и не стирается mvn clean. Рядом с каждым .md — буквы первой страницы
# (.glyphs.tsv) и картинки этой страницы (-figure-N.png), как у PdfSampleRun.
set -euo pipefail
OUT="${1:?Укажите папку для результатов, например library-src/regression/base}"
mkdir -p "$OUT"

# книга (файл в library-src) | первая страница | последняя | имя результата
# Диапазоны (решение владельца 01.12): 15% страниц файла подряд, от начала главы 1 (страница — по закладке главы).
run() {
    echo "== $4: страницы $2–$3"
    mvn -q test -Dtest=PdfSampleRun -Dpdf="library-src/$1" -Dfrom="$2" -Dto="$3" -Dout="$OUT/$4.md"
}

run "Boyarsky Selikoff OCP Oracle Certified Professional Exam 1Z0-829.pdf" 67 225 boyarsky-829
run "Boyarsky Selikoff OCP Oracle Certified Professional Java SE 21 Exam 1Z0-830.pdf" 76 281 boyarsky-830
run "OCP Java SE 21 and SE 17 - revised.pdf" 24 528 mughal
run "Pro Spring 6_6Ed.pdf" 23 165 pro-spring-6
run "jls21.pdf" 17 147 jls21
run "Pluta Exam Ref AZ-104 Microsoft Azure Administrator.pdf" 16 73 pluta
run "Lauret The Design of Web APIs 2nd.pdf" 39 132 lauret
run "Dynowski Learning API Styles.pdf" 31 129 dynowski
run "Building REST APIs with Spring Boot 4.0.pdf" 17 181 springboot

echo "Готово: $(ls "$OUT"/*.md | wc -l) файлов в $OUT"
