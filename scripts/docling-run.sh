#!/usr/bin/env bash
# Сравнение с Docling: те же книги, что у scripts/pdf-regression.sh, через сервис Docling Serve → Markdown с картинками
# внутри файла (base64) в папку library-src/regression/docling/. Запись §75 стенограммы.
# Перед запуском: docker compose --profile docling up -d   (первый запуск скачивает образ, это долго)
# Запуск из корня проекта: scripts/docling-run.sh
set -euo pipefail
OUT=library-src/regression/docling
URL=${DOCLING_URL:-http://localhost:5001}
mkdir -p "$OUT"

# Ждём, пока сервис ответит (после запуска контейнера он загружает модели), не дольше 5 минут.
ready=false
for attempt in $(seq 1 60); do
    if curl -sf "$URL/health" >/dev/null; then ready=true; break; fi
    echo "жду Docling Serve ($attempt)…"; sleep 5
done
if [ "$ready" != true ]; then
    echo "Docling Serve не ответил по $URL за 5 минут — запущен ли он (docker compose --profile docling up -d)?" >&2
    exit 1
fi

# книга | первая страница | последняя | имя результата. Lauret — главы 1–4 целиком; остальные — по 40 страниц от
# начала главы 1 (диапазоны регрессии длиннее: на CPU Docling разбирает секунды на страницу).
run() {
    echo "== $4: страницы $2–$3"
    local start=$SECONDS
    local code
    # Отказ соединения — не тихий выход по set -e: curl тогда печатает код 000, и ниже он виден как ошибка.
    code=$(curl -s -X POST "$URL/v1/convert/file" \
        -F "files=@library-src/$1;type=application/pdf" \
        -F "to_formats=md" -F "image_export_mode=embedded" -F "do_ocr=false" \
        -F "page_range=$2" -F "page_range=$3" \
        -o "$OUT/$4.json" -w '%{http_code}') || true
    if [ "$code" != "200" ]; then
        echo "   ошибка Docling Serve: HTTP $code — ответ в $OUT/$4.json" >&2
        [ -f "$OUT/$4.json" ] && head -c 600 "$OUT/$4.json" >&2; echo >&2; return 1
    fi
    python3 -c "import json,sys; d=json.load(open(sys.argv[1])); open(sys.argv[2],'w').write(d['document']['md_content'] or '')" \
        "$OUT/$4.json" "$OUT/$4.md"
    echo "   $((SECONDS - start)) с, $(wc -c < "$OUT/$4.md") байт"
}

run "Lauret The Design of Web APIs 2nd.pdf" 39 132 lauret
run "Boyarsky Selikoff OCP Oracle Certified Professional Exam 1Z0-829.pdf" 67 106 boyarsky-829
run "Boyarsky Selikoff OCP Oracle Certified Professional Java SE 21 Exam 1Z0-830.pdf" 76 115 boyarsky-830
run "OCP Java SE 21 and SE 17 - revised.pdf" 24 63 mughal
run "Pro Spring 6_6Ed.pdf" 23 62 pro-spring-6
run "jls21.pdf" 17 56 jls21
run "Pluta Exam Ref AZ-104 Microsoft Azure Administrator.pdf" 16 55 pluta
run "Dynowski Learning API Styles.pdf" 31 70 dynowski

echo "Готово: $(ls "$OUT"/*.md | wc -l) файлов в $OUT"
