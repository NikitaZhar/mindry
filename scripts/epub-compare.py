#!/usr/bin/env python3
"""Мера нового разбора PDF (§138, правила разбора PDF §0): результат разбора (Markdown) против epub той же книги.

Запуск из корня проекта:
  python3 scripts/epub-compare.py <файл epub> <страниц PDF> <файл .md>=<части epub> [...] [--cases <файл .json>]
  <части epub> — регулярное выражение по именам файлов epub без «.xhtml», в порядке книги (spine), например
  «part01_(ch|app)\\d*\\w*» — главы и приложения части I.
Только стандартная библиотека Python (страницы epub — XHTML, читаются как XML).

Эталон — разметка epub: абзац <p>, заголовок <h1>–<h6>, блок кода <pre>, код в строке <code>, пункт <li>. Каждый блок
epub ищется в Markdown; вид ошибки — склеен с соседним, разорван, искажён (≥ 80 % слов на месте), потерян, другим блоком;
у кода — строки потеряны, строки не кодом, разбит или перемешан. Слова сравниваются строчными, без знаков, дефисов и
переносов. Таблицы и рисунки epub — артефакты, не сравниваются.
Зоны: «текст» — входит в цель (1 ошибка на 100 страниц, только шесть обязательных объектов; решение владельца 07.12);
«справка» (<div class="sidebar">) и «вопросы» (раздел, чей заголовок — Review Questions, Mock Exam, Annotated Answers,
до заголовка того же или более высокого уровня) — считаются отдельно и в цель не входят.
Выделение (§144) — курсив и жирный: слова внутри <em>, <strong>, <i>, <b> абзаца или пункта, найденного верно, против
слов внутри *…* и **…** в Markdown (курсив и жирный не различаются — решение владельца 07.12); абзац без выделения с
обеих сторон не сравнивается.
Подраздел без закладки PDF выходит жирным абзацем — отдельный вид «жирным абзацем (нет закладки)», правится по дереву
заголовков. Сноски: epub, где их нет (Mughal), их не меряет.
Форматирование — не ошибка (решение владельца 08.12): расхождение, которое правится только концом строки или пробелом,
— отдельный вид «форматирование (не ошибка)», в цель не входит: строки кода, разделённые или склеенные переносом;
абзац (заголовок, пункт), склеенный с соседним или разорванный на блоки того же вида; слова, разделённые или склеенные
пробелом («Chapter 1Building Blocks»). Ошибка — неверно распознанный (другой вид блока) или потерянный фрагмент.
"""
import json
import re
import sys
import unicodedata
import xml.etree.ElementTree as ElementTree
import zipfile
from collections import Counter, defaultdict

XHTML = "{http://www.w3.org/1999/xhtml}"
EPUB_TYPE = "{http://www.idpf.org/2007/ops}type"

ARTIFACTS = {"table", "figure", "img"}
NESTED = ("pre", "ol", "ul", "table", "figure")
QUESTIONS = re.compile(r"review questions|mock exam|annotated answers|answers to", re.I)
MIN_WORDS = 3            # абзац или пункт короче — не сравнивается
DISTORTED_SHARE = 0.8    # столько слов на месте — «искажён», меньше — «потерян»
TARGET_ZONE = "текст"
EMPHASIS = {"em", "strong", "i", "b"}
STYLES = {}             # роли классов CSS книги (read_styles)
DOTS = re.compile(r"\.{3,}")
FORMATTING = "форматирование (не ошибка)"
NOT_ERRORS = ("верно", "жирным абзацем (нет закладки)", FORMATTING)


def words(text):
    """Слова для сравнения: NFKC, строчные, без разметки Markdown, дефисов и переносов (U+2010, мягкий)."""
    text = re.sub(r"[`*\\]", "", unicodedata.normalize("NFKC", text).lower())
    text = re.sub(r"[‐­]\s*", "", text).replace("-", "")
    return " ".join(re.findall(r"[a-z0-9]+", text))


def code_line(text):
    return re.sub(r"\s+", "", unicodedata.normalize("NFKC", text))


def tag(node):
    """Имя элемента без пространства имён XHTML."""
    return node.tag.replace(XHTML, "") if isinstance(node.tag, str) else ""


def classes(node):
    return (node.get("class") or "").split()


def roles(node):
    """Роли элемента по CSS книги (§146): «моно», «жирный», «курсив» — у epub без <pre>, <code>, <em> (Calibre:
    классы со шрифтом из таблицы стилей); «рамка» — блок в рамке, справка (§148: Boyarsky — «Real World Scenario»)."""
    return set().union(*(STYLES.get(name, set()) for name in classes(node)))


def is_code(node):
    return tag(node) == "code" or "моно" in roles(node)


def is_code_block(node):
    """Блок кода: <pre> или абзац моноширинного класса (строки — через <br>)."""
    return tag(node) == "pre" or tag(node) in ("p", "div") and "моно" in roles(node)


def is_emphasis(node):
    return tag(node) in EMPHASIS or bool(roles(node) & {"жирный", "курсив"})


def read_styles(book):
    """Роли классов из таблиц стилей epub: моноширинный шрифт, жирный, курсив."""
    found = defaultdict(set)
    for name in book.namelist():
        if not name.endswith(".css"):
            continue
        for selectors, body in re.findall(r"([^{}]+)\{([^}]*)\}", book.read(name).decode("utf-8", "ignore")):
            role = set()
            if re.search(r"font-family:[^;]*(monospace|courier|consolas|menlo)", body, re.I):
                role.add("моно")
            if re.search(r"font-weight:\s*(bold|[6-9]00)", body, re.I):
                role.add("жирный")
            if re.search(r"font-style:\s*italic", body, re.I):
                role.add("курсив")
            if re.search(r"border(-(top|bottom|left|right))?:[^;]*(solid|dashed|double)", body, re.I):
                role.add("рамка")
            for selector in selectors.split(","):
                match = re.fullmatch(r"\s*[a-z0-9]*\.([\w-]+)\s*", selector)
                if match and role:
                    found[match.group(1)] |= role
    return found


def lines_of(node):
    """Текст блока кода: <br> — перевод строки."""
    parts = [node.text or ""]
    for child in node:
        parts.append("\n" if tag(child) == "br" else lines_of(child))
        parts.append(child.tail or "")
    return "".join(parts)


def text_of(node, skip=()):
    """Текст элемента без вложенных элементов из skip (и блоков кода, если skip задан) и без ссылок «Click here to view
    code image»."""
    parts = [node.text or ""]
    for child in node:
        if tag(child) not in skip and not (skip and is_code_block(child)) and "codelink" not in classes(child):
            parts.append(text_of(child, skip))
        parts.append(child.tail or "")
    return "".join(parts)


def codes_of(node, skip=()):
    """Код в строке (<code>) элемента, кроме вложенных в элементы из skip."""
    found = []
    for child in node:
        if tag(child) in skip or skip and is_code_block(child) or "codelink" in classes(child):
            continue
        if is_code(child):
            found.append(code_line("".join(child.itertext())))
        else:
            found.extend(codes_of(child, skip))
    return found


def emphasis_of(node, skip=()):
    """Выделение элемента — тексты внешних <em>, <strong>, <i>, <b>, кроме вложенных в элементы из skip и в <code>
    (внутри кода в строке Markdown выделения не знает); код внутри выделения из его текста убирается."""
    found = []
    for child in node:
        if tag(child) in skip or is_code(child) or "codelink" in classes(child):
            continue
        if is_emphasis(child):
            found.append(text_of(child, skip + ("code",)))
        else:
            found.extend(emphasis_of(child, skip))
    return found


class Epub:
    """Блоки epub по порядку: (вид, текст, коды в строке, выделение, страница книги, зона)."""

    def __init__(self, path, parts):
        self.book = zipfile.ZipFile(path)
        STYLES.update(read_styles(self.book))
        self.blocks = []
        self.page = "?"
        self.zone = TARGET_ZONE
        self.zone_level = None
        for name in self.spine(parts):
            self.walk(ElementTree.fromstring(self.book.read(name)).find(XHTML + "body"), False)

    def spine(self, parts):
        opf = next(name for name in self.book.namelist() if name.endswith(".opf"))
        folder = opf.rsplit("/", 1)[0] + "/" if "/" in opf else ""
        text = self.book.read(opf).decode("utf-8")
        files = dict(re.findall(r'<item [^>]*id="([^"]+)"[^>]*href="([^"]+)"', text))
        files.update({key: href for href, key in re.findall(r'<item [^>]*href="([^"]+)"[^>]*id="([^"]+)"', text)})
        order = re.findall(r'<itemref idref="([^"]+)"', text)
        return [folder + files[ref] for ref in order if re.fullmatch(parts, files[ref].rsplit(".", 1)[0])]

    def add(self, kind, text, codes=(), emphasis=()):
        self.blocks.append((kind, text, list(codes), list(emphasis), self.page, self.zone))

    def turn_pages(self, node):
        breaks = [item for item in node.iter() if tag(item) == "span" and item.get(EPUB_TYPE) == "pagebreak"]
        if breaks:
            self.page = breaks[-1].get("id", "?").replace("page_", "")

    def heading(self, node):
        level = int(tag(node)[1])
        text = "".join(node.itertext())
        if QUESTIONS.search(text):
            self.zone, self.zone_level = "вопросы", level
        elif self.zone == "вопросы" and level <= self.zone_level:
            self.zone, self.zone_level = TARGET_ZONE, None
        self.add("заголовок", text)

    def walk(self, node, in_item):
        for child in node:
            name = tag(child)
            if name == "span" and child.get(EPUB_TYPE) == "pagebreak":
                self.page = child.get("id", "?").replace("page_", "")
                continue
            if name in ARTIFACTS:
                pass
            elif re.fullmatch(r"h[1-6]", name):
                self.heading(child)
            elif is_code_block(child):
                self.add("код", lines_of(child))
            elif name == "p":
                if not in_item and "codelink" not in classes(child):
                    self.add("абзац", "".join(child.itertext()), codes_of(child), emphasis_of(child))
            elif name in ("ol", "ul"):
                for item in child:
                    if tag(item) == "li":
                        self.add("пункт", text_of(item, NESTED), codes_of(item, NESTED), emphasis_of(item, NESTED))
                        self.walk(item, True)
            elif name == "div" and ("sidebar" in classes(child) or "рамка" in roles(child)):
                saved = self.zone
                self.zone = "справка"
                self.walk(child, in_item)
                self.zone = saved
                continue
            else:
                self.walk(child, in_item)
                continue
            self.turn_pages(child)


class Markdown:
    """Блоки результата: (вид, текст) — блок кода, заголовок, пункт («- », «N. », «a. »), абзац.
    Блок со сдвигом (не меньше 2 пробелов) после пункта — часть пункта (CommonMark, §145): абзац добавляется к тексту
    пункта (как в epub — весь текст <li>), код со сдвигом — блоком кода; блок без сдвига пункт закрывает."""

    ITEM = re.compile(r"(- |\d+\. |[a-z]\. )")
    FENCE = re.compile(r"^( *)```[^\n]*\n(.*?)^ *```[ ]*$", re.M | re.S)
    ITEM_INDENT = 2

    def __init__(self, path):
        text = open(path, encoding="utf-8").read()
        text = re.sub(r"<!--.*?-->", "", text, flags=re.S)
        text = re.sub(r"!\[[^\]]*\]\(figure:\d+\)", " ", text)
        text = re.sub(r"\[\^[^\]]*\]:?", "", text)
        self.blocks = []
        item = None
        end = 0
        for fence in list(self.FENCE.finditer(text)) + [None]:
            for raw in re.split(r"\n\s*\n", text[end:fence.start() if fence else len(text)]):
                raw = raw.strip("\n")
                paragraph = raw.strip()
                if not paragraph:
                    continue
                indented = len(raw) - len(raw.lstrip(" ")) >= self.ITEM_INDENT
                if indented and item is not None and not self.ITEM.match(paragraph):
                    kind, text_ = self.blocks[item]
                    self.blocks[item] = (kind, text_ + " " + paragraph)
                    continue
                if re.match(r"#{1,6} ", paragraph):
                    self.blocks.append(("заголовок", paragraph.lstrip("#")))
                    item = None
                elif self.ITEM.match(paragraph):
                    self.blocks.append(("пункт", self.ITEM.sub("", paragraph, count=1)))
                    item = len(self.blocks) - 1
                else:
                    self.blocks.append(("абзац", paragraph))
                    item = None
            if fence:
                shift = len(fence.group(1))
                self.blocks.append(("код", "\n" + "\n".join(line[shift:] for line in fence.group(2).split("\n"))))
                item = item if shift >= self.ITEM_INDENT else None
                end = fence.end()
        keys = [(kind, words(text_)) for kind, text_ in self.blocks]
        self.kinds = defaultdict(set)
        for kind, key in keys:
            self.kinds[key].add(kind)
        self.bold = {words(text_) for kind, text_ in self.blocks if kind == "абзац" and text_.startswith("**")}
        self.joined = " ¶ ".join(key for _, key in keys)
        self.flat = " " + " ".join(key for _, key in keys) + " "
        # Блоки по месту в flat: (начало, конец, вид) — вид блоков, на которые лёг фрагмент epub.
        self.spans = []
        start = 1
        for kind, key in keys:
            self.spans.append((start, start + len(key), kind))
            start += len(key) + 1
        self.unspaced = defaultdict(set)
        for kind, key in keys:
            self.unspaced[key.replace(" ", "")].add(kind)
        # Строки из одних точек не сравниваются и здесь, как в epub (§142, §146): «...» — пропуск кода, «.......» —
        # разделитель файлов листинга; в epub они выброшены, и лишняя строка разбивала совпадение листинга подряд.
        self.code_blocks = [[code_line(line) for line in text_.split("\n")
                             if code_line(line) and not DOTS.fullmatch(code_line(line))]
                            for kind, text_ in self.blocks if kind == "код"]
        self.code_lines = Counter(line for block in self.code_blocks for line in block)
        self.code_texts = ["".join(block) for block in self.code_blocks]
        self.inline = defaultdict(list)
        self.emphasis = defaultdict(list)
        for kind, text_ in self.blocks:
            if kind in ("абзац", "пункт"):
                self.inline[words(text_)].append("".join(code_line(code) for code in re.findall(r"`([^`]+)`", text_)))
                plain = re.sub(r"`[^`]*`", lambda code: code.group(0).replace("*", " "), text_)
                plain = plain.replace("\\\\", " ").replace("\\*", " ")
                self.emphasis[words(text_)].append(words(" ".join(re.findall(r"\*{1,2}([^*\n]+?)\*{1,2}", plain))))

    def kinds_at(self, start, end):
        """Виды блоков, на которые ложится отрезок flat [start, end)."""
        return {kind for span_start, span_end, kind in self.spans if span_start < end and span_end > start + 1}


def judge_code(lines, md):
    if any(block[start:start + len(lines)] == lines for block in md.code_blocks
           for start in range(len(block) - len(lines) + 1)):
        return "верно", ""
    if any("".join(lines) in text for text in md.code_texts):
        return FORMATTING, lines[0]
    if all(md.code_lines[line] for line in lines):
        return "разбит или перемешан", lines[0]
    missing = [line for line in lines if not md.code_lines[line]]
    as_text = [line for line in missing if words(line) and " " + words(line) + " " in md.flat]
    verdict = "строки не кодом" if len(as_text) == len(missing) else "строки потеряны"
    return verdict, f"{len(missing)} из {len(lines)}: {missing[0]}"


def judge_text(kind, key, md):
    found = md.kinds.get(key, set())
    if kind in found:
        return "верно"
    if kind == "заголовок" and key in md.bold:
        return "жирным абзацем (нет закладки)"
    if kind in md.unspaced.get(key.replace(" ", ""), set()):
        return FORMATTING
    if found:
        return "другим блоком: " + "/".join(sorted(found))
    starts = [found_.start() for found_ in re.finditer(re.escape(" " + key) + "(?= )", md.flat)]
    if any(md.kinds_at(start, start + 1 + len(key)) == {kind} for start in starts):
        return FORMATTING
    if md.flat.find(" " + key) >= 0:
        return "склеен с соседним" if md.joined.find(key) >= 0 else "разорван"
    present = sum(1 for word in key.split() if " " + word + " " in md.flat)
    return "искажён" if present >= DISTORTED_SHARE * len(key.split()) else "потерян"


def compare(epub, md, result, cases):
    def note(kind, verdict, page, zone, text):
        result[zone][kind][verdict] += 1
        if verdict != "верно":
            cases[f"{zone} | {kind} | {verdict}"].append(f"{page}: {text}")

    for kind, text, codes, emphasis, page, zone in epub.blocks:
        if kind == "код":
            # Строка из одних точек — разделитель файлов в листинге epub; в PDF это линия, не текст (§142).
            lines = [code_line(line) for line in text.split("\n") if code_line(line) and not DOTS.fullmatch(code_line(line))]
            if lines:
                verdict, detail = judge_code(lines, md)
                note(kind, verdict, page, zone, detail)
            continue
        key = words(text)
        if len(key.split()) < (1 if kind == "заголовок" else MIN_WORDS):
            continue
        verdict = judge_text(kind, key, md)
        note(kind, verdict, page, zone, text.strip())
        if kind in ("абзац", "пункт") and verdict == "верно" and codes:
            note("код в строке", "верно" if "".join(codes) in md.inline.get(key, []) else "не совпал", page, zone,
                 text.strip())
        found = md.emphasis.get(key, [""])
        if kind in ("абзац", "пункт") and verdict == "верно" and (emphasis or any(found)):
            note("выделение", "верно" if words(" ".join(emphasis)) in found else "не совпало", page, zone, text.strip())


def report(result, pages):
    for zone in sorted(result, key=lambda name: name != TARGET_ZONE):
        errors = sum(count for kinds in result[zone].values() for verdict, count in kinds.items()
                     if verdict not in NOT_ERRORS)
        tail = f" — ошибок {errors}, на 100 страниц {100 * errors / pages:.1f}" if zone == TARGET_ZONE else f" — ошибок {errors}"
        print(f"\n== {zone}{tail} (в цель {'входит' if zone == TARGET_ZONE else 'не входит'})")
        for kind, verdicts in sorted(result[zone].items()):
            right = verdicts.get("верно", 0)
            wrong = ", ".join(f"{verdict} {count}" for verdict, count in verdicts.most_common() if verdict != "верно")
            print(f"  {kind}: верно {right}" + (f"; {wrong}" if wrong else ""))


def main():
    args = sys.argv[1:]
    cases_file = None
    if "--cases" in args:
        index = args.index("--cases")
        cases_file = args[index + 1]
        del args[index:index + 2]
    if len(args) < 3:
        sys.exit(__doc__)
    epub_path, pages, pairs = args[0], int(args[1]), args[2:]
    result = defaultdict(lambda: defaultdict(Counter))
    cases = defaultdict(list)
    for pair in pairs:
        md_path, parts = pair.split("=", 1)
        compare(Epub(epub_path, parts), Markdown(md_path), result, cases)
    report(result, pages)
    if cases_file:
        json.dump(cases, open(cases_file, "w", encoding="utf-8"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    main()
