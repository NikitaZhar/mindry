#!/usr/bin/env bash
# Регрессия нового разбора PDF (com.mindry.pdfparse, переход — стенограмма §170–§172): те же книги и страницы, что у
# scripts/pdf-regression.sh (нынешний разбор), → Markdown в папку (по файлу на книгу) и профиль книги рядом
# (<имя>.profile.txt). Сравнение двух разборов: оба прогона — в свои папки, затем scripts/pdf-check.py по каждой.
# Запуск из корня проекта:  scripts/parse-regression.sh library-src/regression/new172
# Папка в library-src/ — не попадает в git и не стирается mvn clean. Профиль строится по всем страницам файла — большие
# книги идут дольше нынешнего разбора.
set -euo pipefail
OUT="${1:?Укажите папку для результатов, например library-src/regression/new172}"
mkdir -p "$OUT"

# книга (файл в library-src) | первая страница | последняя | имя результата — как в scripts/pdf-regression.sh
run() {
    echo "== $4: страницы $2–$3"
    mvn -q test -Dtest=BookParseRun -Dpdf="library-src/$1" -Dfrom="$2" -Dto="$3" -Dout="$OUT/$4.md"
}

run "Boyarsky Selikoff OCP Oracle Certified Professional Exam 1Z0-829.pdf" 67 225 boyarsky-829
run "Boyarsky Selikoff OCP Oracle Certified Professional Java SE 21 Exam 1Z0-830.pdf" 76 281 boyarsky-830
run "OCP Java SE 21 and SE 17 - revised.pdf" 24 528 mughal
run "Pro Spring 6_6Ed.pdf" 23 165 pro-spring-6
run "jls21.pdf" 17 147 jls21
run "Pluta Exam Ref AZ-104 Microsoft Azure Administrator.pdf" 16 73 pluta
run "Lauret The Design of Web APIs 2nd.pdf" 39 175 lauret
run "Dynowski Learning API Styles.pdf" 31 129 dynowski

echo "Готово: $(ls "$OUT"/*.md | wc -l) файлов в $OUT"
