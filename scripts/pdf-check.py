#!/usr/bin/env python3
"""Проверка разбора PDF по требованиям владельца (01.12.2026) — результат регрессии против самой книги.

Запуск из корня проекта: python3 scripts/pdf-check.py library-src/regression/new [книга ...]
Нужны pdfplumber и pypdf (pip install pdfplumber pypdf). Отчёт — по книгам: число расхождений и примеры.

Что проверяется (книга — PDF из library-src, диапазон — как в scripts/pdf-regression.sh):
  1. Заголовки. Каждая закладка PDF на страницах диапазона — заголовок Markdown своего уровня: глава — `#`, глубже —
     `##`, `###`, `####` (уровень = глубина закладки от глубины глав; глав глубже 4 не проверяются). Глава — самая
     верхняя глубина, где хотя бы две закладки названы «Chapter N …» или «N. …». Заголовки Markdown, которых нет в
     закладках, — только в списке «лишние» (подразделы без закладок бывают — Pluta).
  2. Код. Каждая строка страницы, набранная моноширинным шрифтом, есть в коде Markdown (блок ``` или `…`), пробелы не
     сравниваются; строка, которая есть только в описании картинки (таблица с кодом), — не потеря.
  3. Таблицы. Подпись «TABLE N» / «Table N» (не обычным шрифтом) — строкой текста, и сразу за ней — картинка.
  4. Повёрнутые страницы. Повёрнутые буквы — в описании картинки, а не в тексте; подпись таблицы — текстом.
  5. Врезок нет (решение владельца 02.12, правила разбора PDF Р8): в Markdown ни одной врезки Obsidian `> [!ТИП]`.
  6. Блоки кода (§87, §88). Строки кода страницы подряд (моноширинные буквы; кусок не моноширинным шрифтом за
     просветом шире трёх размеров шрифта — пояснение сбоку) — блок; строка восстанавливается по колонкам (ширина
     моноширинной буквы) с отступом от левого края текста страниц той же чётности. Блок должен стоять подряд, строка в
     строку, в одном блоке ``` Markdown: текст строки — без пробелов внутри (пробел после номера «1. » набран другим
     шрифтом и по колонкам не виден), отступ — с одним сдвигом на весь блок (общий отступ блока Markdown убирает), и у
     продолжения листинга на следующей странице сдвиг тот же, что у начала (стык страниц не сбивает отступы). Мера —
     блоков совпало из всех.
"""
import re
import sys
import unicodedata
from collections import defaultdict
from pathlib import Path

import pdfplumber
from pypdf import PdfReader

LIB = Path("library-src")
BOOKS = {
    "boyarsky-829": dict(file="Boyarsky Selikoff OCP Oracle Certified Professional Exam 1Z0-829.pdf", pages=(67, 225)),
    "boyarsky-830": dict(file="Boyarsky Selikoff OCP Oracle Certified Professional Java SE 21 Exam 1Z0-830.pdf",
                         pages=(76, 281)),
    # Mughal: серые полосы «Chapter Topics», «Prerequisites» — строки текста над списком, «… Exam Objectives» — таблица
    # (картинкой), рамки примеров кода и справок API — код.
    "mughal": dict(file="OCP Java SE 21 and SE 17 - revised.pdf", pages=(24, 528)),
    "pro-spring-6": dict(file="Pro Spring 6_6Ed.pdf", pages=(23, 165)),
    "jls21": dict(file="jls21.pdf", pages=(17, 147)),
    "pluta": dict(file="Pluta Exam Ref AZ-104 Microsoft Azure Administrator.pdf", pages=(16, 73)),
    "lauret": dict(file="Lauret The Design of Web APIs 2nd.pdf", pages=(39, 175)),
    "dynowski": dict(file="Dynowski Learning API Styles.pdf", pages=(31, 129)),
    # Целевая выборка §87 (не входит в регрессию): Lauret, главы 6–7 — листинги с пояснениями сбоку.
    "lauret-6-7": dict(file="Lauret The Design of Web APIs 2nd.pdf", pages=(160, 212), sample=True),
    # Книга целиком (§122, не входит в регрессию): главы 1–14 и ответы к вопросам, без введения и указателя.
    "boyarsky-830-full": dict(file="Boyarsky Selikoff OCP Oracle Certified Professional Java SE 21 Exam 1Z0-830.pdf",
                              pages=(76, 1203), sample=True),
    # Mughal целиком (§131): часть I и часть II — главы и приложения, без предисловий, указателей и «Code Snippets».
    "mughal-1-full": dict(file="OCP Java SE 21 and SE 17 - revised.pdf", pages=(24, 181), sample=True),
    "mughal-2-full": dict(file="OCP Java SE 21 and SE 17 - revised.pdf", pages=(237, 2452), sample=True),
}
MONO = re.compile(r"Mono|Courier|Menlo|Code|Consol|Typewriter", re.I)
CHAPTER = re.compile(r"^(chapter\s*)?\d+\s*[.:]?\s", re.I)
CAPTION = re.compile(r"^(TABLE|Table)\s*\d+[.-]\d+")
JUNK = re.compile(r"t\.me/|^©|doi\.org/")
MARGIN = 0.07
EXAMPLES = 6
SIDE_GAP = 3      # просвет шире стольких размеров шрифта — дальше пояснение сбоку, не код
BLOCK_GAP = 2.5   # строки кода не дальше стольких размеров шрифта друг от друга — один блок
PROSE_CHARS = 40  # строка текста для левого края страницы — не короче стольких букв (пояснения к коду короче)


def key(text):
    return re.sub(r"[^\w]+", "", unicodedata.normalize("NFKC", text).lower()).replace("_", "")


def code_key(text):
    return re.sub(r"\s+", "", unicodedata.normalize("NFKC", text))


def subsequence(part, whole):
    found = 0
    for char in whole:
        if found < len(part) and char == part[found]:
            found += 1
    return bool(part) and found == len(part)


def cover(a, b):
    """Доля названия b, которую покрывает a; номера и слово «chapter» не мешают («# Grammars» — «Chapter 2. Grammars»)."""
    exact = key_cover(a, b)
    if exact >= 0.6:
        return exact
    strip = lambda text: re.sub(r"chapter|\d+", "", text)
    return max(exact, key_cover(strip(a), strip(b)))


def key_cover(a, b):
    if not a or not b:
        return 0
    if subsequence(a, b):
        return len(a) / len(b)
    return len(b) / len(a) if len(b) >= 4 and b in a else 0


def font(char):
    return char["fontname"].split("+")[-1]


# ---------- Markdown ----------

class Markdown:
    def __init__(self, text):
        self.lines = text.split("\n")
        self.alts = " ".join(re.findall(r"!\[([^\]]*)\]\(figure:\d+\)", text))
        plain = re.sub(r"!\[[^\]]*\]\(figure:\d+\)", " ", text)
        self.text_key = key(plain)
        self.alt_key = key(self.alts)
        self.alt_code = code_key(self.alts)
        blocks = re.findall(r"```[^\n]*\n(.*?)```", plain, re.S)
        inline = re.findall(r"`([^`\n]+)`", re.sub(r"```[^\n]*\n.*?```", " ", plain, flags=re.S))
        self.code = code_key("\n".join(blocks + inline))
        self.plain_code = code_key(re.sub(r"`|\*\*|\\(?=[^\w\s])", "", plain))
        self.plain_letters = re.sub(r"\d+", "", self.plain_code)
        self.headings = []
        fence = False
        for line in self.lines:
            if line.startswith("```"):
                fence = not fence
            match = None if fence else re.match(r"^(#{1,6}) (.+)", line)
            if match:
                self.headings.append((len(match.group(1)), match.group(2)))
        self.callouts = [line for line in self.lines if re.match(r"^> \[!\w+\]", line)]

    def image_after(self, caption_key):
        """Подпись — строкой текста (не в описании картинки), за ней в ближайших строках — картинка."""
        for index, line in enumerate(self.lines):
            if "](figure:" in line and line.startswith("!["):
                continue
            # Слова кода подписи («Rules for `indent()` and…») pdfplumber выносит своей строкой, если их линия смещена
            # (Boyarsky 830): подпись сравнивается и без `кода` (§128).
            if caption_key and (caption_key in key(line) or caption_key in key(re.sub(r"`[^`]*`", " ", line))):
                # Пометка «проверить» между подписью и картинкой — не текст (§128).
                after = re.sub(r"<!--.*?-->", "", "\n".join(self.lines[index + 1:index + 12]), flags=re.S)
                rest = [each for each in after.split("\n") if each.strip()]
                return "text", any(each.lstrip("> ").startswith("![") for each in rest[:2])
        return ("alt", False) if caption_key in self.alt_key else ("missing", False)


# ---------- PDF ----------

def outline(reader):
    marks = []

    def walk(items, depth):
        for item in items:
            if isinstance(item, list):
                walk(item, depth + 1)
                continue
            try:
                marks.append((reader.get_destination_page_number(item) + 1, depth, item.title.strip()))
            except Exception:
                pass

    walk(reader.outline, 0)
    depths = defaultdict(int)
    for _, depth, title in marks:
        if CHAPTER.match(title):
            depths[depth] += 1
    chapter = min((depth for depth, count in depths.items() if count >= 2), default=0)
    # Уровень — от ближайшей главы выше (как PdfReader.fromChapters): глава бывает выше общей глубины глав (Lauret,
    # глава 1 — вне частей); закладка не глубже текущей главы и не глава — снова от общей глубины.
    levels, current = [], chapter
    for page, depth, title in marks:
        if CHAPTER.match(title) and depth <= chapter:
            current = depth
        elif depth <= current:
            current = chapter
        levels.append((page, max(1, depth - current + 1), title))
    return levels


def lines_of(page):
    return [line for line in page.extract_text_lines() if line["chars"] and line["chars"][0]["upright"]]


def in_margin(line, page):
    return line["bottom"] < MARGIN * page.height or line["top"] > (1 - MARGIN) * page.height


def is_regular(line):
    name = font(line["chars"][0]).lower()
    return not any(mark in name for mark in ("bold", "black", "semibold", "italic", "heavy"))


def code_chars(line):
    """Буквы кода строки: до первого просвета шире SIDE_GAP, за которым кусок не моноширинный (пояснение сбоку; код с
    отступом после номера строки «4:       return name;» — тоже код); [] — строка не код (моноширинных меньше 90%) или
    пункт списка."""
    chars = sorted((char for char in line["chars"] if char["text"].strip()), key=lambda char: char["x0"])
    pieces = []
    for char in chars:
        if not pieces or char["x0"] - pieces[-1][-1]["x1"] > SIDE_GAP * char["size"]:
            pieces.append([])
        pieces[-1].append(char)
    run = []
    for piece in pieces:
        if run and sum(1 for char in piece if MONO.search(font(char))) < 0.5 * len(piece):
            break
        run.extend(piece)
    mono = [char for char in run if MONO.search(font(char))]
    # Знак препинания обычным шрифтом в конце — конец предложения со словом кода, а не код (как в разборе, §127, §128).
    if run and run[-1]["text"] in ".,:;!?" and not MONO.search(font(run[-1])):
        return []
    # Текст сноски с адресом («1 https://…», Pro Spring) — сноска, а не код (как в п. 2).
    if not run or len(mono) < 0.9 * len(run) or re.match(r"[•■▪–]", run[0]["text"]) \
            or re.match(r"\s*\d+\s*https?:", line["text"]):
        return []
    return run


def text_starts(lines):
    """Левые края длинных строк основного шрифта страницы (самого частого не моноширинного в длинных строках; заголовки,
    подписи и пояснения к коду — другим шрифтом или короче)."""
    long = [line for line in lines if len([char for char in line["chars"] if char["text"].strip()]) >= PROSE_CHARS]
    fonts = defaultdict(int)
    for line in long:
        for char in line["chars"]:
            if char["text"].strip() and not MONO.search(font(char)):
                fonts[font(char)] += 1
    if not fonts:
        return []
    body = max(fonts, key=fonts.get)
    return [round(line["x0"] * 2) / 2 for line in long if font(next(char for char in line["chars"] if char["text"].strip())) == body]


def inline(chars, lines):
    """Моноширинный кусок внутри абзаца: pdfplumber выделяет его своей строкой, если его линия смещена (Boyarsky 830,
    стр. 142: «cookies», «3» на 3 pt выше строки) — кусок по высоте накрывает строку обычного шрифта и по ширине
    накрывает её или стоит вплотную."""
    top = min(char["top"] for char in chars)
    bottom = max(char["bottom"] for char in chars)
    x0 = min(char["x0"] for char in chars)
    x1 = max(char["x1"] for char in chars)
    for line in lines:
        letters = [char for char in line["chars"] if char["text"].strip()]
        # Знак препинания за словом кода в конце предложения («price» + «.», Boyarsky 830) — та же строка абзаца (§128).
        punctuation = bool(letters) and all(char["text"] in ".,:;!?" for char in letters)
        # Своя строка не в счёт: pdfplumber склеивает строку кода с пояснением сбоку на той же линии (Lauret, листинг 6.2).
        # Строка абзаца — хотя бы два знака и буква или цифра (значок «➥» своей строкой — не абзац).
        if not punctuation and (len(letters) < 2 or not any(char["text"].isalnum() for char in letters)) or chars[0] in line["chars"] \
                or sum(1 for char in letters if MONO.search(font(char))) * 2 >= len(letters):
            continue
        overlap = min(bottom, line["bottom"]) - max(top, line["top"])
        # По ширине — накрывает или стоит вплотную (слово кода в начале или в конце строки абзаца, вариант ответа «A. int»);
        # пояснение сбоку стоит дальше SIDE_GAP размеров.
        apart = max(line["x0"] - x1, x0 - line["x1"])
        if overlap > 0.3 * (bottom - top) and apart <= SIDE_GAP * chars[0]["size"]:
            return True
    return False


def code_blocks(page, lines):
    """Блоки кода страницы: [(буквы кода строки, строка)]."""
    blocks = []
    for line in lines:
        chars = code_chars(line)
        if not chars or in_margin(line, page) or inline(chars, lines):
            continue
        size = chars[0]["size"]
        if blocks and line["top"] - blocks[-1][-1][1]["bottom"] <= BLOCK_GAP * size:
            blocks[-1].append((chars, line))
        else:
            blocks.append([(chars, line)])
    return blocks


def block_rows(block, left):
    """Строки блока по колонкам: [(отступ, текст)]; отступ — от left (край текста страницы или блока). Колонки — от
    левого края блока (буквы стоят по сетке ширины буквы), затем сдвиг до left целым числом колонок."""
    widths = sorted(char["x1"] - char["x0"] for chars, _ in block for char in chars)
    width = widths[len(widths) // 2] or 1
    start_x = min(char["x0"] for chars, _ in block for char in chars)
    shift = round((start_x - left) / width)
    rows = []
    for chars, _ in block:
        cells = {}
        for char in chars:
            cells[shift + round((char["x0"] - start_x) / width)] = char["text"]
        start = min(cells)
        text = "".join(cells.get(column, " ") for column in range(start, max(cells) + 1))
        rows.append((start, unicodedata.normalize("NFKC", text).rstrip()))
    return rows


def check(name, folder):
    book = BOOKS[name]
    md_text = (Path(folder) / f"{name}.md").read_text(encoding="utf-8")
    md = Markdown(md_text)
    first, last = book["pages"]
    reader = PdfReader(LIB / book["file"])
    problems = defaultdict(list)
    counts = defaultdict(int)

    # 1. Заголовки — по порядку закладок.
    marks = [mark for mark in outline(reader) if first <= mark[0] <= last and mark[1] <= 4]
    position = 0
    used = set()
    titles = defaultdict(int)
    for _, _, title in marks:
        titles[key(title)] += 1
    printed = {}
    with pdfplumber.open(LIB / book["file"]) as pdf:
        for page, _, _ in marks:
            if page not in printed:
                printed[page] = key(pdf.pages[page - 1].extract_text() or "")
    for page, level, title in marks:
        bare = lambda text: re.sub(r"chapter|\d+", "", text)
        if bare(key(title)) not in bare(printed[page]):
            continue  # закладка на страницу без напечатанного названия («Dedication Page») — заголовка нет и в книге
        counts["заголовки"] += 1
        found = None
        for index in range(position, min(len(md.headings), position + 400)):
            if index not in used and max(cover(key(md.headings[index][1]), key(title)),
                                         cover(key(title), key(md.headings[index][1]))) >= 0.6:
                found = index
                break
        if found is None:
            problems["заголовок не найден"].append(f"стр. {page} {'#' * level} {title}")
            continue
        used.add(found)
        # Повторяющееся название («Review Questions», «Summary») может совпасть с заголовком дальше по тексту —
        # по нему место в тексте не сдвигается.
        if titles[key(title)] == 1:
            position = found + 1
        if md.headings[found][0] != level:
            problems["заголовок не того уровня"].append(
                f"стр. {page} {title}: нужен {'#' * level}, есть {'#' * md.headings[found][0]}")
    extra = [f"{'#' * level} {text}" for index, (level, text) in enumerate(md.headings) if index not in used]

    figures = defaultdict(list)
    tsv = Path(folder) / f"{name}.figures.tsv"
    if tsv.exists():
        for row in tsv.read_text(encoding="utf-8").splitlines():
            parts = row.split("\t")
            numbers = [float(value) for value in re.findall(r"=(-?[\d.E]+)", parts[1])]
            figures[int(parts[0])].append(numbers)
    md_blocks = [[unicodedata.normalize("NFKC", row).rstrip() for row in block.split("\n") if row.strip()]
                 for block in re.findall(r"```[^\n]*\n(.*?)```", md_text, re.S)]
    raw_blocks = []
    parity_starts = {0: [], 1: []}
    with pdfplumber.open(LIB / book["file"]) as pdf:
        for number in range(first, last + 1):
            page = pdf.pages[number - 1]
            lines = lines_of(page)
            # 6. Блоки кода — собираются здесь, сверяются после страниц: левый край текста — самый частый край строк
            # основного шрифта на страницах той же чётности (у одной страницы бывает только врезка с отступом).
            parity_starts[number % 2].extend(text_starts(lines))
            for block in code_blocks(page, lines):
                in_figure = any(x0 <= line["x0"] + 1 and top <= (line["top"] + line["bottom"]) / 2 <= bottom
                                for _, line in block for x0, top, x1, bottom in figures[number])
                if not in_figure:
                    raw_blocks.append((number, block))
            # 2. Код.
            for line in lines:
                chars = [char for char in line["chars"] if char["text"].strip()]
                if not chars or in_margin(line, page):
                    continue
                if sum(1 for char in chars if MONO.search(font(char))) < 0.8 * len(chars):
                    continue
                # Маркер списка и номер сноски перед кодом — не код («• 0x7fff_ffff,», «1 https://…»).
                text = code_key(re.sub(r"^\s*([•■▪–-]|\d+(?=\s+https?:))\s*", "", line["text"]))
                # Индексы формул из одиночных букв («1 1 n n», JLS) и водяные знаки — не код.
                if len(text) < 3 or JUNK.search(line["text"]) or all(len(word) == 1 for word in line["text"].split()):
                    continue
                counts["строки кода"] += 1
                middle = (line["top"] + line["bottom"]) / 2
                in_figure = any(x0 <= line["x0"] + 1 and line["x1"] <= x1 + 1 and top <= middle <= bottom
                                for x0, top, x1, bottom in figures[number])
                if in_figure:
                    counts["код в картинке таблицы"] += 1
                elif text not in md.code and text not in md.plain_code \
                        and re.sub(r"\d+", "", text) not in md.plain_letters:  # индексы формул («>1» у JLS) — не потеря
                    problems["код потерян"].append(f"стр. {number}: {line['text'][:80]}")
            # 3. Таблицы.
            for line in lines:
                if CAPTION.match(line["text"]) and not is_regular(line):
                    counts["таблицы"] += 1
                    where, image = md.image_after(key(line["text"])[:30])
                    if where != "text" or not image:
                        problems["таблица не картинкой" if where == "text" else "подпись таблицы не текстом"].append(
                            f"стр. {number}: {line['text'][:70]} ({where})")
            # 4. Повёрнутые буквы.
            turned = [char for char in page.chars if not char["upright"] and char["text"].strip()]
            if len(turned) >= 20:
                counts["повёрнутые страницы"] += 1
                text = "".join(char["text"] for char in sorted(turned, key=lambda char: (round(char["x0"]), -char["top"])))
                words = [word for word in re.findall(r"[A-Za-z]{6,}", text)][:40]
                inside = sum(1 for word in words if word.lower() in md.alt_key)
                if words and inside < 0.6 * len(words):
                    problems["повёрнутое не картинкой"].append(f"стр. {number}: в картинке {inside} из {len(words)} слов")
                caption = re.search(r"(TABLE|Table)\s*\d+[.-]\d+", text)
                if caption and key(caption.group(0)) not in md.text_key:
                    problems["подпись повёрнутой таблицы не текстом"].append(f"стр. {number}: {caption.group(0)}")
    # 6. Блоки кода. Нет строк текста на страницах этой чётности — отступ от края блока.
    margins = {parity: max(set(xs), key=xs.count) if xs else None for parity, xs in parity_starts.items()}
    listings = []
    for number, block in raw_blocks:
        left = margins[number % 2]
        base = left if left is not None else min(char["x0"] for chars, _ in block for char in chars)
        listings.append((number, block_rows(block, base), left is None))
    md_rows = [[(len(row) - len(row.lstrip(" ")), re.sub(r"\s+", "", row)) for row in block] for block in md_blocks]
    shifts = {}   # блок Markdown → сдвиг отступа, найденный по началу листинга
    for number, rows, relative in listings:
        counts["блоки кода"] += 1
        expected = [(indent, re.sub(r"\s+", "", text)) for indent, text in rows]
        found = False
        for which, block in enumerate(md_rows):
            for index in range(len(block) - len(expected) + 1):
                window = block[index:index + len(expected)]
                if [text for _, text in window] != [text for _, text in expected]:
                    continue
                shift = {got - want for (got, _), (want, _) in zip(window, expected)}
                if len(shift) != 1:
                    continue
                shift = shift.pop()
                # Продолжение листинга (не с начала блока Markdown) — тот же сдвиг, что у начала, если начало сверено
                # с краем текста; без края текста (relative) сдвиг не сравнивается.
                if index > 0 and which in shifts and not relative and shifts[which] != shift:
                    continue
                if not relative:
                    shifts.setdefault(which, shift)
                found = True
                break
            if found:
                break
        if found:
            counts["блоки кода совпали"] += 1
        else:
            problems["блок кода не совпал"].append(f"стр. {number}: {rows[0][1].strip()[:50]} … ({len(rows)} стр.)")
    # 5. Врезок нет.
    if md.callouts:
        problems["врезка в Markdown (врезок нет)"].extend(line[:60] for line in md.callouts)
    return counts, problems, extra


def main():
    folder = sys.argv[1] if len(sys.argv) > 1 else "library-src/regression/new"
    names = sys.argv[2:] or [name for name, book in BOOKS.items() if not book.get("sample")]
    total = 0
    for name in names:
        counts, problems, extra = check(name, folder)
        errors = sum(len(items) for items in problems.values())
        total += errors
        print(f"\n=== {name}: расхождений {errors}  ({', '.join(f'{k} {v}' for k, v in counts.items())})")
        for kind, items in problems.items():
            print(f"  {kind}: {len(items)}")
            for item in items[:EXAMPLES]:
                print(f"    {item}")
        print(f"  лишние заголовки (нет в закладках): {len(extra)}" + (f" — {'; '.join(extra[:EXAMPLES])}" if extra else ""))
    print(f"\nВсего расхождений: {total}")
    return 1 if total else 0


if __name__ == "__main__":
    sys.exit(main())
