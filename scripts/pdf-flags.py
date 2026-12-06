#!/usr/bin/env python3
"""Замер сигналов «проверить здесь» (§89): вывод разбора против самой книги — где разбор, вероятно, ошибся.

Запуск из корня проекта: python3 scripts/pdf-flags.py <книга> <папка прогона> <файл json> [страницы «от-до»]
Книга и диапазон — как в scripts/pdf-check.py (BOOKS). Нужен pdfplumber. Сигналы:
  - строки нет в тексте — строка страницы (не колонтитул) не найдена в тексте по порядку: единственная в тексте строка —
    опора, повторяющаяся ищется после опоры (пропавший вопрос «4. What is the output…» при таких же у соседей);
  - рисунок режет строку — строка задета картинкой, выходит за её край, и её текста нет в тексте;
  - текст картинкой — картинка без подписи накрывает не меньше 4 длинных строк основного текста;
  - сноска без текста — ссылка [^N] без текста сноски (верхний индекс как сноска);
  - код прерван строкой — между двумя блоками кода одна строка целиком кодом.
Прототип на pdfplumber: встроенный код со смещённой линией и перенумерованные сноски дают ложные пометки, которых нет у
пометок в самом разборе (PdfDoubts — по буквам PDFBox).
"""
import sys, re, json, unicodedata, importlib.util
from collections import defaultdict, Counter
from pathlib import Path
sys.argv_saved = sys.argv[:]; book, folder, out = sys.argv[1], sys.argv[2], sys.argv[3]
rng = sys.argv[4] if len(sys.argv) > 4 else None
sys.argv = ['x']
spec = importlib.util.spec_from_file_location('chk', 'scripts/pdf-check.py'); m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m)
import pdfplumber
info = m.BOOKS[book]; first, last = info['pages']
if rng: first, last = map(int, rng.split('-'))
md = (Path(folder) / f'{book}.md').read_text(encoding='utf-8')
def norm(t):
    t = unicodedata.normalize('NFKC', t).lower()
    t = re.sub(r'(?<=[a-z])(?=[0-9])|(?<=[0-9])(?=[a-z])', ' ', t)
    return ' ' + ' '.join(re.findall(r'[a-z0-9]+', t)) + ' '
alts = ' '.join(re.findall(r'!\[([^\]]*)\]\(figure:\d+\)', md))
md_key = norm(re.sub(r'!\[[^\]]*\]\(figure:\d+\)', ' ', md))
# Текст без кода: слова кода со смещённой линией pdfplumber выносит из строки абзаца своей строкой (Boyarsky 830) —
# строка PDF без них сравнивается с текстом, из которого код тоже убран (§128).
nocode_key = norm(re.sub(r'`[^`\n]+`', ' ', re.sub(r'```.*?```|!\[[^\]]*\]\(figure:\d+\)', ' ', md, flags=re.S)))
alt_key = norm(alts)
figs = defaultdict(list)
tsv = Path(folder) / f'{book}.figures.tsv'
if tsv.exists():
    for row in tsv.read_text(encoding='utf-8').splitlines():
        p = row.split('\t'); figs[int(p[0])].append([float(v) for v in re.findall(r'=(-?[\d.E]+)', p[1])])
flags = []
def flag(kind, page, text): flags.append({'kind': kind, 'page': page, 'text': text[:90]})
# Повторяющиеся строки (колонтитулы) — по всем страницам: цифры не сравниваются.
pages_lines = {}
with pdfplumber.open(m.LIB / info['file']) as pdf:
    for n in range(first, last + 1):
        page = pdf.pages[n - 1]
        # Видимая область (cropbox) против координат pdfplumber: сдвиг для figures.tsv (Pluta).
        cb = page.cropbox if hasattr(page, 'cropbox') else page.bbox
        dx = (cb[0] - page.mediabox[0]) if cb else 0
        dy = (page.mediabox[3] - cb[3]) if cb else 0
        lines = m.lines_of(page)
        areas = [(x0 + dx, top + dy, x1 + dx, bot + dy) for x0, top, x1, bot in figs[n]]
        pages_lines[n] = (lines, areas, (dy, dy + (cb[3] - cb[1])))
repeat = Counter()
for n, (lines, areas, h) in pages_lines.items():
    for k in {re.sub(r'\d+', '#', norm(l['text'])) for l in lines if l['top'] < h[0] + 0.1 * (h[1] - h[0]) or l['bottom'] > h[0] + 0.9 * (h[1] - h[0])}:
        repeat[k] += 1
prose_in = defaultdict(list)
AHEAD = 2500   # повторяющаяся строка ищется не дальше стольких знаков после последней опорной
pointer = 0
def place(core):
    """Позиция строки: единственная в тексте — где есть (опора); повторяющаяся — ближайшая после опоры; -1 — нет."""
    global pointer
    count = md_key.count(core)
    if count == 1:
        pos = md_key.find(core); pointer = pos + len(core); return pos
    if count > 1:
        pos = md_key.find(core, max(0, pointer - 200), pointer + AHEAD)
        if pos >= 0: pointer = pos + len(core)
        return pos
    return -1
for n, (lines, areas, h) in sorted(pages_lines.items()):
    for l in sorted(lines, key=lambda l: l['top']):
        text = l['text']; key = norm(text)
        if len(key.replace(' ', '')) < 12: continue
        mid = (l['top'] + l['bottom']) / 2
        inside = [a for a in areas if a[1] - 1 <= mid <= a[3] + 1 and l['x1'] > a[0] and l['x0'] < a[2]]
        edge = l['top'] < h[0] + 0.1 * (h[1] - h[0]) or l['bottom'] > h[0] + 0.9 * (h[1] - h[0])
        if edge and repeat[re.sub(r'\d+', '#', key)] >= 2: continue   # колонтитул
        if m.JUNK.search(text): continue
        tokens = key.split()
        # Края строки — без первого и последнего слова (перенос, склейка с соседней строкой).
        # Без последнего слова (перенос в конце строки); первое отбрасывается, только если это продолжение
        # перенесённого слова (строчные буквы), — номер вопроса «4.» остаётся.
        drop_first = len(tokens) > 4 and tokens[0].isalpha() and text.lstrip()[:1].islower()
        core = ' ' + ' '.join(tokens[1 if drop_first else 0:-1]) + ' ' if len(tokens) > 3 else key
        if inside:
            a = inside[0]
            # S6: строка основного текста целиком внутри картинки без подписи — копится по картинке.
            if len(tokens) >= 8 and l['x0'] >= a[0] - 5 and l['x1'] <= a[2] + 5:
                prose_in[(n, tuple(a))].append(text)
            cut = l['x0'] < a[0] - 5 or l['x1'] > a[2] + 5
            if cut and len(tokens) >= 6 and place(core) < 0:
                flag('рисунок режет строку', n, text)
            continue
        if place(core) >= 0 or core in alt_key or core in nocode_key: continue
        # Строка из кусков (порядок слов pdfplumber): все слова длиной >3 есть в тексте — не потеря.
        words = [w for w in tokens if len(w) > 3]
        if words and all(' ' + w + ' ' in md_key or w in md_key for w in words) and md_key.count(core) == 0 and len(words) < len(tokens):
            pass
        if words and all(w in md_key for w in words) and not any(t.isdigit() for t in tokens[:1]):
            continue
        flag('строки нет в тексте' + (' (край страницы)' if edge else ''), n, text)
CAPTION = re.compile(r'\s*(figure|table|fig\.|listing|example)\s*[\d]', re.I)
for (n, a), texts in prose_in.items():
    lines_n = pages_lines[n][0]
    captioned = any(CAPTION.match(l['text']) and l['bottom'] >= a[1] - 40 and l['top'] <= a[3] + 40 for l in lines_n)
    if len(texts) >= 4 and not captioned:
        joined = norm(' '.join(texts))
        if not all(norm(t)[:40] in md_key for t in texts[:3]):
            flag('текст картинкой', n, f'{len(texts)} строк: ' + texts[0])
if rng and first != info['pages'][0]:
    json.dump(flags, open(out, 'w', encoding='utf-8'), ensure_ascii=False); print(book, first, last, Counter(f['kind'] for f in flags)); sys.exit()
# S4: ссылка на сноску без текста сноски.
defs = set(re.findall(r'^\[\^(\w+)\]:', md, re.M))
for ref in set(re.findall(r'\[\^(\w+)\](?!:)', md)):
    if ref not in defs:
        ctx = re.search(r'.{0,40}\[\^' + re.escape(ref) + r'\](?!:)', md).group(0)
        flag('сноска без текста', 0, ctx)
# S5: блок кода прерван одной строкой абзаца/пункта и тут же продолжается.
for mm in re.finditer(r'```\n\n((?:- |\d+\. )?`[^`\n]+`)\n\n```', md):
    flag('код прерван строкой', 0, mm.group(1))
json.dump(flags, open(out, 'w', encoding='utf-8'), ensure_ascii=False, indent=0)
c = Counter(f['kind'] for f in flags)
print(book, last - first + 1, 'стр.', dict(c), 'всего', len(flags))
