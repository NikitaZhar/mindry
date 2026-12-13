#!/usr/bin/env bash
# Замеры для аудита логики и удобства (контракт §5.2), аудиты §93–§103 и §143–§188: сколько видит и решает
# пользователь — в плане обучения, на страницах узлов, в блоках вопросов, в пометках «проверить» по источникам;
# сколько пояснительного текста осталось в окнах.
# Только чтение: запросы SELECT к локальной базе (docker compose, служба db) и подсчёт по шаблонам.
# Запуск из корня проекта при запущенной базе (docker compose up -d):  scripts/ux-metrics.sh
# Результат: target/ux-metrics.txt
set -euo pipefail
OUT=target/ux-metrics.txt
mkdir -p target
DB_USER="${MINDRY_DB_USER:-mindry}"
sql() { docker compose exec -T db psql -U "$DB_USER" -d mindry -P pager=off -c "$1"; }

{
echo "== Замеры UX $(date '+%Y-%m-%d %H:%M')"

echo; echo "== 1. Темы обучения по состояниям"
sql "select state, count(*) as topics from study_topic group by state order by state;"

echo; echo "== 2. План каждой темы: строки, узлы (заголовки), пункты списка, материалы"
echo "   lib_links — ссылки на разделы библиотеки; web_links — ссылки на интернет; lib_under_item — материал строкой"
echo "   внутри пункта (§103); items_lib_and_web — пункты, где есть и библиотека, и интернет; dead_lib — ссылки на удалённые разделы"
sql "
with lines as (
  select t.id, t.title, l.line, l.n
  from study_topic t, regexp_split_to_table(t.plan, E'\n') with ordinality as l(line, n)
),
items as (   -- пункт списка со строками-продолжениями (отступ) под ним
  select id, n, line,
         sum(case when line ~ '^\s*[-*+] ' then 1 else 0 end) over (partition by id order by n) as item
  from lines
),
per_item as (
  select id, item,
         bool_or(line ~ '\]\(/sections/\d+') as has_lib,
         bool_or(line ~ '\]\(https?://') as has_web
  from items where item > 0 group by id, item
)
select t.id, t.title,
  (select count(*) from lines l where l.id = t.id) as lines,
  (select count(*) from lines l where l.id = t.id and l.line ~ '^#{1,6} ') as headings,
  (select count(*) from lines l where l.id = t.id and l.line ~ '^\s*[-*+] ') as list_items,
  (select count(*) from regexp_matches(t.plan, '\]\(/sections/\d+', 'g')) as lib_links,
  (select count(*) from regexp_matches(t.plan, '\]\(https?://', 'g')) as web_links,
  (select count(*) from lines l where l.id = t.id and l.line ~ '^\s+📖') as lib_under_item,
  (select count(*) from per_item p where p.id = t.id and p.has_lib and p.has_web) as items_lib_and_web,
  (select count(*) from regexp_matches(t.plan, '\]\(/sections/(\d+)', 'g') m
    where not exists (select 1 from lib_section s where s.id = m[1]::bigint)) as dead_lib
from study_topic t order by t.id;"

echo; echo "== 3. Источники: узлы, отдельные страницы, страницы с текстом, длина текста страницы (знаков Markdown)"
sql "
select s.id, left(s.title, 50) as source,
  count(x.id) as nodes,
  count(x.id) filter (where x.page) as pages,
  count(x.id) filter (where x.page and coalesce(x.markdown, '') <> '') as pages_with_text,
  percentile_disc(0.5) within group (order by length(x.markdown)) filter (where x.page and x.markdown <> '') as median_chars,
  max(length(x.markdown)) filter (where x.page) as max_chars
from lib_source s left join lib_section x on x.source_id = s.id
group by s.id, s.title order by s.id;"

echo; echo "== 4. Текст узлов: врезки и оставшиеся пометки «проверить»"
sql "
select
  count(*) filter (where markdown ~ '\[![A-Za-z]+\]') as nodes_with_callouts,
  coalesce(sum((select count(*) from regexp_matches(markdown, '\[![A-Za-z]+\]', 'g'))), 0) as callouts,
  count(*) filter (where markdown like '%<!-- проверить:%') as nodes_with_doubts,
  coalesce(sum((select count(*) from regexp_matches(markdown, '<!-- проверить:', 'g'))), 0) as doubts_left
from lib_section where markdown is not null;"

echo; echo "== 4а. Пометки «проверить» по источникам: решения пользователя на источник (строка «Не проверено мест»)"
echo "   doubts — пометок; nodes — узлов, в тексте которых есть пометки; ниже — пометок по видам"
sql "
with marks as (
  select x.source_id, x.id as node_id, m[1] as kind
  from lib_section x, regexp_matches(x.markdown, '<!-- проверить: (?:стр\. [0-9]+ — )?([^«\n]+): «', 'g') as m
  where x.markdown like '%<!-- проверить:%'
)
select s.id, left(s.title, 50) as source, count(*) as doubts, count(distinct m.node_id) as nodes
from marks m join lib_source s on s.id = m.source_id
group by s.id, s.title order by s.id;"
sql "
select x.source_id, m[1] as kind, count(*) as doubts
from lib_section x, regexp_matches(x.markdown, '<!-- проверить: (?:стр\. [0-9]+ — )?([^«\n]+): «', 'g') as m
where x.markdown like '%<!-- проверить:%'
group by x.source_id, m[1] order by x.source_id, doubts desc;"

echo; echo "== 5. Блоки вопросов: вопросов на блок, пора повторить сегодня"
sql "
select b.id, left(b.title, 50) as block, count(q.id) as questions,
  count(q.id) filter (where q.next_review <= current_date) as due_today,
  count(q.id) filter (where q.answered_at is null) as never_answered
from lib_section b left join quiz_question q on q.block_id = b.id
where b.quiz group by b.id, b.title order by b.id;"

echo; echo "== 6. Пояснительный текст в окнах (абзацы class=\"hint\" и title-подсказки по шаблонам)"
for file in src/main/resources/templates/*.html src/main/resources/templates/fragments/*.html; do
  printf '%-60s hint: %3s  title: %3s\n' "$file" "$(grep -c 'class="hint"' "$file" || true)" "$(grep -c 'title=' "$file" || true)"
done
} > "$OUT" 2>&1

echo "Готово: $OUT"
