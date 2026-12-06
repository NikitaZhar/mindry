#!/usr/bin/env bash
# Книга целиком по главам (§122–§123): каждая глава — отдельный прогон разбора, как фрагмент при загрузке в приложение
# (не больше 200 страниц — mindry.pdf.max-pages в application.yml); затем части склеиваются в <имя>.md и
# <имя>.figures.tsv — для scripts/pdf-check.py и scripts/pdf-flags.py (книга с тем же <имя> в их списке BOOKS).
# Запуск из корня проекта:
#   scripts/pdf-book.sh <папка> <имя> "<файл в library-src>" <начало главы 1> … <начало последней части> <последняя страница + 1>
# Начала глав — по закладкам PDF. Части лежат в <папка>/<имя>-parts/ (по файлу на главу, имя — первая страница).
# Папка в library-src/ — не попадает в git и не стирается mvn clean.
set -euo pipefail
OUT="${1:?Укажите папку, например library-src/regression/full}"
NAME="${2:?Укажите имя результата, например boyarsky-830-full}"
FILE="${3:?Укажите файл книги в library-src}"
shift 3
STARTS=("$@")
MAX_PAGES=200   # как mindry.pdf.max-pages: глава длиннее — делить на части по закладкам разделов
(( ${#STARTS[@]} >= 2 )) || { echo "Нужны начала глав и последняя страница + 1"; exit 1; }

PARTS="$OUT/$NAME-parts"
mkdir -p "$PARTS"
: > "$OUT/$NAME.md"
: > "$OUT/$NAME.figures.tsv"
COUNT=$(( ${#STARTS[@]} - 1 ))
for (( index = 0; index < COUNT; index++ )); do
    from=${STARTS[index]}
    to=$(( STARTS[index + 1] - 1 ))
    if (( to - from + 1 > MAX_PAGES || to < from )); then
        echo "Часть ${from}–${to}: нужно от 1 до ${MAX_PAGES} страниц"; exit 1
    fi
    part="$PARTS/$(printf '%04d' "$from").md"
    echo "== ${NAME}: страницы ${from}–${to} ($(( index + 1 )) из ${COUNT})"
    mvn -q test -Dtest=PdfSampleRun -Dpdf="library-src/$FILE" -Dfrom="$from" -Dto="$to" -Dout="$part"
    cat "$part" >> "$OUT/$NAME.md"
    printf '\n\n' >> "$OUT/$NAME.md"
    cat "${part%.md}.figures.tsv" >> "$OUT/$NAME.figures.tsv"
done
echo "Готово: ${OUT}/${NAME}.md — ${COUNT} частей, страницы ${STARTS[0]}–$(( STARTS[COUNT] - 1 ))"
