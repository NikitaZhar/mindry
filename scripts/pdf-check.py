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
  5. Врезки. Блоки врезок книги (признак — в BOOKS: шрифт или рамка) — врезкой Obsidian `> [!ТИП]`; тип — по метке
     в начале врезки (IMPORTANT, NOTE, EXAM TIP …), без метки — NOTE.
"""
import re
import sys
import unicodedata
from collections import defaultdict
from pathlib import Path

import pdfplumber
from pypdf import PdfReader

LIB = Path("library-src")
# Врезок нет (решение владельца 02.12): ни одна строка книги не должна стать врезкой `> [!…]`; врезки книги не ожидаются.
BOOKS = {
    "boyarsky-829": dict(file="Boyarsky Selikoff OCP Oracle Certified Professional Exam 1Z0-829.pdf", pages=(67, 225),
                         callout=dict(fonts=set())),
    # Boyarsky 830: врезка — между двумя двойными линейками во всю колонку (концы линеек pdfplumber видит кривыми).
    "boyarsky-830": dict(file="Boyarsky Selikoff OCP Oracle Certified Professional Java SE 21 Exam 1Z0-830.pdf",
                         pages=(76, 281), callout=dict(fonts=set())),
    # Mughal: врезок нет (решение владельца 01.12): серые полосы «Chapter Topics», «Prerequisites» — строки текста над
    # списком, «… Exam Objectives» — таблица (картинкой), рамки примеров кода и справок API — код.
    "mughal": dict(file="OCP Java SE 21 and SE 17 - revised.pdf", pages=(24, 528), callout=dict(fonts=set())),
    "pro-spring-6": dict(file="Pro Spring 6_6Ed.pdf", pages=(23, 165),
                         callout=dict(fonts=set())),
    "jls21": dict(file="jls21.pdf", pages=(17, 147), callout=dict(fonts=set())),
    "pluta": dict(file="Pluta Exam Ref AZ-104 Microsoft Azure Administrator.pdf", pages=(16, 73),
                  callout=dict(fonts=set())),
    # Новые книги (02.12): врезки по метке NOTE — проверка врезок по шрифту к ним не подходит, отчёт «лишние врезки»
    # читается вручную, до общей проверки (срез 5 правил разбора PDF).
    "lauret": dict(file="Lauret The Design of Web APIs 2nd.pdf", pages=(39, 124), callout=dict(fonts=set())),
    "dynowski": dict(file="Dynowski Learning API Styles.pdf", pages=(31, 129), callout=dict(fonts=set())),
}
MONO = re.compile(r"Mono|Courier|Menlo|Code|Consol|Typewriter", re.I)
CHAPTER = re.compile(r"^(chapter\s*)?\d+\s*[.:]?\s", re.I)
CAPTION = re.compile(r"^(TABLE|Table)\s*\d+[.-]\d+")
LABELS = [("EXAM TIP", "TIP"), ("TIP", "TIP"), ("IMPORTANT", "IMPORTANT"), ("NEED MORE REVIEW", "NOTE"),
          ("NOTE", "NOTE"), ("CAUTION", "CAUTION"), ("WARNING", "WARNING")]
JUNK = re.compile(r"t\.me/|^©|doi\.org/")
MARGIN = 0.07
EXAMPLES = 6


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
        self.callouts = []
        current = None
        for line in self.lines:
            start = re.match(r"^> \[!(\w+)\]", line)
            if start:
                current = [start.group(1).upper(), ""]
                self.callouts.append(current)
            elif line.startswith(">") and current:
                current[1] += key(line)
            elif not line.strip() and current is not None:
                continue
            else:
                current = None

    def image_after(self, caption_key):
        """Подпись — строкой текста (не в описании картинки), за ней в ближайших строках — картинка."""
        for index, line in enumerate(self.lines):
            if "](figure:" in line and line.startswith("!["):
                continue
            if caption_key and caption_key in key(line):
                rest = [each for each in self.lines[index + 1:index + 8] if each.strip()]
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


def table_areas(page, lines):
    """Таблица под подписью: от подписи до последней линейки ниже, не дальше подписи следующей таблицы."""
    # Линейка — горизонтальные отрезки одной высоты вместе; кусков больше одного — линейка таблицы по колонкам.
    pieces = defaultdict(list)
    for edge in page.horizontal_edges:
        pieces[round(edge["top"])].append(edge)
    rules = sorted((top, len(edges)) for top, edges in pieces.items()
                   if max(edge["x1"] for edge in edges) - min(edge["x0"] for edge in edges) > 0.3 * page.width)
    captions = [line for line in lines if CAPTION.match(line["text"]) and not is_regular(line)]
    areas = []
    for index, caption in enumerate(captions):
        stop = captions[index + 1]["top"] if index + 1 < len(captions) else page.height
        below = []
        columned = 0
        for top, count in rules:
            if not caption["bottom"] < top < stop:
                continue
            if columned >= 3 and count == 1 and below and top - below[-1] > 3:
                break  # сплошная линейка далеко под закрытой таблицей — уже не её (как в Tables.underCaption)
            columned += count > 1
            below.append(top)
        if len(below) >= 2:
            areas.append((caption["top"], below[-1]))
    return areas


def is_regular(line):
    name = font(line["chars"][0]).lower()
    return not any(mark in name for mark in ("bold", "black", "semibold", "italic", "heavy"))


def callout_blocks(page, lines, config, tables):
    blocks = []
    if "fonts" in config:
        chosen = [line for line in lines if (font(line["chars"][0]), round(line["chars"][0]["size"], 1)) in config["fonts"]
                  and not in_margin(line, page) and not any(top <= line["top"] <= bottom for top, bottom in tables)
                  and not CAPTION.match(line["text"])]
        for line in chosen:
            if blocks and line["top"] - blocks[-1][-1]["bottom"] < 1.6 * line["chars"][0]["size"]:
                blocks[-1].append(line)
            else:
                blocks.append([line])
    else:
        for top, bottom in frames(page, config["frame"]):
            inside = [line for line in lines if top - 1 <= line["top"] and line["bottom"] <= bottom + 1]
            captioned = any(CAPTION.match(line["text"]) and top - 40 <= line["bottom"] <= top + 25 for line in lines)
            if inside and not captioned and not all(MONO.search(font(line["chars"][0])) for line in inside):
                if config["frame"] == "titled-box" and not config["titles"].match(inside[0]["text"]):
                    continue
                blocks.append(inside)
    return blocks


def frames(page, kind):
    if kind == "corners":
        corners = sorted(round(curve["top"]) for curve in page.curves if curve["width"] < 3 and curve["height"] < 3)
        pairs = sorted(set(corners))
        return [(pairs[index], pairs[index + 1]) for index in range(0, len(pairs) - 1, 2)]
    boxes = sorted((round(rect["top"]), round(rect["bottom"])) for rect in page.rects
                   if rect["fill"] and rect["width"] > 0.6 * page.width and 20 < rect["height"] < 0.9 * page.height)
    outer = []
    for top, bottom in boxes:  # вложенные и повторённые прямоугольники одной рамки — одна рамка
        if outer and top <= outer[-1][1] - 5:
            outer[-1] = (min(outer[-1][0], top), max(outer[-1][1], bottom))
        else:
            outer.append((top, bottom))
    return outer


def expected_type(text):
    start = text.lstrip("■• ")
    for label, kind in LABELS:
        if start.startswith(label):  # метка — заглавными («example, take a look…» — не метка)
            return kind
    return "NOTE"


def check(name, folder):
    book = BOOKS[name]
    md = Markdown((Path(folder) / f"{name}.md").read_text(encoding="utf-8"))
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

    pdf_callouts = []
    figures = defaultdict(list)
    tsv = Path(folder) / f"{name}.figures.tsv"
    if tsv.exists():
        for row in tsv.read_text(encoding="utf-8").splitlines():
            parts = row.split("\t")
            numbers = [float(value) for value in re.findall(r"=(-?[\d.E]+)", parts[1])]
            figures[int(parts[0])].append(numbers)
    with pdfplumber.open(LIB / book["file"]) as pdf:
        for number in range(first, last + 1):
            page = pdf.pages[number - 1]
            lines = lines_of(page)
            tables = table_areas(page, lines)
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
            # 5. Врезки.
            inside_figure = lambda line: any(x0 - 1 <= line["x0"] and line["x1"] <= x1 + 1
                                             and top <= (line["top"] + line["bottom"]) / 2 <= bottom
                                             for x0, top, x1, bottom in figures[number])
            for block in callout_blocks(page, lines, book["callout"], tables):
                block = [line for line in block if not inside_figure(line)]  # текст таблиц-картинок — не врезка
                if not block:
                    continue
                if CAPTION.match(block[0]["text"]) or re.match(r"^Example\s*\d", block[0]["text"]):
                    block = block[1:]  # подпись примера (JLS «Example 4.8-1. Raw Types») — подпись, а не врезка
                    if not block:
                        continue
                head = key(" ".join(line["text"] for line in block))[:40]
                pdf_callouts.append(key(" ".join(line["text"] for line in block)))
                if len(head) < 12:
                    continue
                counts["врезки"] += 1
                want = expected_type(block[0]["text"])
                found = [kind for kind, body in md.callouts if head[:25] in body]
                if not found:
                    problems["врезка не врезкой"].append(f"стр. {number}: {block[0]['text'][:70]}")
                elif want not in found:
                    problems["врезка не того типа"].append(f"стр. {number}: нужна [!{want}], есть [!{found[0]}]: {block[0]['text'][:50]}")
    # Врезки Markdown, которых нет среди врезок книги, — обычный текст или подпись, ставшие врезкой.
    joined = " ".join(pdf_callouts)
    heads = [block[:25] for block in pdf_callouts if len(block) >= 12]
    extra_callouts = [body[:60] for kind, body in md.callouts
                      if len(body) >= 12 and body[:25] not in joined and not any(head in body for head in heads)]
    if extra_callouts:
        problems["лишняя врезка (не врезка в книге)"].extend(extra_callouts)
    return counts, problems, extra


def main():
    folder = sys.argv[1] if len(sys.argv) > 1 else "library-src/regression/new"
    names = sys.argv[2:] or list(BOOKS)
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
