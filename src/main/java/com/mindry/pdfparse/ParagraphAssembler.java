package com.mindry.pdfparse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Текст страниц по профилю книги ({@link BookProfile}) — обязательные объекты нового разбора (правила разбора PDF §0):
 * заголовки ({@link HeadingFinder}, §141) — строкой Markdown {@code #} нужного уровня, и абзацы. Строки основного
 * текста ({@link TextLine#isBody}) складываются в абзацы; новый абзац начинается:
 * <ul>
 *   <li>на той же странице — если промежуток между линиями строк больше границы абзаца профиля;</li>
 *   <li>на следующей странице (промежутка не видно) — если первое слово новой страницы поместилось бы в конце последней
 *   строки предыдущей (до правого края колонки, через пробел): строку оборвали не по ширине — абзац кончился; или если
 *   последняя строка кончается знаком конца предложения {@link #SENTENCE_END}. Проверено на 6986 парах строк Mughal
 *   внутри страниц, где ответ известен по промежутку (§140): склеек 0, разрывов 5 % продолжений.</li>
 * </ul>
 * Строка кода на шаге строк под строкой абзаца (не дальше {@link #LINE_PITCH_TOLERANCE} шага) — код внутри абзаца
 * («wizard.pandorasbox.», «Integer.MAX_VALUE.»), абзац продолжается; блок кода отделён промежутком (Mughal: 41 pt против
 * шага 21, §140). Моноширинные куски в абзацах и заголовках — кодом в строке {@code `…`}, выделенные (курсив, жирный)
 * — {@code *…*} ({@link TextLine#markdown}, §144): в абзаце выделено всё не основным стилем книги, в заголовке — не
 * стилем самого заголовка (жирный заголовок не выделяется целиком).
 * <p>Блок кода (§142): строки кода подряд — блок {@code ```}; строка — по столбцам моноширинных букв от левого края кода
 * ({@link TextLine#codeText}); промежуток в два шага строк кода и больше — пустые строки листинга; блок продолжается на
 * следующей странице, если страница кончилась кодом и следующая им начинается (листинг через переход страницы).
 * Пояснения сбоку листинга ({@link CodeNotes}, §185) вынимаются из строк страницы до сборки и выводятся под блоком кода
 * списком «- `строка` — пояснение» (строка неясна — «- пояснение»).
 * Остальные строки (подписи, врезки мельче текста, таблицы — артефакты, следующие срезы) выводятся построчно, отдельными
 * блоками, разметкой Markdown от стиля самой строки (код, выделение, ссылки на сноски — §150);
 * они отделяют абзацы друг от друга. Колонтитулы и номера страниц профиля и строки, целиком
 * совпавшие с шаблоном мусора, убираются. Перенос по слогам (дефис U+2010 или мягкий перенос в конце строки перед
 * строчной буквой) склеивается без дефиса (правила разбора Р3); дефис «-» в конце строки перед строчной буквой — дефис
 * слова («top-level»): строки склеиваются без пробела, дефис остаётся.
 * <p>Списки (§145): строка с маркером ({@link ListMarker}) начинает пункт — {@code - текст} или {@code 1. текст}; край
 * текста пункта — где текст начался после маркера. Знак — пункт, если строка с отступом от края колонки; номер — если
 * продолжает нумерацию и строка с отступом или начинает новый блок ({@link #startsBlock}); метка «(1)» — если строка
 * начинает новый блок (перенос «… in (3) is explicitly» — не пункт). Строка основного текста на краю текста пункта —
 * продолжение: без промежутка абзаца — тот же абзац, с промежутком — новый абзац пункта; строка кода, сдвинутая на отступ
 * пункта (край кода плюс отступ текста пункта от края колонки) — код пункта. Край текста правее края открытого пункта —
 * вложенный пункт, с маркером или без (в Markdown — {@code -}); пункт без маркера на том же краю после короткой строки —
 * следующий пункт. Строка основного текста ни на одном краю открытых пунктов (на краю колонки), код без сдвига, заголовок
 * закрывают пункты. Абзацы и код пункта в Markdown сдвинуты на ширину маркера — так они принадлежат пункту по CommonMark.
 */
public final class ParagraphAssembler {

    private static final char SYLLABLE_HYPHEN = '\u2010';
    private static final char SOFT_HYPHEN = '\u00AD';
    private static final char HYPHEN = '-';
    private static final char CODE_QUOTE = '`';
    private static final char EMPHASIS_MARK = '*';
    private static final char ESCAPE = '\\';
    private static final String FENCE = "```";
    /**
     * Пустых строк в листинге больше — листинг кончился (§148): пустая строка листинга Boyarsky — 2 шага кода, соседние
     * листинги Mughal — от 3 шагов.
     */
    private static final int MAX_BLANK_LINES = 1;
    /** Строка из одних знаков без букв и цифр — разделитель («//______», «-------»), не перенос. */
    private static final Pattern SEPARATOR = Pattern.compile("[^\\p{L}\\p{N}]+");
    /** Номер примечания — первое слово его строки (§150). */
    private static final Pattern NOTE_NUMBER = Pattern.compile("\\d{1,3}");
    /** Номер строки листинга в её начале («19:»). */
    private static final Pattern LINE_NUMBER = Pattern.compile("\\s*\\d+:");
    /** Перенос строки кода после этих знаков — без пробела. */
    private static final String DASHES = "-\u2010\u2013\u2014";
    /** Строка не дальше стольких шагов строк от предыдущей стоит на шаге строк (как в профиле, {@link ProfileBuilder}). */
    private static final float LINE_PITCH_TOLERANCE = 1.15f;
    /** Глубже шести уровней заголовков в Markdown нет. */
    private static final int MAX_LEVEL = 6;
    /** Последняя строка страницы, кончающаяся одним из этих знаков, не продолжается на следующей. */
    private static final String SENTENCE_END = ".:!?";
    /** Строка не дальше стольких пробелов от края текста пункта стоит на нём. */
    private static final float ITEM_EDGE_SPACES = 1.5f;
    /** Маркер в Markdown знака, метки и пункта без маркера в книге (вложенный список без знаков, epub {@code ul.none}). */
    private static final String BULLET = "-";

    /** Профиль книги. */
    private final BookProfile book;
    /** Профиль текущей страницы ({@link BookProfile#at}): величины вёрстки — от её основного размера (§147). */
    private BookProfile profile;
    private final List<String> blocks = new ArrayList<>();
    /** Страница каждого блока ({@link #block}) — для пометки «сноска без текста» ({@link MissingNotes}, §181). */
    private final List<Integer> pages = new ArrayList<>();
    private final StringBuilder paragraph = new StringBuilder();
    private final List<String> other = new ArrayList<>();
    private final List<String> code = new ArrayList<>();
    /** Открытые пункты списка, от внешнего к вложенному. */
    private final List<Item> items = new ArrayList<>();
    /** Число открытых пунктов, когда начат текущий абзац. */
    private int paragraphLevel;
    /** Размер текста открытого примечания (§150); примечания нет — 0. */
    private float noteSize;
    /** Левый край номера открытого примечания: строки его текста — правее. */
    private float noteLeft;
    /** Номер последнего примечания: следующее — со следующим номером или с 1 (новая глава). */
    private int lastNote;
    /** Сдвиг открытого блока кода в Markdown (код пункта) — в пробелах. */
    private int codeIndent;
    /**
     * Отступ строк открытого блока кода от края кода страницы (код пункта) — в пунктах: от первой строки блока, её столбец
     * — от края кода плюс отступ пункта, округлённо; сетка столбцов — от её точного места (край текста пункта неточен на
     * долю буквы — сетка не съезжает).
     */
    private float codeShift;
    private int lastPage;
    private TextLine last;
    /** Пояснения сбоку листинга текущей страницы по строкам кода ({@link CodeNotes}, §185). */
    private Map<TextLine, List<CodeNotes.Note>> codeNotes = Map.of();
    /** Пояснения строк открытого блока кода — выводятся списком под ним ({@link #flushCode}). */
    private final List<CodeNotes.Note> openNotes = new ArrayList<>();

    private ParagraphAssembler(BookProfile book) {
        this.book = book;
        this.profile = book;
    }

    /**
     * @param pages   страницы фрагмента по порядку
     * @param book    профиль книги; каждая страница — по своему основному размеру ({@link PageBody}, §147)
     * @param junk    шаблоны строк-мусора (водяные знаки, служебные надписи): строка, совпавшая целиком, убирается
     * @return текст Markdown: блоки через пустую строку
     */
    public static String markdown(List<PageText> pages, BookProfile book, List<Pattern> junk) {
        ParagraphAssembler assembler = new ParagraphAssembler(book);
        List<Float> bodySizes = PageBody.of(pages, book.text().bodySize());
        for (int number = 0; number < pages.size(); number++) {
            PageText page = pages.get(number);
            BookProfile profile = book.at(bodySizes.get(number));
            assembler.profile = profile;
            float wordSpace = profile.text().wordSpace();
            List<TextLine> kept = RaisedNumbers.join(page.lines().stream().filter(line -> {
                String edge = Edges.key(line, page.height());
                String styleEdge = Edges.styleKey(line, page.lines(), page.height());
                String text = line.text(wordSpace);
                return (edge == null || !profile.edgeLines().contains(edge))
                        && (styleEdge == null || !profile.edgeLines().contains(styleEdge))
                        && junk.stream().noneMatch(pattern -> pattern.matcher(text).matches());
            }).toList());
            // Пояснения сбоку листинга (§185) — из строк кода; выводятся списком под блоком кода.
            CodeNotes.Split split = CodeNotes.split(kept, profile.text().bodyStyle(), wordSpace);
            kept = split.lines();
            assembler.codeNotes = split.notes();
            List<HeadingFinder.Heading> headings = HeadingFinder.find(
                    new PageText(page.number(), page.height(), kept, page.bookmarks()), profile);
            List<Artifact> artifacts = new ArrayList<>(page.artifacts());
            int index = 0;
            for (HeadingFinder.Heading heading : headings) {
                for (; index < heading.first(); index++) {
                    assembler.artifactsAbove(page.number(), kept.get(index), artifacts);
                    assembler.add(page.number(), kept.get(index));
                }
                assembler.artifactsAbove(page.number(), kept.get(heading.first()), artifacts);
                assembler.heading(page.number(), kept.subList(heading.first(), heading.last() + 1), heading.level());
                index = heading.last() + 1;
            }
            for (; index < kept.size(); index++) {
                assembler.artifactsAbove(page.number(), kept.get(index), artifacts);
                assembler.add(page.number(), kept.get(index));
            }
            artifacts.forEach(artifact -> assembler.artifact(page.number(), artifact));
        }
        assembler.flushAll();
        return String.join("\n\n", MissingNotes.mark(assembler.blocks, assembler.pages)) + "\n";
    }

    /** Артефакты страницы выше строки {@code line} — пометками на своих местах; выведенные убираются из списка. */
    private void artifactsAbove(int page, TextLine line, List<Artifact> artifacts) {
        while (!artifacts.isEmpty() && artifacts.getFirst().area().top() < line.top()) {
            artifact(page, artifacts.removeFirst());
        }
    }

    /**
     * Артефакт (§156) — распознанным текстом (таблица с сеткой, §158) или пометкой «проверить» отдельным блоком и
     * картинкой под ней (§175), как пометки прежнего разбора (§90): «Следующая» в
     * редакторе выделяет её и открывает страницу в «Оригинале»; абзац, код и список перед ней кончаются.
     */
    private void artifact(int page, Artifact artifact) {
        flushAll();
        items.clear();
        if (!artifact.markdown().isEmpty()) {
            block(artifact.markdown());
            return;
        }
        block("<!-- проверить: стр. " + page + " — " + artifact.kind() + ": «" + artifact.quote() + "» -->");
        // Под пометкой — картинка артефакта (§175): её видно в предпросмотре.
        if (artifact.figure() > 0) {
            block("![](" + BookParser.FIGURE_LINK + artifact.figure() + ")");
        }
    }

    /** Заголовок — отдельным блоком {@code #}… уровня, строки — через пробел; абзац перед ним кончается. */
    private void heading(int page, List<TextLine> lines, int level) {
        flushAll();
        items.clear();
        StringBuilder text = new StringBuilder("#".repeat(Math.min(level, MAX_LEVEL)));
        lines.forEach(line -> text.append(' ').append(line.headingMarkdown(profile.text().wordSpace())));
        lastPage = page;
        block(text.toString());
        last = lines.getLast();
    }

    private void add(int page, TextLine line) {
        BookProfile.Text text = profile.text();
        boolean inlineCode = line.isCode() && !paragraph.isEmpty() && page == lastPage
                && line.bottom() - last.bottom() <= LINE_PITCH_TOLERANCE * text.linePitch();
        Optional<Integer> note = noteNumber(line);
        if (note.isEmpty() && noteSize > 0 && !continuesNote(page, line)) {
            flushParagraph();
        }
        Optional<ListMarker> marker = ListMarker.of(line, text).filter(found -> startsItem(page, found));
        if (note.isPresent()) {
            startNote(line, note.get());
        } else if (noteSize > 0) {
            append(line.markdown(text.wordSpace(), line.style(), line.textSize()));
        } else if (marker.isPresent()) {
            ListMarker found = marker.get();
            startItem(found.content(), found.text().left(), found.kind(), found.word(), line.left());
        } else if (!inlineCode && line.isBody(text.bodySize()) && startsPlainItem(page, line)) {
            startItem(line, line.left(), ListMarker.Kind.PLAIN, null, line.left());
        } else if (line.isBody(text.bodySize()) || inlineCode) {
            flushOther();
            flushCode();
            if (!inlineCode) {
                keepItemsAt(page, line);
            }
            if (!paragraph.isEmpty() && (paragraphLevel != items.size() || !continues(page, line))) {
                flushParagraph();
            }
            String markdown = line.markdown(text.wordSpace(), text.bodyStyle(), text.bodySize());
            if (paragraph.isEmpty()) {
                paragraph.append(" ".repeat(indent())).append(markdown);
                paragraphLevel = items.size();
            } else {
                append(markdown);
            }
        } else if (line.isCode()) {
            flushParagraph();
            flushOther();
            addItemCode(page, line);
        } else {
            flushParagraph();
            flushCode();
            if (!other.isEmpty() && (page != lastPage || line.bottom() - last.bottom() > text.paragraphBreak())) {
                flushOther();
            }
            other.add(line.markdown(text.wordSpace(), line.style(), line.textSize()));
        }
        lastPage = page;
        last = line;
        openNotes.addAll(codeNotes.getOrDefault(line, List.of()));
    }

    /**
     * @return номер примечания (§150), если строка — его начало: строка мельче основного текста книги (не страницы:
     *         страница из одних примечаний — основной размер их), её первое слово — число,
     *         набранное другим стилем, чем остальная строка (Dynowski: номер — DejaVuSans, текст — DejaVuMathTeXGyre),
     *         и номер продолжает нумерацию — 1 или следующий за предыдущим примечанием
     */
    private Optional<Integer> noteNumber(TextLine line) {
        float wordSpace = profile.text().wordSpace();
        String word = line.firstWord(wordSpace);
        if (line.isCode() || line.textSize() >= book.text().bodySize() || !NOTE_NUMBER.matcher(word).matches()) {
            return Optional.empty();
        }
        int number = Integer.parseInt(word);
        return line.withoutFirstWord(wordSpace)
                .filter(rest -> !TextLine.styleOf(line.glyphs().getFirst()).equals(rest.style()))
                .filter(rest -> number == 1 || number == lastNote + 1)
                .map(rest -> number);
    }

    /** Примечание: блок {@code [^N]: текст}; текст — строка без номера, выделение — от стиля самого примечания. */
    private void startNote(TextLine line, int number) {
        flushAll();
        items.clear();
        TextLine rest = line.withoutFirstWord(profile.text().wordSpace()).orElseThrow();
        paragraph.append("[^").append(number).append("]: ")
                .append(rest.markdown(profile.text().wordSpace(), rest.style(), rest.textSize()));
        paragraphLevel = 0;
        noteSize = line.textSize();
        noteLeft = line.left();
        lastNote = number;
    }

    /**
     * @return строка — продолжение открытого примечания: не код, того же размера, правее его номера, на той же странице
     *         без промежутка абзаца или на следующей странице
     */
    private boolean continuesNote(int page, TextLine line) {
        boolean near = page == lastPage ? line.bottom() - last.bottom() <= profile.text().paragraphBreak()
                : page == lastPage + 1;
        return !line.isCode() && line.textSize() == noteSize && line.left() > noteLeft + edgeTolerance() && near;
    }

    /**
     * @return маркер начинает пункт: знак — строка с отступом от края колонки; номер — продолжает нумерацию соседнего
     *         пункта (тот же край текста) и строка с отступом, или у пункта есть соседний (номера, выровненные вправо:
     *         «10.» у края колонки), или строка начинает новый блок; метка — строка начинает новый блок или открыта
     *         метка у того же края (предыдущий пункт кончился полной строкой)
     */
    private boolean startsItem(int page, ListMarker marker) {
        boolean indented = marker.line().left() > profile.column(page).left() + edgeTolerance();
        Item sibling = sibling(marker.text().left());
        return switch (marker.kind()) {
            case BULLET -> indented;
            case NUMBER -> marker.follows(sibling == null ? null : sibling.word())
                    && (indented || sibling != null || startsBlock(page, marker.line()));
            case LABEL -> startsBlock(page, marker.line()) || items.stream().anyMatch(item ->
                    item.kind() == ListMarker.Kind.LABEL
                    && Math.abs(item.markerLeft() - marker.line().left()) <= edgeTolerance());
            case PLAIN -> false;
        };
    }

    /**
     * @return строка без маркера начинает вложенный пункт: правее края текста открытого пункта (не пункта с меткой: у
     *         него строка, начатая кодом, — продолжение); или следующий пункт без маркера: на его краю, а предыдущая
     *         строка короткая (новый блок)
     */
    private boolean startsPlainItem(int page, TextLine line) {
        if (items.isEmpty()) {
            return false;
        }
        Item open = items.getLast();
        return open.kind() != ListMarker.Kind.LABEL && line.left() > open.textLeft() + edgeTolerance()
                || open.kind() == ListMarker.Kind.PLAIN && Math.abs(line.left() - open.textLeft()) <= edgeTolerance()
                && startsBlock(page, line);
    }

    /** @return открытый пункт с этим краем текста (соседний для нового пункта); нет — {@code null} */
    private Item sibling(float textLeft) {
        for (int index = items.size() - 1; index >= 0; index--) {
            Item item = items.get(index);
            if (Math.abs(item.textLeft() - textLeft) <= edgeTolerance()) {
                return item;
            }
            if (item.textLeft() < textLeft) {
                return null;
            }
        }
        return null;
    }

    /**
     * Пункт списка: абзац, начатый маркером. Закрываются пункты с краем текста правее нового и соседний (тот же край);
     * открытый пункт с краем левее — внешний, новый пункт вложен в него.
     *
     * @param content    текст пункта
     * @param textLeft   край текста пункта
     * @param kind       вид маркера ({@link ListMarker.Kind#PLAIN} — пункт без маркера)
     * @param word       маркер, как в книге; без маркера — {@code null}
     * @param markerLeft левый край маркера (строки)
     */
    private void startItem(TextLine content, float textLeft, ListMarker.Kind kind, String word, float markerLeft) {
        flushAll();
        while (!items.isEmpty() && items.getLast().textLeft() >= textLeft - edgeTolerance()) {
            items.removeLast();
        }
        int prefix = indent();
        String marker = kind == ListMarker.Kind.NUMBER ? word : BULLET;
        items.add(new Item(textLeft, markerLeft, prefix + marker.length() + 1, kind, word));
        BookProfile.Text text = profile.text();
        paragraph.append(" ".repeat(prefix)).append(marker).append(' ')
                .append(content.markdown(text.wordSpace(), text.bodyStyle(), text.bodySize()));
        paragraphLevel = items.size();
    }

    /**
     * @return строка начинает новый блок, а не продолжает абзац: абзаца нет (перед ней заголовок, код, подпись), промежуток
     *         абзаца или переход страницы без переноса ({@link #continues}), или предыдущая строка на той же странице
     *         короткая — первое слово строки поместилось бы в её конце
     */
    private boolean startsBlock(int page, TextLine line) {
        return paragraph.isEmpty() || !continues(page, line) || page == lastPage && !wrapped(line);
    }

    /** @return первое слово строки не поместилось бы в конце предыдущей строки (до правого края колонки, через пробел) */
    private boolean wrapped(TextLine line) {
        BookProfile.Text text = profile.text();
        return last.right() + text.wordSpace() + line.firstWordWidth(text.wordSpace()) > profile.column(lastPage).right();
    }

    /**
     * Открытыми остаются пункты до того, на чьём краю текста стоит строка, или того, у которого строка — висячее
     * продолжение (правее маркера и края колонки, левее края текста первой строки: «(1)–(3) A non-fair…» и «tained.» на
     * общем отступе пунктов); такого нет — закрываются все: строка на краю колонки закрывает и пункт с меткой левее края
     * («(13)» на 34,1). Строка продолжения, начатая не кодом, задаёт край текста пункта (у метки
     * «(4)» текст первой строки — 56,5, продолжения — 60,5; строка, начатая кодом, — на 63,5).
     */
    private void keepItemsAt(int page, TextLine line) {
        float left = line.left();
        float columnLeft = profile.column(page).left();
        while (!items.isEmpty()) {
            Item item = items.getLast();
            boolean onEdge = Math.abs(item.textLeft() - left) <= edgeTolerance();
            boolean hanging = left > Math.max(item.markerLeft(), columnLeft) + edgeTolerance() && left < item.textLeft();
            if (onEdge || hanging) {
                if (!Fonts.isMono(line.glyphs().getFirst().font())) {
                    items.set(items.size() - 1, new Item(left, item.markerLeft(), item.indent(), item.kind(), item.word()));
                }
                return;
            }
            items.removeLast();
        }
    }

    /**
     * Строка кода: код пункта, если сдвинута на отступ открытого пункта (край кода плюс отступ края текста пункта от края
     * колонки); иначе пункты закрываются. Блок с другим сдвигом в Markdown — новый блок.
     */
    private void addItemCode(int page, TextLine line) {
        BookProfile.Column column = profile.column(page);
        float shift = items.isEmpty() ? 0 : items.getLast().textLeft() - column.left();
        if (line.left() < column.codeLeft() + shift - edgeTolerance()) {
            items.clear();
            shift = 0;
        }
        if (!code.isEmpty() && indent() != codeIndent) {
            flushCode();
        }
        codeIndent = indent();
        addCode(page, line, shift);
    }

    /**
     * @return строка листинга с номерами строк — перенос предыдущей (§148, Boyarsky: «19: … // 2025–02–» и «20T06:15»):
     *         у предыдущей номер строки («19:»), у этой нет, она начинается от края кода, не разделитель и её первое
     *         слово не поместилось бы в конце предыдущей строки (до правого края колонки). Без номеров строк перенос от
     *         новой строки не отличить (Mughal: строка комментария с отступом и следующая строка от края — две строки),
     *         строки не склеиваются
     */
    private boolean wraps(int page, TextLine line) {
        BookProfile.Column column = profile.column(page);
        float wordSpace = profile.text().wordSpace();
        String text = line.text(wordSpace);
        boolean atCodeEdge = Math.abs(line.left() - (column.codeLeft() + codeShift)) <= profile.code().charWidth() / 2;
        boolean notFit = last.right() + wordSpace + line.firstWordWidth(wordSpace) > column.right();
        boolean unnumbered = LINE_NUMBER.matcher(code.getLast()).lookingAt() && !LINE_NUMBER.matcher(text).lookingAt();
        return atCodeEdge && notFit && unnumbered && !SEPARATOR.matcher(text.strip()).matches();
    }

    /** @return сдвиг текста открытого пункта в Markdown — в пробелах; пунктов нет — 0 */
    private int indent() {
        return items.isEmpty() ? 0 : items.getLast().indent();
    }

    private float edgeTolerance() {
        return ITEM_EDGE_SPACES * profile.text().wordSpace();
    }

    /**
     * Строка листинга: продолжает открытый блок на той же странице (пустых строк между ними — промежуток в шагах кода — не
     * больше {@link #MAX_BLANK_LINES}, §148: граница абзаца текста для кода не мерило — Boyarsky: пустая строка листинга
     * 27 при границе 21,25) или на следующей (страница кончилась этим блоком); иначе — новый блок. Перенос длинной строки
     * в листинге с номерами строк ({@link #wraps}) — к предыдущей строке: через пробел, после дефиса или тире — без.
     * {@code shift} — отступ пункта (код пункта; вне пункта — 0), сетка нового блока — {@link #codeShift}.
     */
    private void addCode(int page, TextLine line, float shift) {
        if (!code.isEmpty() && page == lastPage) {
            int blanks = Math.round((line.bottom() - last.bottom()) / profile.code().linePitch()) - 1;
            if (blanks > MAX_BLANK_LINES) {
                flushCode();
            } else if (wraps(page, line)) {
                String previous = code.removeLast();
                String rest = line.text(profile.text().wordSpace()).strip();
                boolean dash = DASHES.indexOf(previous.charAt(previous.length() - 1)) >= 0;
                code.add(previous + (dash ? "" : " ") + rest);
                return;
            } else {
                code.addAll(Collections.nCopies(Math.max(0, blanks), ""));
            }
        } else if (!code.isEmpty() && page != lastPage + 1) {
            flushCode();
        }
        float codeLeft = profile.column(page).codeLeft();
        // Ширина буквы — этой строки (§173): листинг бывает набран другим размером, чем код книги в среднем.
        float charWidth = line.monoWidth().orElse(profile.code().charWidth());
        if (code.isEmpty()) {
            int column = Math.max(0, Math.round((line.left() - codeLeft - shift) / charWidth));
            codeShift = shift == 0 ? 0 : line.left() - column * charWidth - codeLeft;
        }
        code.add(line.codeText(codeLeft + codeShift, charWidth, profile.text().wordSpace()));
    }

    /**
     * @return строка продолжает абзац: на той же странице — без промежутка абзаца; на следующей — её первое слово не
     *         поместилось бы в последнюю строку, и та не кончается знаком конца предложения
     */
    private boolean continues(int page, TextLine line) {
        BookProfile.Text text = profile.text();
        if (page == lastPage) {
            return line.bottom() - last.bottom() <= text.paragraphBreak();
        }
        char end = paragraph.charAt(paragraph.length() - 1);
        return page == lastPage + 1 && wrapped(line) && SENTENCE_END.indexOf(end) < 0;
    }

    /**
     * Строка абзаца — к абзацу: через пробел; перенос по слогам — без дефиса и пробела, дефис слова — без пробела. Метки
     * кода и выделения не мешают: метка в конце абзаца и в начале строки пропускается. Слово кода, перенесённое через
     * конец строки («`module-`» и «`info`», «`Concur‐`» и «`rentMap`»), склеивается в один кусок кода (§142); выделение,
     * которое идёт через конец строки, — один кусок {@code *…*} и без переноса (§144); дефис слова между двумя кусками
     * выделения (дефис набран не курсивом и остался снаружи: «*self*-» и «*referential*») уходит внутрь куска. Дефис
     * в конце кода перед заглавной буквой кода в начале строки — один кусок кода: на стыке строчной и заглавной
     * («`Null-`» и «`PointerException`») — перенос имени (в именах Java дефиса нет), без дефиса; иначе («`META-`» и
     * «`INF`») — с дефисом (§145).
     */
    private void append(String line) {
        char closing = mark(paragraph);
        int hyphenAt = paragraph.length() - (closing == 0 ? 1 : 2);
        char ending = hyphenAt >= 0 ? paragraph.charAt(hyphenAt) : ' ';
        char opening = line.length() > 1 && (line.charAt(0) == CODE_QUOTE || line.charAt(0) == EMPHASIS_MARK)
                ? line.charAt(0) : 0;
        char next = line.charAt(opening == 0 ? 0 : 1);
        boolean wordGoesOn = Character.isLowerCase(next);
        boolean codeGoesOn = closing == CODE_QUOTE && opening == CODE_QUOTE && ending == HYPHEN
                && Character.isUpperCase(next);
        boolean nameGoesOn = codeGoesOn && hyphenAt > 0 && Character.isLowerCase(paragraph.charAt(hyphenAt - 1));
        boolean syllable = wordGoesOn && (ending == SYLLABLE_HYPHEN || ending == SOFT_HYPHEN) || nameGoesOn;
        boolean joined = syllable || (wordGoesOn || codeGoesOn) && ending == HYPHEN;
        if (syllable) {
            paragraph.deleteCharAt(hyphenAt);
        }
        String text = line;
        boolean hyphenOutside = joined && !syllable && closing == 0 && opening != 0
                && mark(paragraph.subSequence(0, hyphenAt)) == opening;
        if (hyphenOutside) {
            paragraph.deleteCharAt(hyphenAt - 1);
            text = line.substring(1);
        } else if (opening != 0 && mark(paragraph) == opening && (joined || opening == EMPHASIS_MARK)) {
            paragraph.setLength(paragraph.length() - 1);
            text = line.substring(1);
        }
        if (!joined && !paragraph.isEmpty()) {
            paragraph.append(' ');
        }
        paragraph.append(text);
    }

    /**
     * @return метка кода или выделения, которой кончается текст; звёздочка после нечётного числа обратных черт —
     *         экранированная, не метка ({@link TextLine#markdown}); нет — 0
     */
    private static char mark(CharSequence text) {
        int end = text.length() - 1;
        char last = end >= 0 ? text.charAt(end) : 0;
        int escapes = 0;
        while (end - escapes > 0 && text.charAt(end - escapes - 1) == ESCAPE) {
            escapes++;
        }
        return last == CODE_QUOTE || last == EMPHASIS_MARK && escapes % 2 == 0 ? last : 0;
    }

    /** Блок текста; его страница — последней строки, вошедшей в него ({@link #lastPage}). */
    private void block(String text) {
        blocks.add(text);
        pages.add(lastPage);
    }

    private void flushParagraph() {
        noteSize = 0;
        if (!paragraph.isEmpty()) {
            block(paragraph.toString());
            paragraph.setLength(0);
        }
    }

    private void flushAll() {
        flushParagraph();
        flushOther();
        flushCode();
    }

    private void flushCode() {
        if (!code.isEmpty()) {
            String prefix = " ".repeat(codeIndent);
            List<String> lines = new ArrayList<>(List.of(prefix + FENCE));
            code.forEach(line -> lines.add(line.isEmpty() ? line : prefix + line));
            lines.add(prefix + FENCE);
            block(String.join("\n", lines));
            code.clear();
        }
        if (!openNotes.isEmpty()) {
            block(String.join("\n", openNotes.stream().map(ParagraphAssembler::noteItem).toList()));
            openNotes.clear();
        }
    }

    /** @return пункт пояснения (§185): «- `строка кода` — текст», если строка ясна, иначе «- текст» (как у нынешнего, §87) */
    private static String noteItem(CodeNotes.Note note) {
        if (note.target() == null) {
            return BULLET + " " + note.text();
        }
        String line = note.target().indexOf(CODE_QUOTE) >= 0 ? "`` " + note.target() + " ``" : CODE_QUOTE + note.target()
                + CODE_QUOTE;
        return BULLET + " " + line + " \u2014 " + note.text();
    }

    private void flushOther() {
        if (!other.isEmpty()) {
            block(String.join("\n", other));
            other.clear();
        }
    }

    /**
     * Открытый пункт списка.
     *
     * @param textLeft   край текста пункта на странице
     * @param markerLeft левый край маркера
     * @param indent     сдвиг текста пункта в Markdown — в пробелах (сдвиг внешнего пункта плюс маркер с пробелом)
     * @param kind       вид маркера
     * @param word       маркер, как в книге (номер — для {@link ListMarker#follows}); без маркера — {@code null}
     */
    private record Item(float textLeft, float markerLeft, int indent, ListMarker.Kind kind, String word) {
    }
}
