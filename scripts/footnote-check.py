#!/usr/bin/env python3
"""Мера сносок без эталона (§150): согласованность ссылок и примечаний в Markdown разбора.

Запуск из корня проекта:
  python3 scripts/footnote-check.py <файл .md> <страниц PDF> [<файл .md> ...]
Только стандартная библиотека Python.

Книги со сносками в библиотеке (Dynowski) epub не имеют — мерить по эталону не на чем. Проверяется внутренняя
согласованность: ссылки — против ближайшего следующего списка примечаний (примечания подряд — в конце главы или внизу
страницы; деление на главы по заголовкам не берётся — заголовки сами бывают с ошибками):
- ссылка `[^N]` без примечания `[^N]: …` в своём списке — «ссылка без примечания»;
- примечание без ссылки — «примечание без ссылки»;
- номера списка — не подряд — «пропуск номера»;
- цифра, приклеенная к знаку препинания, закрывающей кавычке или скобке после слова из строчных букв
  («architecture.3», «programming,7», «business”11») — «цифра у слова»: ссылка, не узнанная как ссылка; номер версии
  («NIO.2», «M.49»), сокращение («p.1»), имя из кода («expression1») — не она; цифра прямо за словом («record1») от
  имени не отличается — не считается (мера — нижняя оценка).
Ошибки — на 100 страниц PDF (второй аргумент — страниц), с примерами.
"""
import re
import sys
from collections import Counter, defaultdict

REFERENCE = re.compile(r"\[\^(\d+)\](?!:)")
NOTE = re.compile(r"^\[\^(\d+)\]:", re.M)
GLUED = re.compile(r"[a-z]{2}[.,;:!?”’)](\d{1,2})(?=[\s,.;:]|$)")
EXAMPLES = 5


def check(path, errors, examples):
    """Ссылки — к ближайшему следующему списку примечаний (примечания подряд): в конце главы или внизу страницы."""
    text = open(path, encoding="utf-8").read()
    text = re.sub(r"```.*?```", "", text, flags=re.S)
    text = re.sub(r"`[^`\n]*`", " ", text)
    totals = Counter()
    references, notes, place = [], [], ""
    for block in [part for part in re.split(r"\n\s*\n", text) if part.strip()]:
        heading = re.match(r"#{1,6} (.*)", block)
        place = heading.group(1)[:50] if heading else place
        found = NOTE.match(block)
        if found:
            notes.append(int(found.group(1)))
            continue
        if notes:
            close(references, notes, place, errors, examples)
            references, notes = [], []
        references.extend(REFERENCE.findall(block))
        for match in GLUED.finditer(block):
            start = max(0, match.start() - 40)
            note(errors, examples, "цифра у слова", f"{place}: …{block[start:match.end()].replace(chr(10), ' ')}")
        totals["ссылок"] += len(REFERENCE.findall(block))
    close(references, notes, place, errors, examples)
    totals["примечаний"] = len(NOTE.findall(text))
    return totals


def close(references, notes, place, errors, examples):
    """Ссылки перед списком примечаний — против номеров списка."""
    numbers = {str(number) for number in notes}
    for missing in sorted(set(references) - numbers, key=int):
        note(errors, examples, "ссылка без примечания", f"{place}: [^{missing}]")
    for lonely in sorted(numbers - set(references), key=int):
        note(errors, examples, "примечание без ссылки", f"{place}: [^{lonely}]")
    if notes and notes != list(range(notes[0], notes[0] + len(notes))):
        note(errors, examples, "пропуск номера", f"{place}: {notes[:12]}")


def note(errors, examples, kind, detail):
    errors[kind] += 1
    if len(examples[kind]) < EXAMPLES:
        examples[kind].append(detail)


def main():
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    pages = int(sys.argv[2])
    errors, examples, totals = Counter(), defaultdict(list), Counter()
    for path in [sys.argv[1]] + sys.argv[3:]:
        totals.update(check(path, errors, examples))
    count = sum(errors.values())
    print(f"ссылок {totals['ссылок']}, примечаний {totals['примечаний']}; ошибок {count}, "
          f"на 100 страниц {100 * count / pages:.1f}")
    for kind, value in errors.most_common():
        print(f"  {kind}: {value}")
        for example in examples[kind]:
            print(f"    {example}")


if __name__ == "__main__":
    main()
