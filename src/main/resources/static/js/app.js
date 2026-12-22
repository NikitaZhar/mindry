// Окно, которое страница просит открыть сразу (форма вернулась с ошибками): <body data-open-dialog="id окна">.
document.addEventListener('DOMContentLoaded', () => {
    const id = document.body.dataset.openDialog;
    if (id) {
        document.getElementById(id).showModal();
    }
});

// Форма с долгой обработкой (<form data-loading-dialog="id окна">): кнопка отправки выключается, окно формы
// закрывается и открывается окно «Идёт загрузка» — его нельзя закрыть клавишей Esc, пока страница не сменится.
document.addEventListener('submit', event => {
    const form = event.target;
    const loadingId = form.dataset.loadingDialog;
    if (!loadingId) {
        return;
    }
    form.querySelectorAll('button[type=submit]').forEach(button => button.disabled = true);
    form.closest('dialog')?.close();
    const loading = document.getElementById(loadingId);
    loading.addEventListener('cancel', cancel => cancel.preventDefault());
    loading.showModal();
});

// Окно «Добавить раздел»: переключатель режима (<input name="mode">) показывает блоки своего режима
// (data-mode — один режим или несколько через пробел). Поля скрытых блоков выключаются — они не уходят с формой.
document.addEventListener('change', event => {
    if (event.target.name !== 'mode') {
        return;
    }
    event.target.form.querySelectorAll('[data-mode]').forEach(part => {
        part.hidden = !part.dataset.mode.split(' ').includes(event.target.value);
    });
});

// Предпросмотр Markdown (<textarea data-preview="id блока" data-preview-url="…">): через полсекунды после
// последнего нажатия текст уходит на сервер, ответ — очищенный HTML — показывается в блоке предпросмотра.
//
// Синхронная прокрутка. Сервер ставит блокам предпросмотра номер их первой строки в тексте (data-line). Для каждого
// блока известна пара «высота строки в поле текста — высота блока в предпросмотре»; высота строки в поле меряется
// по невидимой копии поля той же ширины и шрифта, то есть с учётом переносов длинных строк. Между парами прокрутка
// пересчитывается по пропорции. Прокручивает другое окно только ведущее — то, что под мышью или с фокусом ввода:
// встречная прокрутка не передаётся, окна не раскачивают друг друга.
const PREVIEW_DELAY_MS = 500;
const ZERO_WIDTH_SPACE = '​';
const MIRRORED_STYLES = ['paddingTop', 'paddingRight', 'paddingBottom', 'paddingLeft',
    'fontFamily', 'fontSize', 'fontWeight', 'lineHeight', 'letterSpacing', 'tabSize'];

/** Высота каждой строки текста в поле (с учётом переносов) — по невидимой копии поля. */
function lineOffsets(editor) {
    const mirror = document.createElement('div');
    const style = getComputedStyle(editor);
    MIRRORED_STYLES.forEach(name => mirror.style[name] = style[name]);
    // Ширина — как у текста поля без полосы прокрутки (clientWidth), иначе переносы разойдутся.
    Object.assign(mirror.style, {position: 'absolute', visibility: 'hidden', top: '0', left: '-10000px',
        boxSizing: 'border-box', width: editor.clientWidth + 'px', border: '0',
        whiteSpace: 'pre-wrap', overflowWrap: 'break-word', height: 'auto'});
    editor.value.split('\n').forEach(line => {
        const row = document.createElement('div');
        row.textContent = line || ZERO_WIDTH_SPACE;
        mirror.appendChild(row);
    });
    document.body.appendChild(mirror);
    const paddingTop = parseFloat(style.paddingTop) || 0;
    const offsets = Array.from(mirror.children, row => row.offsetTop - paddingTop);
    mirror.remove();
    return offsets;
}

/** Пары «прокрутка поля — прокрутка предпросмотра», по возрастанию; первая — начало, последняя — конец. */
function anchors(editor, preview) {
    const offsets = lineOffsets(editor);
    const pairs = [[0, 0]];
    preview.querySelectorAll('[data-line]').forEach(block => {
        // Тексты сносок предпросмотр собирает в конец (section.footnotes), а в поле они стоят посреди текста:
        // такая пара тянула бы всё, что ниже в поле, к концу предпросмотра.
        if (block.closest('.footnotes')) {
            return;
        }
        const line = Number(block.dataset.line);
        if (line < offsets.length) {
            pairs.push([offsets[line], block.offsetTop]);
        }
    });
    pairs.push([Math.max(0, editor.scrollHeight - editor.clientHeight), Math.max(0, preview.scrollHeight - preview.clientHeight)]);
    pairs.sort((a, b) => a[0] - b[0]);
    for (let index = 1; index < pairs.length; index++) {   // предпросмотр не идёт назад
        pairs[index][1] = Math.max(pairs[index][1], pairs[index - 1][1]);
    }
    return pairs;
}

/** Значение по пропорции между соседними парами: from — индекс исходного окна в паре (0 — поле, 1 — предпросмотр). */
function mapScroll(pairs, value, from) {
    const to = 1 - from;
    for (let index = 1; index < pairs.length; index++) {
        const [a, b] = [pairs[index - 1], pairs[index]];
        if (value <= b[from]) {
            const span = b[from] - a[from];
            return span <= 0 ? a[to] : a[to] + (value - a[from]) / span * (b[to] - a[to]);
        }
    }
    return pairs[pairs.length - 1][to];
}

document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('textarea[data-preview]').forEach(editor => {
        const preview = document.getElementById(editor.dataset.preview);
        let pairs = [[0, 0], [0, 0]];
        let measured = '';
        let leader = editor;
        let timer;
        // Размеры, при которых мерились пары: окно с редактором открывается позже загрузки страницы, рисунки
        // догружаются и меняют высоту блоков — если размеры сменились, пары меряются заново перед прокруткой.
        const sizes = () => [editor.clientWidth, editor.scrollHeight, preview.clientWidth, preview.scrollHeight].join();
        const remeasure = () => {
            pairs = anchors(editor, preview);
            measured = sizes();
        };
        const sync = () => {
            if (editor.clientWidth && sizes() !== measured) {
                remeasure();
            }
            if (leader === editor) {
                preview.scrollTop = mapScroll(pairs, editor.scrollTop, 0);
            } else {
                editor.scrollTop = mapScroll(pairs, preview.scrollTop, 1);
            }
        };
        const refresh = () => fetch(editor.dataset.previewUrl, {
            method: 'POST',
            headers: {'Content-Type': 'text/plain;charset=UTF-8'},
            body: editor.value
        }).then(response => response.text()).then(html => {
            preview.innerHTML = html;
            // Рисунки меняют высоту блоков, когда загрузятся, — тогда пары меряются снова.
            preview.querySelectorAll('img').forEach(image => image.addEventListener('load', remeasure, {once: true}));
            remeasure();
            leader = editor;
            sync();
        });
        ['mouseenter', 'focus', 'keydown', 'wheel', 'touchstart'].forEach(name =>
            editor.addEventListener(name, () => leader = editor, {passive: true}));
        ['mouseenter', 'wheel', 'touchstart'].forEach(name =>
            preview.addEventListener(name, () => leader = preview, {passive: true}));
        editor.addEventListener('scroll', () => leader === editor && sync());
        preview.addEventListener('scroll', () => leader === preview && sync());
        // «Следующая» прокрутила поле к пометке (§163) — предпросмотр идёт за полем, даже если мышь была над ним.
        editor.addEventListener('preview-follow', () => {
            leader = editor;
            sync();
        });
        editor.addEventListener('input', () => {
            clearTimeout(timer);
            timer = setTimeout(refresh, PREVIEW_DELAY_MS);
        });
        window.addEventListener('resize', remeasure);
        if (editor.value) {
            refresh();
        }
    });
});

// Вопросы главы. Вопросы приходят с сервера (те, что пора повторить, или все); порядок вопросов и вариантов
// перемешивается. Ответ проверяется здесь и сразу записывается (коробка повторения), кроме разбора ошибок в конце —
// он только для закрепления. После закрытия окна страница обновляется: на кнопке — новое число «пора повторить».
const LETTERS = 'ABCDEFGHIJ';

function shuffled(items) {
    const copy = items.slice();
    for (let index = copy.length - 1; index > 0; index--) {
        const other = Math.floor(Math.random() * (index + 1));
        [copy[index], copy[other]] = [copy[other], copy[index]];
    }
    return copy;
}

function element(tag, className, text) {
    const node = document.createElement(tag);
    if (className) {
        node.className = className;
    }
    if (text !== undefined) {
        node.textContent = text;
    }
    return node;
}

/**
 * Текст вопроса узлами страницы (§252): обычный текст и блоки кода — строки между ``` и ```, как в Markdown. split с
 * группой в выражении возвращает по очереди текст и содержимое блока: нечётные части — код.
 */
function questionNodes(text) {
    return text.split(/```\w*\r?\n([\s\S]*?)\r?\n```/).map((part, number) => number % 2 === 1
        ? element('pre', 'question-code', part)
        : document.createTextNode(part.trim())).filter(node => node.textContent);
}

// Страница «Вопросы»: код в строках списка — тоже блоком.
document.addEventListener('DOMContentLoaded', () => document.querySelectorAll('.question-text')
    .forEach(line => line.replaceChildren(...questionNodes(line.textContent))));

function post(url, body, type) {
    return fetch(url, {method: 'POST', headers: type ? {'Content-Type': type} : {}, body: body});
}

document.addEventListener('DOMContentLoaded', () => {
    const dialog = document.getElementById('quiz-dialog');
    const openers = document.querySelectorAll('[data-quiz-open]');
    if (!dialog || !openers.length) {
        return;
    }
    const body = dialog.querySelector('.quiz-body');
    let cards = [];
    let index = 0;
    let score = 0;
    let mistakes = [];
    let review = false;
    let firstPass = '';         // счёт основного прохода: повтор ошибок его не меняет
    let recorded = false;
    let questionsUrl = '';

    function start(list, isReview) {
        // Содержимое вопроса приходит в card.item (QuizCard) — разворачивается в саму карточку; повтор ошибок
        // получает уже развёрнутые карточки, и разворот их не меняет.
        cards = shuffled(list).map(card => {
            const flat = card.item ? {...card.item, ...card, sectionTitle: card.item.section} : card;
            return {...flat, order: shuffled(flat.options.map((_, number) => number))};
        });
        index = 0;
        score = 0;
        mistakes = [];
        review = isReview;
        show();
    }

    function show() {
        body.replaceChildren();
        if (index >= cards.length) {
            finish();
            return;
        }
        const card = cards[index];
        const multiple = card.answer.length > 1;
        const status = element('div', 'quiz-status');
        status.append(element('span', '', (review ? 'Mistake review · ' : '') + 'Question ' + (index + 1) + ' of ' + cards.length),
            element('span', '', 'Score: ' + score + ' / ' + cards.length + ' (' + Math.round(score * 100 / cards.length) + '%)'));
        const bar = element('div', 'quiz-bar');
        const fill = element('div');
        fill.style.width = (index * 100 / cards.length) + '%';
        bar.append(fill);
        const chip = card.sectionId
            ? Object.assign(element('a', 'quiz-chip', card.sectionTitle),
                {href: dialog.dataset.sectionUrl + card.sectionId, target: '_blank', rel: 'noopener'})
            : element('span', 'quiz-chip', card.sectionTitle);
        const question = element('div', 'quiz-question');
        question.append(...questionNodes(card.question));
        const options = element('div', 'quiz-options');
        card.order.forEach((number, position) => {
            const label = element('label', 'quiz-option');
            const input = Object.assign(document.createElement('input'),
                {type: multiple ? 'checkbox' : 'radio', name: 'quiz-option', value: number});
            label.append(input, element('b', '', LETTERS[position] + '.'), element('span', '', card.options[number]));
            options.append(label);
        });
        const result = element('div', 'quiz-result');
        const buttons = element('div', 'actions');
        const check = element('button', '', 'Check answer');
        const next = element('button', 'secondary', 'Next');
        const restart = element('button', 'secondary', 'Restart');
        const close = element('button', 'secondary', 'Close');
        [check, next, restart, close].forEach(button => button.type = 'button');
        check.disabled = true;
        next.disabled = true;
        buttons.append(check, next, restart, close);
        body.append(status, bar, chip, question, options, result, buttons);

        const selected = () => Array.from(options.querySelectorAll('input:checked'), input => Number(input.value));
        options.addEventListener('change', () => check.disabled = selected().length !== card.answer.length);
        check.addEventListener('click', () => {
            const chosen = selected();
            const correct = chosen.length === card.answer.length && chosen.every(number => card.answer.includes(number));
            options.querySelectorAll('input').forEach(input => {
                const number = Number(input.value);
                input.disabled = true;
                if (card.answer.includes(number)) {
                    input.parentElement.classList.add('correct');
                } else if (chosen.includes(number)) {
                    input.parentElement.classList.add('wrong');
                }
            });
            if (correct) {
                score++;
            } else {
                mistakes.push(card);
            }
            if (!review) {
                recorded = true;
                post(dialog.dataset.answerUrl + card.id + '/answer?correct=' + correct);
            }
            result.append(element('p', correct ? 'verdict ok' : 'verdict fail', correct ? 'Correct.' : 'Incorrect.'),
                element('p', 'explanation', card.explanation));
            // Комментарий — закрыт (решение владельца 22.12, §243): поле открывает карандаш; есть комментарий —
            // у карандаша отметка и подсказка.
            const comment = Object.assign(element('textarea', 'quiz-comment'),
                {placeholder: 'Ваш комментарий к вопросу — сохраняется', value: card.comment || '', hidden: true});
            comment.addEventListener('change', () => {
                card.comment = comment.value;
                pencil.classList.toggle('filled', Boolean(comment.value.trim()));
                post(dialog.dataset.answerUrl + card.id + '/comment', comment.value, 'text/plain;charset=UTF-8');
            });
            const pencil = element('button', 'quiz-pencil' + (card.comment ? ' filled' : ''), '✎');
            pencil.type = 'button';
            pencil.title = card.comment ? 'Комментарий есть — открыть' : 'Комментарий к вопросу';
            pencil.setAttribute('aria-label', pencil.title);
            pencil.addEventListener('click', () => {
                comment.hidden = !comment.hidden;
                if (!comment.hidden) {
                    comment.focus();
                }
            });
            // Ошибку в вопросе видно после ответа: правка — в новой вкладке, прохождение не прерывается.
            const tools = element('div', 'quiz-tools');
            tools.append(pencil, Object.assign(element('a', 'quiz-edit', 'Изменить вопрос'),
                {href: questionsUrl + '?question=' + card.id + '#q-' + card.id, target: '_blank', rel: 'noopener'}));
            result.append(tools, comment);
            check.disabled = true;
            if (index + 1 === cards.length) {
                next.textContent = mistakes.length > 0 ? 'Review mistakes (' + mistakes.length + ')' : 'Finish';
            }
            next.disabled = false;
            next.focus();
        });
        next.addEventListener('click', () => {
            index++;
            show();
        });
        restart.addEventListener('click', () => start(cards, review));
        close.addEventListener('click', () => dialog.close());
    }

    /**
     * Конец прохода. Есть ошибки — сразу повтор ошибочных вопросов, пока на все не отвечено верно (решение владельца
     * 22.12, §246); повтор в базу не записывается: вопрос всё равно вернётся через 12 часов.
     */
    function finish() {
        if (!review) {
            firstPass = score + ' / ' + cards.length + ' (' + Math.round(score * 100 / cards.length) + '%)';
        }
        if (mistakes.length > 0) {
            start(mistakes, true);
            return;
        }
        const summary = element('div', 'quiz-summary');
        summary.append(element('p', 'quiz-question', 'Score: ' + firstPass));
        const buttons = element('div', 'actions');
        const close = element('button', 'secondary', 'Close');
        close.type = 'button';
        close.addEventListener('click', () => dialog.close());
        buttons.append(close);
        body.append(summary, buttons);
    }

    // В плане обучения (§213) кнопок много: адрес вопросов и название — у кнопки; на странице раздела — у окна.
    openers.forEach(opener => opener.addEventListener('click', async () => {
        const url = opener.dataset.quizOpen || dialog.dataset.quizUrl;
        questionsUrl = url.replace(/quiz$/, 'questions');       // страница «Вопросы» того же раздела (§215)
        dialog.querySelector('[data-all-questions]').href = questionsUrl;
        const response = await fetch(url);
        if (!response.ok) {
            location.reload();      // вопросы убраны, пока страница была открыта
            return;
        }
        if (opener.dataset.quizTitle) {
            dialog.querySelector('h2').textContent = opener.dataset.quizTitle;
        }
        dialog.showModal();
        start(await response.json(), false);
    }));
    dialog.addEventListener('close', () => {
        if (recorded) {
            location.reload();
        }
    });
});

/** Ставит текст в поле вместо куска [start, end) — как ввод с клавиатуры. */
function insertText(editor, start, end, text) {
    editor.focus();
    editor.setSelectionRange(start, end);
    // insertText — как ввод с клавиатуры: вставка попадает в историю поля (Ctrl+Z её отменяет) и сама даёт событие
    // input (предпросмотр обновляется). Браузер без этой команды — запасной путь без истории.
    // Команда пишет в поле с фокусом: если фокус не в этом поле — тоже запасной путь, а не вставка в чужое поле.
    if (document.activeElement !== editor || !document.execCommand('insertText', false, text)) {
        editor.setRangeText(text, start, end, 'end');
        editor.dispatchEvent(new Event('input'));
    }
}

// Картинка из буфера в редакторе текста (<textarea data-paste-url="…">): ⌘V / Ctrl+V с картинкой в буфере (снимок
// экрана, «Скопировать» в Просмотре, «Копировать картинку» в Chrome). Картинка уходит на сервер (uploadImage). В буфере
// нет картинки — обычная вставка текста.
document.addEventListener('paste', event => {
    const editor = event.target;
    if (!(editor instanceof HTMLTextAreaElement) || !editor.dataset.pasteUrl) {
        return;
    }
    const image = Array.from(event.clipboardData?.files || []).find(file => file.type.startsWith('image/'));
    if (!image) {
        return;
    }
    event.preventDefault();
    uploadImage(editor, image, editor.selectionStart, editor.selectionEnd);
});

/**
 * Картинка для текста поля: уходит на сервер (data-paste-url) — черновой рисунок источника, ответ — её адрес; ссылка
 * ![](/assets/N) встаёт отдельным абзацем вместо куска [start, end) — на место курсора или вместо выделенного текста
 * (так неверно распознанная схема заменяется снимком оригинала). Место передаётся заранее: пока картинка уходит на
 * сервер, курсор может сдвинуться. Раздел получает рисунок, когда текст сохранён и ссылка в нём осталась.
 */
function uploadImage(editor, image, start, end) {
    return fetch(editor.dataset.pasteUrl, {method: 'POST', headers: {'Content-Type': image.type}, body: image})
        .then(response => response.text().then(text => response.ok ? text : Promise.reject(text)))
        .then(address => {
            const before = editor.value.slice(0, start);
            const after = editor.value.slice(end);
            const lead = before === '' || before.endsWith('\n\n') ? '' : before.endsWith('\n') ? '\n' : '\n\n';
            const tail = after === '' || after.startsWith('\n\n') ? '' : after.startsWith('\n') ? '\n' : '\n\n';
            insertText(editor, start, end, lead + '![](' + address + ')' + tail);
        })
        // Отказ сервера (не картинка, больше 20 МБ) — его сообщение; сеть — общее. Текст поля не меняется.
        .catch(message => alert(typeof message === 'string' && message ? message : 'Картинка не вставилась. Попробуйте ещё раз.'));
}

// Колонка «Оригинал» редактора текста (<section class="original"> в .editor, §86). Текст всегда слева; переключатель
// .pane-toggle над редактором показывает справа предпросмотр или оригинал. Файл книги выбирает пользователь: pdf.js
// (Mozilla, WebJar) читает его в браузере, на сервер файл не уходит. Видна одна страница по ширине колонки.
// Синхронно всегда (флажка нет, §100): курсор переходит в другой абзац — в тексте книги ищутся первые слова абзаца (короткий абзац или рисунок —
// абзац выше), открывается ближайшая к открытой страница, где они есть, найденная строка подсвечивается. Текст страниц
// читается в фоне от открытой страницы в обе стороны; пока книга не прочитана, поиск идёт по прочитанным страницам и
// повторяется по мере чтения; не нашлось — страницу листают ◀ ▶ или номером. Рамка мышью на
// странице → «Вставить как картинку»: область рисуется заново крупнее (ORIGINAL_CROP_SCALE) и уходит на сервер как
// картинка из буфера (uploadImage) — встаёт в текст на место курсора или вместо выделенного текста; «Распознать» (§156) —
// таблица Markdown из текста рамки (recognizeTable) встаёт так же и остаётся выделенной: не устроила — «Вставить как
// картинку» заменяет её картинкой. Пометка «проверить» открыта «Следующей» — страница её фрагмента, подсвечена строка
// с первыми словами фрагмента (цитата пометки).
const ORIGINAL_CROP_SCALE = 2;          // вырезка — 2 точки картинки на точку PDF (144 на дюйм): чётко и на Retina
const ORIGINAL_SYNC_DELAY_MS = 300;     // синхронизация — через столько после последнего движения курсора
const ORIGINAL_PROBE_WORDS = 8;         // столько первых слов абзаца ищется в книге
const ORIGINAL_MIN_WORDS = 4;           // в абзаце меньше слов — ищется абзац выше (заголовок «5.2», рисунок)
const ORIGINAL_MAX_PARAGRAPHS = 20;     // выше стольких абзацев не поднимаемся
const ORIGINAL_EDGE_PX = 40;           // указатель ближе к краю колонки, пока рисуется рамка, — колонка прокручивается
const ORIGINAL_SCROLL_PX = 12;          // на столько точек за кадр
const ORIGINAL_MIN_FRAME_PX = 8;        // рамка уже — случайный щелчок, а не выделение
const ORIGINAL_STATUS_EVERY = 25;       // строка состояния и повтор поиска — после стольких прочитанных страниц
const ORIGINAL_PAGE_KEY = 'mindry.original.page.';
const TABLE_ROW_SHARE = 0.5;            // куски текста, чьи линии ближе половины высоты строки, — одна строка таблицы
const TABLE_GAP_SHARE = 0.8;            // просвет шире 0,8 высоты строки во всех строках рамки — граница столбцов
const TABLE_RULE_SHARE = 0.25;          // линия сетки не толще четверти высоты строки
const TABLE_INSIDE_PX = 3;              // линия сетки — дальше стольких точек от края рамки (край — рамка таблицы)
const TABLE_SMALL_SHARE = 0.85;         // кусок мельче этой доли соседа слева ...
const TABLE_RAISED_SHARE = 0.15;        // ... и поднятый выше его линии на эту долю его высоты — степень («2^63»)
const BOOK_DATABASE = 'mindry-books';   // IndexedDB браузера: ссылка на файл книги каждого источника (§113)
const BOOK_STORE = 'handles';
const BOOK_TYPES = [{description: 'PDF', accept: {'application/pdf': ['.pdf']}}];

// Ссылка на файл книги (§113). Браузер не отдаёт странице путь к файлу, но Chrome и Edge (File System Access API,
// https://developer.mozilla.org/docs/Web/API/File_System_API) дают ссылку на выбранный файл (FileSystemFileHandle); она
// хранится в IndexedDB браузера по номеру источника — книга в базу приложения не попадает. При следующем открытии
// «Оригинала» книга открывается по ссылке; если браузер просит разрешение (после перезапуска) — одно нажатие на кнопку
// с именем файла; файла на прежнем месте нет — выбор заново. В других браузерах — обычный выбор файла каждый раз.

/** Запрос к хранилищу ссылок на книги; action получает хранилище и возвращает запрос IndexedDB. */
function bookRequest(mode, action) {
    return new Promise((resolve, reject) => {
        const opening = indexedDB.open(BOOK_DATABASE, 1);
        opening.onupgradeneeded = () => opening.result.createObjectStore(BOOK_STORE);
        opening.onerror = () => reject(opening.error);
        opening.onsuccess = () => {
            const request = action(opening.result.transaction(BOOK_STORE, mode).objectStore(BOOK_STORE));
            request.onsuccess = () => resolve(request.result);
            request.onerror = () => reject(request.error);
        };
    });
}

/** Текст для поиска: буквы и цифры в нижнем регистре, слова через пробел; лигатуры («ﬁ») — обычными буквами. */
function searchText(text) {
    return text.normalize('NFKC').toLowerCase().replace(/[^\p{L}\p{N}]+/gu, ' ').trim();
}

/** Первые слова абзаца с курсором (или ближайшего выше, где слов достаточно) без разметки Markdown; null — нет такого. */
function probeAt(text, offset) {
    let end = text.indexOf('\n\n', offset);
    if (end < 0) {
        end = text.length;
    }
    for (let count = 0; count < ORIGINAL_MAX_PARAGRAPHS && end > 0; count++) {
        const start = text.lastIndexOf('\n\n', end - 1);
        const paragraph = text.slice(start < 0 ? 0 : start + 2, end)
            .replace(/!\[[^\]]*\]\([^)]*\)/g, ' ')      // рисунок
            .replace(/\[\^[^\]]*\]/g, ' ')              // ссылка на сноску
            .replace(/\[([^\]]*)\]\([^)]*\)/g, '$1')    // ссылка — её текст
            .replace(/^```.*$/gm, ' ');                 // строка начала и конца блока кода
        const words = searchText(paragraph).split(' ').filter(Boolean);
        if (words.length >= ORIGINAL_MIN_WORDS) {
            return words.slice(0, ORIGINAL_PROBE_WORDS).join(' ');
        }
        if (start < 0) {
            break;
        }
        end = start;
    }
    return null;
}

/**
 * Текст страницы для поиска и места строк в нём: {text, spots: [{offset, item}]}. Куски текста pdf.js соединяются
 * пробелом, если между ними пробел или конец строки; перенос слова в конце строки («de-» + «sign») — без пробела.
 */
async function pageText(doc, number) {
    const content = await (await doc.getPage(number)).getTextContent();
    let text = '';
    const spots = [];
    let space = false;
    let lineEnd = false;
    let hyphen = false;
    for (const item of content.items) {
        const raw = item.str ?? '';
        const words = searchText(raw);
        if (!words) {
            space = space || /\s/.test(raw);
            lineEnd = lineEnd || Boolean(item.hasEOL);
            continue;
        }
        if (text && !(hyphen && lineEnd) && (space || lineEnd || /^\s/.test(raw))) {
            text += ' ';
        }
        spots.push({offset: text.length, item});
        text += words;
        hyphen = /-\s*$/.test(raw);
        space = /\s$/.test(raw);
        lineEnd = Boolean(item.hasEOL);
    }
    return {text, spots};
}

/**
 * Кусок ячейки к тексту ячейки: через пробел; перенос по слогам (знак переноса U+2010 или мягкий: «Para‐» и «meter») —
 * без знака и пробела; дефис слова («floating-» и «point») — остаётся, без пробела.
 */
function appendCell(cell, text) {
    if (!cell) {
        return text;
    }
    if (/[‐­]$/.test(cell) && /^\p{Ll}/u.test(text)) {
        return cell.slice(0, -1) + text;
    }
    return /-$/.test(cell) && /^\p{L}/u.test(text) ? cell + text : cell + ' ' + text;
}

/**
 * Нарисованное на странице (§158): рамки залитых и обведённых путей в точках вида страницы (viewport). Путь —
 * constructPath из списка операций pdf.js (4.x: [операции, числа, рамка]); у каждого прямоугольника и каждого
 * подпути — своя рамка (сетка таблицы бывает одним путём). Матрица — save/restore/transform.
 */
async function drawnBoxes(page, viewport, pdfjs) {
    const {OPS, Util} = pdfjs;
    const list = await page.getOperatorList();
    const painting = new Set([OPS.fill, OPS.eoFill, OPS.stroke, OPS.fillStroke, OPS.eoFillStroke, OPS.closeStroke,
        OPS.closeFillStroke, OPS.closeEOFillStroke]);
    const boxes = [];
    const stack = [];
    let matrix = [1, 0, 0, 1, 0, 0];
    let pending = [];
    const toView = ([x0, y0, x1, y1]) => {
        const corners = [[x0, y0], [x1, y0], [x0, y1], [x1, y1]].map(point => Util.applyTransform(point, matrix));
        const xs = corners.map(point => point[0]);
        const ys = corners.map(point => point[1]);
        const [a, b, c, d] = viewport.convertToViewportRectangle([Math.min(...xs), Math.min(...ys), Math.max(...xs), Math.max(...ys)]);
        return {left: Math.min(a, c), top: Math.min(b, d), right: Math.max(a, c), bottom: Math.max(b, d)};
    };
    for (let index = 0; index < list.fnArray.length; index++) {
        const fn = list.fnArray[index];
        const args = list.argsArray[index];
        if (fn === OPS.save) {
            stack.push(matrix);
        } else if (fn === OPS.restore) {
            matrix = stack.pop() ?? matrix;
        } else if (fn === OPS.transform) {
            matrix = Util.transform(matrix, args);
        } else if (fn === OPS.constructPath) {
            const [ops, numbers] = args;
            let at = 0;
            let part = null;
            for (const op of ops) {
                if (op === OPS.rectangle) {
                    const [x, y, width, height] = numbers.slice(at, at + 4);
                    pending.push(toView([Math.min(x, x + width), Math.min(y, y + height), Math.max(x, x + width), Math.max(y, y + height)]));
                    at += 4;
                    part = null;
                } else if (op === OPS.moveTo || op === OPS.lineTo) {
                    const [x, y] = numbers.slice(at, at + 2);
                    at += 2;
                    if (op === OPS.moveTo || !part) {
                        part = [x, y, x, y];
                        pending.push(part);
                    } else {
                        part[0] = Math.min(part[0], x); part[1] = Math.min(part[1], y);
                        part[2] = Math.max(part[2], x); part[3] = Math.max(part[3], y);
                    }
                } else if (op === OPS.curveTo) {
                    at += 6;
                } else if (op === OPS.curveTo2 || op === OPS.curveTo3) {
                    at += 4;
                }
            }
            pending = pending.map(each => Array.isArray(each) ? toView(each) : each);
        } else if (painting.has(fn)) {
            boxes.push(...pending);
            pending = [];
        } else if (fn === OPS.endPath) {
            pending = [];
        }
    }
    return boxes;
}

/**
 * Таблица Markdown из кусков текста pdf.js в рамке (§156, §158): items — куски страницы (getTextContent), viewport —
 * вид страницы, box — рамка в точках экрана от угла страницы, drawn — нарисованное (drawnBoxes). Кусок — в рамке, если
 * его середина в ней.
 * - Сетка нарисована (тонкие вертикали и горизонтали внутри рамки) — столбцы и строки по ней; кусок через границу
 *   столбцов (pdf.js склеивает соседние ячейки: «Keyword Type», «-2,147,483,648 2,147,483,647») делится по словам.
 * - Сетки нет — строки по линии (TABLE_ROW_SHARE), столбцы по просветам шире TABLE_GAP_SHARE высоты строки во всех
 *   строках рамки; строка без первой ячейки или только с первой, начатой строчной буквой, продолжает предыдущую.
 * Первая строка — шапка. Меньше двух столбцов или двух строк — null (таблицы не видно — картинкой).
 */
function recognizeTable(items, viewport, box, drawn = []) {
    const inBox = (x, y) => x >= box.left && x <= box.left + box.width && y >= box.top && y <= box.top + box.height;
    const pieces = [];
    for (const item of items) {
        const text = (item.str ?? '').trim();
        if (!text) {
            continue;
        }
        const height = item.height || Math.hypot(item.transform[2], item.transform[3]);
        const [x1, y1, x2, y2] = viewport.convertToViewportRectangle(
            [item.transform[4], item.transform[5], item.transform[4] + item.width, item.transform[5] + height]);
        const piece = {text, left: Math.min(x1, x2), right: Math.max(x1, x2), top: Math.min(y1, y2), bottom: Math.max(y1, y2)};
        if (inBox((piece.left + piece.right) / 2, (piece.top + piece.bottom) / 2)) {
            pieces.push(piece);
        }
    }
    if (pieces.length === 0) {
        return null;
    }
    const heights = pieces.map(piece => piece.bottom - piece.top).sort((a, b) => a - b);
    const lineHeight = heights[Math.floor(heights.length / 2)];
    const thin = TABLE_RULE_SHARE * lineHeight;
    const merge = values => values.sort((a, b) => a - b).reduce((out, value) =>
        out.length && value - out.at(-1) <= lineHeight ? out : [...out, value], []);
    const verticals = merge(drawn.filter(each => each.right - each.left <= thin && each.bottom - each.top >= lineHeight
        && each.bottom > box.top && each.top < box.top + box.height)
        .map(each => (each.left + each.right) / 2)
        .filter(x => x > box.left + TABLE_INSIDE_PX && x < box.left + box.width - TABLE_INSIDE_PX));
    const horizontals = merge(drawn.filter(each => each.bottom - each.top <= thin && each.right - each.left >= 3 * lineHeight
        && each.right > box.left && each.left < box.left + box.width)
        .map(each => (each.top + each.bottom) / 2)
        .filter(y => y > box.top + TABLE_INSIDE_PX && y < box.top + box.height - TABLE_INSIDE_PX));
    let table = verticals.length && horizontals.length
        ? gridCells(pieces, verticals, horizontals, lineHeight) : gutterCells(pieces, lineHeight);
    // Пустые столбцы — за внешней линией таблицы (рамка шире таблицы).
    const used = table?.[0]?.map((cell, column) => table.some(row => row[column])) ?? [];
    table = table?.map(row => row.filter((cell, column) => used[column]));
    if (!table || table.length < 2 || table[0].length < 2) {
        return null;
    }
    const line = cells => '| ' + cells.map(cell => cell.replace(/\|/g, '\\|')).join(' | ') + ' |';
    return [line(table[0]), line(table[0].map(() => '---')), ...table.slice(1).map(line)].join('\n');
}

/** Ячейки по нарисованной сетке: кусок через границу столбцов делится по словам (место слова — по доле знаков). */
function gridCells(pieces, verticals, horizontals, lineHeight) {
    const words = [];
    for (const piece of pieces) {
        if (!verticals.some(x => x > piece.left && x < piece.right)) {
            words.push(piece);
            continue;
        }
        const step = (piece.right - piece.left) / piece.text.length;
        for (const match of piece.text.matchAll(/\S+/g)) {
            words.push({...piece, text: match[0], left: piece.left + match.index * step,
                right: piece.left + (match.index + match[0].length) * step});
        }
    }
    const rows = horizontals.length + 1;
    const columns = verticals.length + 1;
    const cells = Array.from({length: rows}, () => Array.from({length: columns}, () => []));
    for (const word of words) {
        const row = horizontals.filter(y => y < (word.top + word.bottom) / 2).length;
        const column = verticals.filter(x => x < (word.left + word.right) / 2).length;
        cells[row][column].push(word);
    }
    return cells.map(row => row.map(parts => {
        // Куски ячейки — сверху вниз, в строке слева направо; поднятый мельче (степень «2⁶³») — через «^».
        parts.sort((a, b) => Math.abs(a.bottom - b.bottom) <= TABLE_ROW_SHARE * lineHeight ? a.left - b.left : a.bottom - b.bottom);
        let text = '';
        let previous = null;
        for (const part of parts) {
            const raised = previous && part.bottom - part.top < TABLE_SMALL_SHARE * (previous.bottom - previous.top)
                && part.bottom < previous.bottom - TABLE_RAISED_SHARE * (previous.bottom - previous.top)
                && part.left - previous.right < lineHeight;
            text = raised ? text + '^' + part.text : appendCell(text, part.text);
            previous = part;
        }
        return text;
    })).filter(row => row.some(cell => cell));
}

/** Ячейки без сетки: строки по линии, столбцы по просветам во всех строках рамки (§156). */
function gutterCells(pieces, lineHeight) {
    const rows = [];
    for (const piece of [...pieces].sort((a, b) => a.bottom - b.bottom)) {
        const row = rows.at(-1);
        if (row && piece.bottom - row.bottom <= TABLE_ROW_SHARE * lineHeight) {
            row.pieces.push(piece);
        } else {
            rows.push({bottom: piece.bottom, pieces: [piece]});
        }
    }
    const spans = pieces.map(piece => [piece.left, piece.right]).sort((a, b) => a[0] - b[0]);
    const borders = [];
    let reach = spans[0][1];
    for (const [left, right] of spans.slice(1)) {
        if (left - reach > TABLE_GAP_SHARE * lineHeight) {
            borders.push((reach + left) / 2);
        }
        reach = Math.max(reach, right);
    }
    if (borders.length === 0) {
        return null;
    }
    const table = [];
    for (const row of rows) {
        const cells = Array(borders.length + 1).fill('');
        row.pieces.sort((a, b) => a.left - b.left).forEach(piece => {
            const column = borders.filter(border => border < piece.left).length;
            cells[column] = appendCell(cells[column], piece.text);
        });
        const previous = table.at(-1);
        const onlyFirst = cells.slice(1).every(text => !text) && /^\p{Ll}/u.test(cells[0]);
        if (previous && (!cells[0] || onlyFirst)) {
            cells.forEach((text, column) => previous[column] = text ? appendCell(previous[column], text) : previous[column]);
        } else {
            table.push(cells);
        }
    }
    return table;
}

document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('section.original').forEach(pane => {
        const editor = pane.closest('.editor').querySelector('textarea');
        const preview = pane.closest('.editor').querySelector('.preview');
        const toggle = pane.closest('form').querySelector('.pane-toggle');
        const [file, name, prev, next, pageField, count, status, view, sheet, canvas, mark, frame, recognize, insert] =
            ['file', 'name', 'prev', 'next', 'page', 'count', 'status', 'view', 'sheet', 'canvas', 'mark', 'frame',
                'recognize', 'insert'].map(key => pane.querySelector('[data-original-' + key + ']'));
        /** Кнопки рамки активны, только пока рамка есть (§158). */
        const enableActions = enabled => [recognize, insert].forEach(button => button.disabled = !enabled);
        const [fileLabel, fileTitle] = [name.textContent, name.parentElement.title];
        const pageKey = ORIGINAL_PAGE_KEY + pane.dataset.sourceId;
        let pdfjs;
        let doc = null;
        let page = null;            // открытая страница pdf.js
        let scale = 1;              // точек экрана на точку PDF у открытой страницы
        let current = 1;
        let renderTask = null;
        let showToken = 0;          // последний вызов show: страница, которую он ждёт, рисуется только если он последний
        let texts = [];             // текст прочитанных страниц: texts[номер] = {text, spots}
        let read = 0;
        let reading = 0;            // номер чтения: новый файл останавливает чтение прежнего
        let lastProbe = null;       // абзац, к которому уже синхронизировано
        let missed = false;         // абзац у курсора не нашёлся — повторить по мере чтения
        let timer;
        let origin = null;          // начало рамки, пока кнопка мыши нажата
        let frameBox = null;        // рамка: {left, top, width, height} в точках экрана от угла страницы
        let framePoints = null;     // та же рамка в точках PDF и её страница: переживает перерисовку (§157)
        let pendingMark = null;     // пометка «Следующей» при предпросмотре: {number, quote} — для «Оригинала» (§163)

        const readNote = () => read < (doc?.numPages ?? 0) ? ' (прочитано ' + read + ' из ' + doc.numPages + ' стр.)' : '';

        function storedPage() {
            try {
                return Number(localStorage.getItem(pageKey)) || null;
            } catch {
                return null;        // хранилище браузера недоступно — страница не запоминается
            }
        }

        function storePage(number) {
            try {
                localStorage.setItem(pageKey, String(number));
            } catch {
                // хранилище браузера недоступно — страница не запоминается
            }
        }

        function clearFrame() {
            frameBox = null;
            framePoints = null;
            frame.hidden = true;
            enableActions(false);
        }


        function drawFrame(box) {
            frameBox = box;
            Object.assign(frame.style, {left: box.left + 'px', top: box.top + 'px',
                width: box.width + 'px', height: box.height + 'px'});
            frame.hidden = false;
        }

        /** Рисует страницу по ширине колонки; рамка и подсветка снимаются. */
        async function show(number) {
            const token = ++showToken;
            current = Math.min(Math.max(number, 1), doc.numPages);
            pageField.value = current;
            storePage(current);
            // Рамка той же страницы остаётся (возврат из «Предпросмотра» перерисовывает страницу): её место — в точках
            // PDF, после перерисовки — снова в точках экрана по новому масштабу.
            const kept = framePoints?.page === current ? framePoints : null;
            clearFrame();
            mark.hidden = true;
            const loaded = await doc.getPage(current);
            if (token !== showToken) {
                return;
            }
            renderTask?.cancel();
            page = loaded;
            scale = view.clientWidth / page.getViewport({scale: 1}).width;
            const viewport = page.getViewport({scale});
            const ratio = window.devicePixelRatio || 1;
            canvas.width = Math.floor(viewport.width * ratio);
            canvas.height = Math.floor(viewport.height * ratio);
            canvas.style.width = viewport.width + 'px';
            canvas.style.height = viewport.height + 'px';
            renderTask = page.render({canvasContext: canvas.getContext('2d'), viewport,
                transform: ratio === 1 ? null : [ratio, 0, 0, ratio, 0, 0]});
            try {
                await renderTask.promise;
            } catch (error) {
                if (error?.name !== 'RenderingCancelledException') {
                    throw error;
                }
            }
            if (kept && token === showToken) {
                drawFrame({left: kept.left * scale, top: kept.top * scale, width: kept.width * scale,
                    height: kept.height * scale});
                framePoints = kept;
                enableActions(true);
            }
        }

        /** Подсвечивает строку страницы (кусок текста pdf.js) и прокручивает к ней. */
        function markLine(item) {
            const [x, y] = [item.transform[4], item.transform[5]];
            const height = item.height || Math.hypot(item.transform[2], item.transform[3]);
            const [x1, y1, x2, y2] = page.getViewport({scale}).convertToViewportRectangle([x, y, x + item.width, y + height]);
            Object.assign(mark.style, {left: Math.min(x1, x2) + 'px', top: Math.min(y1, y2) + 'px',
                width: Math.abs(x2 - x1) + 'px', height: Math.abs(y2 - y1) + 'px'});
            mark.hidden = false;
            view.scrollTop = Math.min(y1, y2) - view.clientHeight / 3;
        }

        /** Открывает страницу и подсвечивает строку, где начинается needle (текст для поиска). */
        async function goTo(number, needle) {
            if (number !== current || !page) {
                await show(number);
            }
            if (number !== current) {
                return;             // пока страница грузилась, открыли другую
            }
            const {text, spots} = texts[number];
            const at = text.indexOf(needle);
            const spot = spots.findLast(each => each.offset <= at);
            if (spot) {
                markLine(spot.item);
            }
        }

        /**
         * Открывает страницу пометки и подсвечивает строку, где начинается её цитата (первые слова фрагмента, §156);
         * цитаты нет или она не нашлась — только страница.
         */
        async function showQuote(number, quote) {
            await show(number);
            const needle = searchText(quote ?? '');
            if (!needle || number !== current) {
                return;
            }
            texts[number] ??= await pageText(doc, number);
            await goTo(number, needle);
        }

        /** Номера прочитанных страниц, в тексте которых есть needle. */
        function pagesWith(needle) {
            const found = [];
            texts.forEach((each, number) => {
                if (each.text.includes(needle)) {
                    found.push(number);
                }
            });
            return found;
        }

        async function syncNow() {
            if (!doc || pane.hidden) {
                return;
            }
            const probe = probeAt(editor.value, editor.selectionStart);
            if (!probe || probe === lastProbe) {
                return;
            }
            const pages = pagesWith(probe);
            missed = pages.length === 0;
            if (missed) {
                status.textContent = read < doc.numPages
                    ? 'Абзац у курсора пока не найден' + readNote() + '.'
                    : 'Абзац у курсора в книге не найден — найдите страницу листанием или номером.';
                return;
            }
            lastProbe = probe;
            const nearest = pages.reduce((best, number) => Math.abs(number - current) < Math.abs(best - current) ? number : best);
            await goTo(nearest, probe);
            status.textContent = 'Синхронно: стр. ' + nearest + readNote() + '.';
        }

        const scheduleSync = () => {
            clearTimeout(timer);
            timer = setTimeout(syncNow, ORIGINAL_SYNC_DELAY_MS);
        };

        /** Читает текст всех страниц от открытой в обе стороны; новый файл (reading сменился) останавливает чтение. */
        async function readTexts(run) {
            const book = doc;
            const total = book.numPages;
            const order = [current];
            for (let step = 1; order.length < total; step++) {
                [current + step, current - step].filter(number => number >= 1 && number <= total)
                    .forEach(number => order.push(number));
            }
            for (const number of order) {
                let text;
                try {
                    text = await pageText(book, number);
                } catch (error) {
                    if (run !== reading) {
                        return;     // прежний файл закрыт, пока читалась его страница
                    }
                    throw error;
                }
                if (run !== reading) {
                    return;
                }
                texts[number] = text;
                read++;
                if (read % ORIGINAL_STATUS_EVERY === 0 || read === total) {
                    if (missed) {
                        await syncNow();
                    } else if (read === total) {
                        status.textContent = 'Книга прочитана: синхронизация — по всем ' + total + ' стр.';
                    }
                }
            }
        }

        toggle.addEventListener('click', event => {
            const button = event.target.closest('[data-pane]');
            if (!button) {
                return;
            }
            const original = button.dataset.pane === 'original';
            pane.hidden = !original;
            preview.hidden = original;
            toggle.querySelectorAll('[data-pane]').forEach(each => each.setAttribute('aria-pressed', String(each === button)));
            if (original && doc && pendingMark) {
                // Пометка, выбранная «Следующей» при предпросмотре (§163), — её страница и первые слова.
                const {number, quote} = pendingMark;
                pendingMark = null;
                lastProbe = null;
                showQuote(number, quote);
            } else if (original && doc) {
                lastProbe = null;   // ширина колонки могла смениться — страница рисуется заново, затем синхронизация
                show(current).then(syncNow);
            } else if (original && linkable) {
                openLinked(false);  // книга этого источника уже выбиралась — открыть без выбора файла
            }
        });

        /** Открывает файл книги в колонке; ошибка — сообщение, кнопка снова «Открыть PDF книги…». */
        async function openBook(chosen) {
            name.textContent = chosen.name;
            name.parentElement.title = chosen.name;
            status.textContent = 'Открывается…';
            reading++;
            try {
                pdfjs ??= await import(pane.dataset.pdfjsUrl);
                pdfjs.GlobalWorkerOptions.workerSrc = pane.dataset.workerUrl;
                doc?.destroy();
                // isEvalSupported: false — шрифты файла не превращаются в исполняемый код (защита от вредного PDF).
                doc = await pdfjs.getDocument({data: new Uint8Array(await chosen.arrayBuffer()), isEvalSupported: false}).promise;
            } catch (error) {
                doc = null;
                name.textContent = fileLabel;
                name.parentElement.title = fileTitle;
                status.textContent = 'Файл не открылся: ' + error.message;
                return;
            }
            count.textContent = 'из ' + doc.numPages;
            pageField.max = doc.numPages;
            texts = [];
            read = 0;
            lastProbe = null;
            pendingMark = null;     // книга открывается на странице пометки (startPage) — запомненная больше не нужна
            await show(Number(pane.dataset.startPage) || storedPage() || 1);
            status.textContent = 'Книга открыта: текст страниц читается для синхронизации.';
            readTexts(reading);
            syncNow();
        }

        file.addEventListener('change', () => file.files[0] && openBook(file.files[0]));

        // Ссылка на файл книги (Chrome, Edge): кнопка выбирает файл через showOpenFilePicker и запоминает ссылку.
        const linkable = 'showOpenFilePicker' in window && 'indexedDB' in window;
        let linked = null;          // ссылка на файл этого источника, если запомнена
        /** Открывает книгу по запомненной ссылке; ask — можно спросить разрешение (только по нажатию). */
        async function openLinked(ask) {
            linked ??= await bookRequest('readonly', store => store.get(pane.dataset.sourceId)).catch(() => null);
            if (!linked) {
                return;
            }
            let permission = await linked.queryPermission({mode: 'read'});
            if (permission === 'prompt' && ask) {
                permission = await linked.requestPermission({mode: 'read'});
            }
            if (permission !== 'granted') {
                name.textContent = 'Открыть «' + linked.name + '»';
                name.parentElement.title = 'Книга этого источника — нажмите, чтобы открыть';
                return;
            }
            try {
                await openBook(await linked.getFile());
            } catch (error) {
                status.textContent = 'Файл «' + linked.name + '» не найден на прежнем месте — выберите его.';
                [name.textContent, name.parentElement.title] = [fileLabel, fileTitle];
                linked = null;
            }
        }
        if (linkable) {
            name.parentElement.addEventListener('click', async event => {
                event.preventDefault();
                if (linked && !doc) {
                    await openLinked(true);
                    return;
                }
                try {
                    const [handle] = await window.showOpenFilePicker({types: BOOK_TYPES});
                    linked = handle;
                    await bookRequest('readwrite', store => store.put(handle, pane.dataset.sourceId)).catch(() => null);
                    await openBook(await handle.getFile());
                } catch (error) {
                    if (error.name !== 'AbortError') {      // AbortError — выбор файла отменён
                        status.textContent = 'Файл не открылся: ' + error.message;
                    }
                }
            });
        }

        // Листание вручную: следующее движение курсора в тексте снова синхронизирует, даже в том же абзаце.
        const manual = number => {
            if (doc) {
                lastProbe = null;
                show(number);
            }
        };
        prev.addEventListener('click', () => manual(current - 1));
        next.addEventListener('click', () => manual(current + 1));
        pageField.addEventListener('change', () => manual(Number(pageField.value)));
        // Enter в поле номера страницы не отправляет форму редактора.
        pageField.addEventListener('keydown', event => {
            if (event.key === 'Enter') {
                event.preventDefault();
                manual(Number(pageField.value));
            }
        });
        ['keyup', 'mouseup', 'input'].forEach(eventName => editor.addEventListener(eventName, scheduleSync));

        // Рамка мышью. Нажатие не уводит фокус из поля текста: курсор и выделение там остаются местом вставки.
        // Указатель захватывается (setPointerCapture): отпускание за краем окна тоже кончает рамку — иначе рамка
        // оставалась незаконченной, кнопки неактивными (§158). У верхнего и нижнего края колонки она прокручивается
        // сама (ORIGINAL_EDGE_PX): таблица выше видимой части обводится целиком.
        let pointer = null;         // последнее место указателя (точки окна), пока рамка рисуется
        let scrolling = 0;          // кадр самопрокрутки или 0

        function dragTo() {
            const box = sheet.getBoundingClientRect();
            const x = Math.min(Math.max(pointer.x - box.left, 0), box.width);
            const y = Math.min(Math.max(pointer.y - box.top, 0), box.height);
            drawFrame({left: Math.min(origin.x, x), top: Math.min(origin.y, y),
                width: Math.abs(x - origin.x), height: Math.abs(y - origin.y)});
        }

        function autoScroll() {
            scrolling = 0;
            if (!origin) {
                return;
            }
            const box = view.getBoundingClientRect();
            const step = pointer.y > box.bottom - ORIGINAL_EDGE_PX ? ORIGINAL_SCROLL_PX
                : pointer.y < box.top + ORIGINAL_EDGE_PX ? -ORIGINAL_SCROLL_PX : 0;
            if (step) {
                view.scrollTop += step;
                dragTo();
                scrolling = requestAnimationFrame(autoScroll);
            }
        }

        sheet.addEventListener('pointerdown', event => {
            if (!doc || event.button !== 0) {
                return;
            }
            event.preventDefault();
            sheet.setPointerCapture(event.pointerId);
            const box = sheet.getBoundingClientRect();
            origin = {x: event.clientX - box.left, y: event.clientY - box.top};
            pointer = {x: event.clientX, y: event.clientY};
            enableActions(false);
            drawFrame({left: origin.x, top: origin.y, width: 0, height: 0});
        });
        sheet.addEventListener('pointermove', event => {
            if (!origin) {
                return;
            }
            pointer = {x: event.clientX, y: event.clientY};
            dragTo();
            if (!scrolling) {
                scrolling = requestAnimationFrame(autoScroll);
            }
        });
        const finish = () => {
            if (!origin) {
                return;
            }
            origin = null;
            cancelAnimationFrame(scrolling);
            scrolling = 0;
            if (frameBox.width < ORIGINAL_MIN_FRAME_PX || frameBox.height < ORIGINAL_MIN_FRAME_PX) {
                clearFrame();
                return;
            }
            framePoints = {page: current, left: frameBox.left / scale, top: frameBox.top / scale,
                width: frameBox.width / scale, height: frameBox.height / scale};
            enableActions(true);
        };
        // Колесо мыши во время рамки прокручивает колонку — рамка тянется за указателем и тогда.
        view.addEventListener('scroll', () => origin && dragTo());
        sheet.addEventListener('pointerup', finish);
        sheet.addEventListener('pointercancel', finish);

        /** Область рамки, нарисованная заново в ORIGINAL_CROP_SCALE: картинка PNG. */
        async function crop(box) {
            const ratio = ORIGINAL_CROP_SCALE / scale;
            const picture = document.createElement('canvas');
            picture.width = Math.round(box.width * ratio);
            picture.height = Math.round(box.height * ratio);
            await page.render({canvasContext: picture.getContext('2d'), viewport: page.getViewport({scale: ORIGINAL_CROP_SCALE}),
                transform: [1, 0, 0, 1, -box.left * ratio, -box.top * ratio]}).promise;
            return new Promise(resolve => picture.toBlob(resolve, 'image/png'));
        }

        insert.addEventListener('click', async () => {
            const {start, end} = replaceRange(editor.value, editor.selectionStart, editor.selectionEnd);
            enableActions(false);
            try {
                await uploadImage(editor, await crop(frameBox), start, end);
                clearFrame();
            } finally {
                enableActions(Boolean(frameBox));   // не вставилось — рамка осталась, кнопки снова активны
            }
        });

        // «Распознать» (§156): таблица встаёт вместо выделенного (пометки, выделенной «Следующей») и остаётся
        // выделенной, рамка — на месте: не устроила — «Вставить как картинку» заменит таблицу картинкой.
        recognize.addEventListener('click', async () => {
            const {start, end} = replaceRange(editor.value, editor.selectionStart, editor.selectionEnd);
            let table;
            try {
                const viewport = page.getViewport({scale});
                const content = await page.getTextContent();
                table = recognizeTable(content.items, viewport, frameBox, await drawnBoxes(page, viewport, pdfjs));
            } catch (error) {
                status.textContent = 'Распознать не удалось: ' + error.message;
                return;
            }
            if (!table) {
                status.textContent = 'В рамке не видно таблицы (нужно не меньше двух столбцов и двух строк) — вставьте картинкой.';
                return;
            }
            insertText(editor, start, end, table);
            editor.setSelectionRange(start, start + table.length);
            status.textContent = 'Таблица вставлена и выделена. Не устраивает — «Вставить как картинку» заменит её.';
        });

        // Пометка «проверить» открыта из списка над редактором. Справа предпросмотр (§163) — он остаётся, а страница
        // пометки запоминается: «Оригинал», открытый потом, откроется на ней. Справа «Оригинал» — сразу её страница (без
        // файла — откроется на ней, когда файл выбран).
        pane.addEventListener('original-page', event => {
            const {page: number, quote} = event.detail;
            pane.dataset.startPage = number;
            if (pane.hidden) {
                pendingMark = {number, quote};
                return;
            }
            pendingMark = null;
            if (doc) {
                lastProbe = null;
                showQuote(number, quote);
            } else if (linkable) {
                openLinked(false);  // книга источника уже выбиралась (в «Оригинале» или в окне «Добавить», §116)
            }
        });

        // Ширина окна сменилась — страница рисуется заново по новой ширине колонки.
        let resizeTimer;
        window.addEventListener('resize', () => {
            clearTimeout(resizeTimer);
            resizeTimer = setTimeout(() => doc && !pane.hidden && show(current), ORIGINAL_SYNC_DELAY_MS);
        });
    });
});

// Пометки «проверить» (§90, §92): разбор PDF ставит в текст <!-- проверить: стр. N — причина: «…» --> там, где, вероятно,
// ошибся; после заголовка пометки — исправление (текст книги, готовый встать вместо неё). Над редактором (<div
// data-doubts>) — число пометок и две кнопки. «Следующая» — следующая пометка после курсора (после последней — первая)
// выделяется в тексте, её страница открывается в колонке «Оригинал». «Исправить» — выделенная пометка заменяется
// исправлением (⌘Z отменяет): пропавшая строка или текст из картинки — текстом книги; сноска без текста — верхним
// индексом «2^31»; прерванный код — строкой в блоке, блоки склеиваются. Нет исправления — пометка остаётся, правка руками.
const DOUBT = /<!-- проверить: (?:стр\. (\d+) — )?(.+?): «([^»\n]*)»(?: -->|\n([\s\S]*?)\n-->)/g;
const DOUBT_DELAY_MS = 500;
const DOUBT_MISSING = 'строки нет в тексте';   // PdfDoubts.MISSING
/**
 * Пометка с картинкой под ней: текст вставлен картинкой (Doubt.PICTURED; «текст картинкой» — пометки, сохранённые до
 * §165, с текстом внутри) и таблица или рисунок нового разбора (Artifact.TABLE, Artifact.FIGURE, §175). У неё «Исправить»
 * — «Оставить картинкой», подсвечена картинка, «Распознать» и «Вставить как картинку» заменяют пометку с картинкой.
 */
// Якорь $ — «рисунок режет строку» не «рисунок»; число строк («(строк: 2)», PdfDoubts) — у текста картинкой бывает.
const DOUBT_PICTURED = /^(?:текст (?:вставлен )?картинкой(?: \(строк: \d+\))?|таблица|рисунок)$/;
/** Картинка в начале куска текста (после пустых строк): ![подпись](адрес). */
const LEADING_PICTURE = /^\s*!\[[^\]]*\]\([^)]*\)/;

/**
 * Что заменяет вставка из «Оригинала» — «Распознать», «Вставить как картинку» (§168): выделенное в тексте; выделена
 * пометка «текст вставлен картинкой» («Следующей») — пометка вместе с картинкой сразу после неё: распознанная таблица
 * или новая картинка встаёт вместо прежней картинки, пометка удаляется.
 *
 * @return {start, end} — кусок текста поля
 */
function replaceRange(text, start, end) {
    const match = Array.from(text.matchAll(DOUBT)).find(each => each.index === start && each.index + each[0].length === end);
    const picture = match && DOUBT_PICTURED.test(match[2]) ? LEADING_PICTURE.exec(text.slice(end)) : null;
    return {start, end: picture ? end + picture[0].length : end};
}

/**
 * Есть ли строка книги в тексте — по словам, без разметки Markdown: курсив и жирный внутри слова («balance*s*»), код
 * (`…`) и экранирование слов не разрывают (§115: такая строка давала ложную пометку, «Исправить» вставляло дубль).
 */
function containsLine(text, line) {
    const plain = value => searchText(value.replace(/[*`\\]/g, ''));
    return plain(text).includes(plain(line));
}

/** Исправление пометки: {from, to, insert} — какой кусок текста чем заменить; null — исправления нет. */
function doubtFix(text, match) {
    const [marker, , reason, quote, fix] = match;
    const end = match.index + marker.length;
    if (DOUBT_PICTURED.test(reason)) {
        // «Оставить картинкой» (§165): пометка снимается вместе с текстом внутри (если он есть), картинка остаётся; пустая
        // строка после пометки — тоже, чтобы не оставалось двух подряд.
        const blank = text.startsWith('\n\n', end) && text.slice(0, match.index).endsWith('\n\n') ? 2 : 0;
        return {from: match.index, to: end + blank, insert: '', note: 'Пометка снята — картинка осталась.'};
    }
    if (fix !== undefined && reason.startsWith(DOUBT_MISSING) && containsLine(text.replace(DOUBT, ' '), fix)) {
        return {from: match.index, to: end, insert: '', note: 'Строка уже есть в тексте — пометка снята, текст не менялся.'};
    }
    if (fix !== undefined) {
        return {from: match.index, to: end, insert: fix};
    }
    if (reason.startsWith('сноска без текста')) {
        // Ссылка вплотную за цифрой («2[^31]») — степень: верхний индекс «2^31»; цитата — в абзаце перед пометкой. За
        // словом («reactor[^1]») — сноска, чьё примечание разбор не узнал (§182): «^1» — не обозначение сноски,
        // исправления нет — правка по оригиналу.
        const reference = quote.match(/\d\[\^([^\]]+)\]$/) && quote.match(/\[\^([^\]]+)\]$/);
        const at = text.lastIndexOf(quote, match.index);
        if (!reference || at < 0) {
            return null;
        }
        const between = text.slice(at + quote.length, match.index).replace(/\s+$/, '');
        return {from: at, to: end, insert: quote.slice(0, -reference[0].length) + '^' + reference[1] + between};
    }
    if (reason.startsWith('код прерван строкой')) {
        // Конец блока кода, строка, пометка, начало следующего блока — одна строка кода между ними.
        const before = '```\n\n' + quote + '\n\n';
        const at = text.lastIndexOf(before, match.index);
        const next = text.indexOf('```\n', end);
        if (at < 0 || next < 0) {
            return null;
        }
        return {from: at, to: next + 4, insert: quote.replace(/^- /, '').replace(/`/g, '') + '\n'};
    }
    return null;
}

document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('[data-doubts]').forEach(list => {
        const form = list.closest('form');
        const editor = form.querySelector('textarea[data-preview]');
        const pane = form.querySelector('section.original');
        const count = element('span', 'doubts-title');
        const next = element('button', 'secondary', 'Следующая →');
        const fix = element('button', 'secondary', 'Исправить');
        const note = element('span', 'doubts-note');
        [next, fix].forEach(button => button.type = 'button');
        list.append(count, next, fix, note);
        let timer;
        /** Надпись справа от кнопок — в одну строку (app.css, §164); целиком — при наведении. */
        const setNote = text => {
            note.textContent = text;
            note.title = text;
        };
        // «Исправить» доступна только у пометки, выделенной «Следующей» (§115), и только если у неё есть готовое
        // исправление (§164): иначе исправлять нечем — исправляют в «Оригинале». После исправления — недоступна, к
        // следующей пометке ведёт «Следующая».
        const selected = () => Array.from(editor.value.matchAll(DOUBT)).find(each => each.index === editor.selectionStart
            && each.index + each[0].length === editor.selectionEnd);
        const fixable = match => Boolean(match && doubtFix(editor.value, match));
        const preview = document.getElementById(editor.dataset.preview);
        const lineAt = offset => editor.value.slice(0, offset).split('\n').length - 1;
        // Что исправит «Исправить» — подсвечено в предпросмотре жёлтым, как блок после правки (.edited, §97; §168): блоки,
        // которые начинаются в исправляемом куске; нет таких (пометку предпросмотр не показывает) — у текста картинкой
        // картинка после пометки, у остальных — блок, где начинается кусок (абзац, где нет строки или стоит сноска).
        const highlight = match => {
            preview?.querySelectorAll('.edited').forEach(block => block.classList.remove('edited'));
            const change = fixable(match) ? doubtFix(editor.value, match) : null;
            if (!preview || !change) {
                return;
            }
            const blocks = Array.from(preview.querySelectorAll('[data-line]')).filter(block => !block.closest('.footnotes'));
            const from = lineAt(change.from);
            const to = lineAt(Math.max(change.from, change.to - 1));
            let chosen = blocks.filter(block => Number(block.dataset.line) >= from && Number(block.dataset.line) <= to);
            if (chosen.length === 0) {
                const near = DOUBT_PICTURED.test(match[2])
                    ? blocks.find(block => Number(block.dataset.line) > to)
                    : blocks.findLast(block => Number(block.dataset.line) <= from);
                chosen = near ? [near] : [];
            }
            chosen.forEach(block => block.classList.add('edited'));
        };
        // Кнопка называется по действию (§165): у текста картинкой исправление — оставить картинку.
        const refresh = () => {
            const match = selected();
            fix.disabled = !fixable(match);
            fix.textContent = match && DOUBT_PICTURED.test(match[2]) ? 'Оставить картинкой' : 'Исправить';
            highlight(match);
        };
        const render = () => {
            const total = Array.from(editor.value.matchAll(DOUBT)).length;
            list.hidden = total === 0;
            count.textContent = 'Проверить: ' + total;
        };
        const select = match => {
            editor.focus();
            editor.setSelectionRange(match.index, match.index + match[0].length);
            setNote(fixable(match) ? '' : 'Исправить нечем — обведите место в «Оригинале»');
            refresh();
            const line = editor.value.slice(0, match.index).split('\n').length - 1;
            editor.scrollTop = Math.max(0, (lineOffsets(editor)[line] || 0) - editor.clientHeight / 3);
            editor.dispatchEvent(new CustomEvent('preview-follow'));
            if (match[1] && pane) {
                pane.dispatchEvent(new CustomEvent('original-page', {detail: {page: Number(match[1]), quote: match[3]}}));
            }
        };
        const goNext = () => {
            const found = Array.from(editor.value.matchAll(DOUBT));
            const match = found.find(each => each.index >= editor.selectionEnd) ?? found[0];
            if (match) {
                select(match);
            }
            render();
        };
        next.addEventListener('click', goNext);
        fix.addEventListener('click', () => {
            const match = selected();
            if (!fixable(match)) {
                refresh();
                return;
            }
            const change = doubtFix(editor.value, match);
            insertText(editor, change.from, change.to, change.insert);
            // Вставленное — выделено: видно, что встало в текст; предпросмотр обновится по вводу (input).
            editor.setSelectionRange(change.from, change.from + change.insert.length);
            setNote(change.insert ? 'Вставлено и выделено — сверьте с предпросмотром и оригиналом.' : change.note);
            refresh();
            render();
        });
        ['select', 'keyup', 'mouseup'].forEach(eventName => editor.addEventListener(eventName, refresh));
        editor.addEventListener('input', () => {
            refresh();
            clearTimeout(timer);
            timer = setTimeout(render, DOUBT_DELAY_MS);
        });
        refresh();
        render();
        // Открыто ссылкой строки «Не проверено» (?check, §161): окно уже открыто — первая пометка выделена.
        if (document.body.dataset.checkFirst && list.closest('dialog')?.open) {
            editor.setSelectionRange(0, 0);
            goNext();
        }
    });
});

// Сохранение с пометками «проверить» (§161): окно с текстом (импорт «Проверьте текст» или «Изменить») не сохраняется
// молча — сначала вопрос «Осталось N непроверенных мест». «Сохранить» — сохраняет (пометки остаются в тексте, их видно
// строкой «Не проверено» на странице); «Вернуться к проверке» — окно с текстом остаётся. Перехват — в фазе захвата:
// раньше, чем окно «Идёт загрузка» закроет редактор.
document.addEventListener('submit', event => {
    const form = event.target;
    const editor = form.querySelector('[data-doubts]') && form.querySelector('textarea[data-preview]');
    if (!editor || form.dataset.marksConfirmed) {
        return;
    }
    const total = Array.from(editor.value.matchAll(DOUBT)).length;
    if (total === 0) {
        return;
    }
    event.preventDefault();
    event.stopPropagation();
    const submitter = event.submitter;
    const question = element('dialog', 'confirm-close');
    const save = element('button', '', 'Сохранить');
    const back = element('button', 'secondary', 'Вернуться к проверке');
    [save, back].forEach(button => button.type = 'button');
    const actions = element('div', 'actions');
    actions.append(save, back);
    question.append(element('h2', '', 'Осталось непроверенных мест: ' + total),
        element('p', '', 'Сохранить с ними? Пометки останутся в тексте — их будет видно строкой «Не проверено» на '
            + 'странице узла и источника.'), actions);
    save.addEventListener('click', () => {
        question.close();
        form.dataset.marksConfirmed = 'true';
        if (submitter) {
            form.requestSubmit(submitter);
        } else {
            form.requestSubmit();
        }
    });
    back.addEventListener('click', () => question.close());
    question.addEventListener('close', () => question.remove());
    document.body.append(question);
    question.showModal();
}, true);

// Правка с места чтения (§96, с ⌥ — §106): ⌥ + двойной щелчок по слову на странице узла (<article data-edit-dialog="…">) открывает окно
// «Изменить» с этим словом, выделенным в тексте Markdown. Страница показывает сохранённый HTML без номеров строк, а
// предпросмотр окна — тот же текст с номерами строк блоков (data-line). Блок страницы, по которому щёлкнули, находится в
// предпросмотре по совпадающему тексту (при одинаковых блоках — по их порядку), его строки — от data-line до начала
// следующего блока; слово ищется в этих строках тем же по счёту, что на странице. Не нашлось слово — курсор в начале
// блока; не нашёлся блок — окно открывается как кнопкой «Изменить».
const normalized = text => text.replace(/\s+/g, ' ').trim();
/** Сколько держится подсветка блока, к которому страница вернулась после сохранения. */
const RETURN_MARK_MS = 2000;
/** Сколько первых знаков текста блока сверяется, если равного блока нет (текст поменялся в конце). */
const MATCH_PREFIX = 60;

/** Блок страницы под элементом: прямой потомок article или section.part (абзац, список, код, таблица, заголовок). */
function readingBlock(node, article) {
    for (let element = node.nodeType === Node.ELEMENT_NODE ? node : node.parentElement; element && element !== article;
         element = element.parentElement) {
        const parent = element.parentElement;
        if (parent === article || (parent.matches('section.part') && parent.parentElement === article)) {
            return element.matches('section.part, form') ? null : element;
        }
    }
    return null;
}

/** Блоки страницы по порядку — как в предпросмотре: без обёрток section.part и кнопок «Выделить». */
function readingBlocks(article) {
    return Array.from(article.querySelectorAll(':scope > *, :scope > section.part > *'))
        .filter(element => !element.matches('section.part, form'));
}

/** Сколько раз word встречается в text (без наложений). */
function occurrences(text, word) {
    let count = 0;
    for (let index = text.indexOf(word); index >= 0; index = text.indexOf(word, index + word.length)) {
        count++;
    }
    return count;
}

document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('article[data-edit-dialog]').forEach(article => {
        const dialog = document.getElementById(article.dataset.editDialog);
        const editor = dialog && dialog.querySelector('textarea[data-preview]');
        if (!editor) {
            return;
        }
        const preview = document.getElementById(editor.dataset.preview);
        article.addEventListener('dblclick', event => {
            // Только с ⌥ (Alt): обычный двойной щелчок выделяет слово для копирования (решение владельца по аудиту §104).
            if (!event.altKey || event.target.closest('a, button, img')) {
                return;
            }
            const block = readingBlock(event.target, article);
            const selection = window.getSelection();
            const word = selection.rangeCount ? selection.toString().trim() : '';
            let before = '';
            if (block && selection.rangeCount) {
                const range = document.createRange();
                range.setStart(block, 0);
                range.setEnd(selection.getRangeAt(0).startContainer, selection.getRangeAt(0).startOffset);
                before = range.toString();
            }
            dialog.showModal();
            if (!block) {
                return;
            }
            const text = normalized(block.textContent);
            const order = readingBlocks(article).filter(each => normalized(each.textContent) === text).indexOf(block);
            const lined = Array.from(preview.querySelectorAll('[data-line]')).filter(each => !each.closest('.footnotes'));
            const same = lined.filter(each => normalized(each.textContent) === text);
            const target = same[Math.max(order, 0)] ?? same[0]
                ?? lined.find(each => text.length > 0 && normalized(each.textContent).includes(text.slice(0, MATCH_PREFIX)));
            if (!target) {
                return;
            }
            const first = Number(target.dataset.line);
            const next = lined.map(each => Number(each.dataset.line)).filter(line => line > first).sort((lower, higher) => lower - higher)[0];
            const lines = editor.value.split('\n');
            const start = lines.slice(0, first).reduce((sum, line) => sum + line.length + 1, 0);
            const end = next === undefined ? editor.value.length
                : lines.slice(0, next).reduce((sum, line) => sum + line.length + 1, 0);
            let from = start;
            let to = start;
            if (word) {
                const chunk = editor.value.slice(start, end);
                let index = -1;
                for (let skip = occurrences(before, word); skip >= 0; skip--) {
                    index = chunk.indexOf(word, index + 1);
                    if (index < 0) {
                        break;
                    }
                }
                if (index < 0) {
                    index = chunk.indexOf(word);
                }
                if (index >= 0) {
                    from = start + index;
                    to = from + word.length;
                }
            }
            editor.focus();
            editor.setSelectionRange(from, to);
            const line = editor.value.slice(0, from).split('\n').length - 1;
            editor.scrollTop = Math.max(0, (lineOffsets(editor)[line] || 0) - editor.clientHeight / 3);
            editor.dispatchEvent(new Event('scroll'));
        });
        // Возврат к месту правки (§97). При «Сохранить» запоминается блок предпросмотра у курсора (его текст и порядок
        // среди блоков с тем же текстом) и прокрутка страницы; после сохранения страница открывается заново, блок
        // ищется среди блоков страницы — показывается посреди экрана с подсветкой; не нашёлся — прежняя прокрутка.
        // Хранилище вкладки (sessionStorage) — только до следующей загрузки этой страницы; недоступно — без возврата.
        const key = 'mindry-return:' + location.pathname;
        editor.form.addEventListener('submit', () => {
            const line = editor.value.slice(0, editor.selectionStart).split('\n').length - 1;
            const lined = Array.from(preview.querySelectorAll('[data-line]')).filter(each => !each.closest('.footnotes'));
            const at = lined.filter(each => Number(each.dataset.line) <= line)
                .sort((upper, lower) => Number(lower.dataset.line) - Number(upper.dataset.line))[0];
            const text = at ? normalized(at.textContent) : '';
            const order = lined.filter(each => normalized(each.textContent) === text).indexOf(at);
            try {
                sessionStorage.setItem(key, JSON.stringify({text, order, scroll: window.scrollY}));
            } catch (ignored) {
                // хранилище недоступно — после сохранения страница откроется с начала
            }
        });
        let saved = null;
        try {
            saved = JSON.parse(sessionStorage.getItem(key));
            sessionStorage.removeItem(key);
        } catch (ignored) {
            // нет записи или хранилище недоступно
        }
        if (!saved || dialog.open) {
            return;
        }
        const blocks = readingBlocks(article);
        const same = blocks.filter(each => normalized(each.textContent) === saved.text);
        const found = same[Math.max(saved.order, 0)] ?? same[0]
            ?? blocks.find(each => saved.text && normalized(each.textContent).startsWith(saved.text.slice(0, MATCH_PREFIX)));
        if (found) {
            found.scrollIntoView({block: 'center'});
            found.classList.add('edited');
            setTimeout(() => found.classList.remove('edited'), RETURN_MARK_MS);
        } else {
            window.scrollTo(0, saved.scroll || 0);
        }
    });
});

// Esc в окне редактора (dialog.fit, §109) не закрывает его сразу, если правки пропадут: текст или флажки изменены, а у
// «Проверьте текст» (data-confirm-close="always") — всегда: загруженный текст ещё не сохранён. Окно подтверждения —
// поверх редактора; Esc в нём — назад к правке.
function unsaved(dialog) {
    return dialog.dataset.confirmClose === 'always'
        || Array.from(dialog.querySelectorAll('textarea')).some(field => field.value !== field.defaultValue)
        || Array.from(dialog.querySelectorAll('input[type="checkbox"]')).some(box => box.checked !== box.defaultChecked);
}

function confirmClose(editorDialog) {
    const question = element('dialog', 'confirm-close');
    const close = element('button', 'danger', 'Закрыть без сохранения');
    const back = element('button', 'secondary', 'Вернуться к правке');
    [close, back].forEach(button => button.type = 'button');
    const actions = element('div', 'actions');
    actions.append(close, back);
    question.append(element('h2', '', 'Закрыть без сохранения?'), element('p', '', 'Правки в этом окне пропадут.'), actions);
    close.addEventListener('click', () => {
        question.close();
        editorDialog.close();
    });
    back.addEventListener('click', () => question.close());
    question.addEventListener('close', () => question.remove());
    document.body.append(question);
    question.showModal();
}

document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('dialog.fit').forEach(dialog => dialog.addEventListener('cancel', event => {
        if (unsaved(dialog)) {
            event.preventDefault();
            confirmClose(dialog);
        }
    }));
});

// Выбор PDF в окне «Добавить» (§116, Chrome и Edge): тот же файл уходит на сервер с формой, а ссылка на него
// запоминается для «Оригинала» этого источника — окно «Проверьте текст» открывает книгу без повторного выбора.
// В других браузерах — обычное поле файла; в режиме EPUB (§190) — тоже: «Оригинала» у EPUB пока нет.
document.addEventListener('DOMContentLoaded', () => {
    if (!('showOpenFilePicker' in window && 'indexedDB' in window)) {
        return;
    }
    document.querySelectorAll('input[type="file"][data-book-source]').forEach(input =>
        input.addEventListener('click', async event => {
            if (input.form.querySelector('input[name="mode"]:checked')?.value !== 'fragment') {
                return;
            }
            event.preventDefault();
            try {
                const [handle] = await window.showOpenFilePicker({types: BOOK_TYPES});
                const transfer = new DataTransfer();
                transfer.items.add(await handle.getFile());
                input.files = transfer.files;
                input.dispatchEvent(new Event('change', {bubbles: true}));
                await bookRequest('readwrite', store => store.put(handle, input.dataset.bookSource)).catch(() => null);
            } catch (error) {
                if (error.name !== 'AbortError') {      // AbortError — выбор файла отменён
                    throw error;
                }
            }
        }));
});

// Оглавление книги в окне «Добавить» (§190): файл выбран в режиме PDF или EPUB (или режим включён при выбранном файле)
// — он уходит на сервер (data-toc-url) с режимом, ответ — дерево пунктов (fragments/toc) — встаёт в .toc-tree; пункт —
// поле tocItem формы: у EPUB — флажок, у PDF — переключатель. У PDF с закладками поля страниц скрыты (.pages), без закладок — видны. Ошибка сервера
// или сети — сообщение вместо дерева. «▸» раскрывает вложенные пункты.
async function loadContents(form) {
    const input = form.querySelector('input[type="file"][data-toc-url]');
    const tree = form.querySelector('.toc-tree');
    if (!input || !tree) {
        return;
    }
    const mode = form.querySelector('input[name="mode"]:checked')?.value;
    const pages = form.querySelector('.pages');
    tree.replaceChildren();     // другой файл или режим — прежний выбор пункта не уходит с формой
    // Ошибка прошлой попытки к новому файлу не относится (§231); она стоит между полем файла и деревом.
    input.closest('[data-mode]').querySelectorAll(':scope > .error').forEach(message => message.remove());
    tree.hidden = mode !== 'epub' && mode !== 'fragment';
    if (pages) {
        pages.hidden = false;
    }
    if (tree.hidden || !input.files.length) {
        return;
    }
    tree.textContent = 'Читаю оглавление…';
    const body = new FormData();
    body.append('file', input.files[0]);
    body.append('mode', mode);
    try {
        const response = await fetch(input.dataset.tocUrl, {method: 'POST', body});
        tree.innerHTML = response.ok ? await response.text() : '';
        if (!response.ok) {
            tree.textContent = 'Оглавление не прочитано (ошибка ' + response.status + ').';
        } else if (pages && tree.querySelector('input[name="tocItem"]')) {
            pages.hidden = true;
        }
    } catch {
        tree.textContent = 'Оглавление не прочитано: нет связи с приложением.';
    }
}

document.addEventListener('change', event => {
    const form = event.target.form;
    if (form && (event.target.name === 'mode' || event.target.matches('input[type="file"][data-toc-url]'))) {
        loadContents(form);
    }
});

// Отмеченный пункт EPUB берётся со всем под ним (§206): вложенные — отмечены и отключены (отключённое поле с формой не
// уходит, отдельными узлами они не станут); флажок снят — вложенные снова свободны. Часть книги (data-part, §232)
// отмечает свои главы, и каждую можно снять: в библиотеке она — подтема, главы — её разделы. :scope — сам пункт li.
function tickTocItem(item, checked) {
    const box = item.querySelector(':scope > .toc-item input');
    box.checked = checked;
    box.indeterminate = false;
    if (box.matches('[data-part]')) {
        item.classList.toggle('open', checked || item.classList.contains('open'));
        item.querySelectorAll(':scope > .picker-list > li').forEach(chapter => tickTocItem(chapter, checked));
    } else {
        item.querySelectorAll(':scope > .picker-list input').forEach(nested => {
            nested.checked = checked;
            nested.disabled = checked;
        });
    }
}

document.addEventListener('change', event => {
    if (!event.target.matches('.toc-tree input[type="checkbox"][name="tocItem"], .toc-tree input[data-part]')) {
        return;
    }
    const item = event.target.closest('li');
    tickTocItem(item, event.target.checked);
    // Отмечены не все главы части — у неё черта вместо галочки.
    for (let part = item.parentElement.closest('li'); part; part = part.parentElement.closest('li')) {
        const box = part.querySelector(':scope > .toc-item input[data-part]');
        if (box) {
            const chapters = Array.from(part.querySelectorAll(':scope > .picker-list > li > .toc-item input'));
            box.checked = chapters.every(chapter => chapter.checked);
            box.indeterminate = !box.checked && part.querySelector('input[name="tocItem"]:checked') !== null;
        }
    }
});

document.addEventListener('click', event => {
    const toggle = event.target.closest('.toc-tree .picker-toggle');
    if (toggle) {
        toggle.parentElement.classList.toggle('open');
    }
});

// Ссылки на другие сайты — в новой вкладке (§108): в тексте разделов, плане, предпросмотре, карточке источника. Сохранённый
// HTML не меняется — вкладка выбирается при щелчке: адрес ссылки с другим сервером, чем у приложения.
document.addEventListener('click', event => {
    const link = event.target.closest('a[href]');
    if (link && link.origin !== location.origin && /^https?:$/.test(link.protocol)) {
        link.target = '_blank';
        link.rel = 'noopener';
    }
});

// План обучения (§213, §240): справа — разделы главы из адреса страницы (#item-N); адрес — чтобы после прохождения
// вопросов (страница обновляется) и по «Назад» открылась та же глава. Возврат из раздела — #from-45: глава, где стоит
// ссылка на раздел 45 (from=45 в её адресе), страница прокручена к ней; без выделения (§255). Без адреса справа — подсказка.
document.addEventListener('DOMContentLoaded', () => {
    const plan = document.querySelector('.study-plan');
    if (!plan) {
        return;
    }
    const panels = Array.from(plan.querySelectorAll('[data-panel]'));
    const show = number => {
        const current = panels.find(panel => panel.dataset.panel === number);
        panels.forEach(panel => panel.hidden = panel !== current);
        plan.querySelector('[data-plan-hint]').hidden = Boolean(current);
        plan.querySelectorAll('.study-item').forEach(item => {
            if (current && item.dataset.item === number) {
                item.setAttribute('aria-current', 'true');
            } else {
                item.removeAttribute('aria-current');
            }
        });
    };
    const open = () => {
        const from = location.hash.match(/^#from-(\d+)$/);
        const link = from && Array.from(plan.querySelectorAll('[data-panel] a[href]'))
            .find(each => new RegExp('[?&]from=' + from[1] + '(&|$)').test(each.getAttribute('href')));
        if (link) {
            const number = link.closest('[data-panel]').dataset.panel;
            show(number);
            link.scrollIntoView({block: 'center'});
        } else {
            show(location.hash.match(/^#item-(\d+)$/)?.[1]);
        }
    };
    window.addEventListener('hashchange', open);
    open();
});

// Перестановка строк списка (§207): <… data-reorder> — список, его строки — [data-section] с data-move-url, ручка ⠿ —
// .move-handle (draggable). Строка встаёт на новое место уже под мышью; отпущена — новое место уходит на сервер (before —
// номер следующей строки, пусто — последняя), Esc — строка возвращается. С клавиатуры — ↑ и ↓ на ручке. Сервер отказал
// или нет связи — страница открывается заново с сохранённым порядком.
document.querySelectorAll('[data-reorder]').forEach(list => {
    let moving = null;          // строка, которую тащат
    let next = null;            // строка под ней до перетаскивания
    let saving = Promise.resolve();     // запросы — по одному: быстрые ↑ ↑ ↑ сохраняются в своём порядке

    const save = (row, first) => {
        const before = row.nextElementSibling?.dataset.section ?? '';
        saving = saving.then(() => fetch(row.dataset.moveUrl, {method: 'POST', body: new URLSearchParams({before})}))
            .then(response => {
                // Первая строка другая — на странице раздела меняется и ссылка «следующая» внизу.
                if (!response.ok || (document.querySelector('.pager') && list.firstElementChild !== first)) {
                    location.reload();
                }
            }).catch(() => location.reload());
    };
    let firstBefore = null;

    list.addEventListener('dragstart', event => {
        if (!event.target.matches?.('.move-handle')) {
            return;     // тащат ссылку или выделенный текст
        }
        moving = event.target.closest('[data-section]');
        next = moving.nextElementSibling;
        firstBefore = list.firstElementChild;
        event.dataTransfer.effectAllowed = 'move';
        event.dataTransfer.setData('text/plain', '');       // без данных Firefox не начинает перетаскивание
        event.dataTransfer.setDragImage(moving, 0, 0);
        moving.classList.add('moving');
        list.classList.add('reordering');
    });
    // Место — по высоте мыши, где бы она ни была: попадать точно в список не нужно.
    document.addEventListener('dragover', event => {
        if (!moving) {
            return;
        }
        event.preventDefault();
        const below = Array.from(list.children).find(row => {
            const box = row.getBoundingClientRect();
            return row !== moving && event.clientY < box.top + box.height / 2;
        }) ?? null;
        if (below !== moving.nextElementSibling) {
            list.insertBefore(moving, below);
        }
    });
    document.addEventListener('drop', event => moving && event.preventDefault());
    list.addEventListener('dragend', event => {
        if (!moving) {
            return;
        }
        if (event.dataTransfer.dropEffect === 'none') {
            list.insertBefore(moving, next);
        } else if (moving.nextElementSibling !== next) {
            save(moving, firstBefore);
        }
        moving.classList.remove('moving');
        list.classList.remove('reordering');
        moving = null;
    });
    list.addEventListener('keydown', event => {
        const row = event.target.matches('.move-handle') ? event.target.closest('[data-section]') : null;
        const up = event.key === 'ArrowUp';
        const neighbour = row && (up ? row.previousElementSibling : event.key === 'ArrowDown' ? row.nextElementSibling : null);
        if (!neighbour) {
            return;
        }
        event.preventDefault();
        const first = list.firstElementChild;
        list.insertBefore(row, up ? neighbour : neighbour.nextElementSibling);
        event.target.focus();
        save(row, first);
    });
});

// Разделы, которые уже есть в источнике (§208, §210): до окна «Проверьте текст» — по окну на каждый, одно за другим.
// «Заменить» — согласие уходит с формой (скрытое поле replace включается); «Отменить» или Esc — строки этого раздела
// (data-from — data-to) убираются из текста. После последнего ответа открывается окно правки с тем, что осталось;
// не осталось ничего — не открывается. При сохранении (data-saving) текст уже правили: из него ничего не убирается,
// все согласия даны — сохраняется сразу, иначе — снова окно правки. EPUB и PDF без пометок
// (data-without-editor, §220, §221): вместо окна правки — сразу сохранение того, что осталось.
document.addEventListener('DOMContentLoaded', () => {
    const questions = Array.from(document.querySelectorAll('dialog.duplicate'));
    if (!questions.length) {
        return;
    }
    const editor = document.getElementById('editor-dialog');
    const form = editor.querySelector('form');
    const text = form.elements.markdown;
    const saving = questions[0].dataset.saving === 'true';
    const withoutEditor = questions[0].dataset.withoutEditor === 'true';
    const cancelled = [];

    const finish = () => {
        if (cancelled.length && !saving) {
            text.value = text.value.split('\n')
                .filter((line, index) => !cancelled.some(({from, to}) => index >= Number(from) && index < Number(to)))
                .join('\n');
            text.dispatchEvent(new Event('input', {bubbles: true}));     // предпросмотр — по оставшемуся тексту
        }
        const rest = text.value.trim();
        // В узел загружался он сам, все разделы под ним отменены — остался один его заголовок: загружать нечего.
        if (!rest || (form.elements.parentId.value && cancelled.length === questions.length && /^#.*$/.test(rest))) {
            return;
        }
        if (withoutEditor) {
            form.requestSubmit();
            return;
        }
        editor.showModal();
        if (saving && !cancelled.length) {
            form.requestSubmit();
        }
    };
    const ask = index => {
        const question = questions[index];
        if (!question) {
            finish();
            return;
        }
        const answer = replace => {
            question.close();
            if (replace) {
                form.querySelectorAll(`input[name="replace"][value="${question.dataset.section}"]`)
                    .forEach(field => field.disabled = false);
            } else {
                cancelled.push(question.dataset);
            }
            ask(index + 1);
        };
        question.querySelectorAll('[data-answer]').forEach(button =>
            button.addEventListener('click', () => answer(button.dataset.answer === 'replace')));
        question.addEventListener('cancel', event => {
            event.preventDefault();
            answer(false);
        });
        question.showModal();
    };
    ask(0);
});

// Окно «Добавить в план» (§225) и «Добавить из библиотеки» страницы плана (§226): кнопка data-plan-add → содержимое окна с
// сервера (data-url) → дерево разделов с флажками, тема, места в её плане. Подразделов в дереве нет (§228).
// Отмеченная глава берёт с собой разделы, снятая — снимает всё под собой, а если такие названия есть
// ещё («Summary»), — можно снять их все; раздел, который в плане уже есть, сам не отмечается — только щелчком по нему.
// Выбран пункт — «Материалом к пункту», группа или конец плана — «Новым пунктом»; выбор можно сменить.
// На странице плана: источник выбирается (data-add-source), место по умолчанию — открытый пункт, после добавления открыт
// пункт, куда встал раздел. Последние тема и источник помнятся в браузере.
document.addEventListener('click', async event => {
    const dialog = document.getElementById(event.target.closest('[data-plan-add]')?.dataset.planAdd);
    if (!dialog) {
        return;
    }
    dialog.textContent = 'Открываю…';
    dialog.showModal();
    try {
        const response = await fetch(dialog.dataset.url);
        dialog.innerHTML = response.ok ? await response.text() : 'Окно не открылось. Обновите страницу.';
    } catch {
        dialog.textContent = 'Нет связи с приложением.';
    }
    if (dialog.querySelector('[data-add-tree]')) {
        setUpPlanAdd(dialog.querySelector('form'));
    }
});

/** Выбор списка select помнится в браузере под именем key; при недоступном хранилище — просто не помнится. */
function rememberChoice(select, key) {
    try {
        const last = localStorage.getItem(key);
        if (Array.from(select.options).some(option => option.value === last)) {
            select.value = last;
        }
        select.addEventListener('change', () => localStorage.setItem(key, select.value));
    } catch { /* хранилище браузера недоступно */ }
}

/** Кусок HTML с сервера в box; ответ устарел (stale) — не подставляется. */
async function loadInto(box, url, stale) {
    box.textContent = 'Загружаю…';
    let html = null;
    try {
        const response = await fetch(url);
        html = response.ok ? await response.text() : null;
    } catch { /* нет связи — то же сообщение */ }
    if (stale()) {
        return;
    }
    if (html === null) {
        box.textContent = 'Не загрузилось. Обновите страницу.';
    } else {
        box.innerHTML = html;
    }
}

function setUpPlanAdd(form) {
    const tree = form.querySelector('[data-add-tree]');
    const places = form.querySelector('[data-add-places]');
    const topic = form.querySelector('[data-add-topic]');
    const source = form.querySelector('[data-add-source]');     // только на странице плана
    const submit = form.querySelector('button[type=submit]');
    const filter = form.querySelector('[data-add-filter]');
    const same = form.querySelector('[data-uncheck-same]');
    const fromSection = Boolean(form.elements.section);
    let items = [];             // разделы дерева (li)
    let levels = new Map();     // раздел → уровень от верха дерева, с 1

    const boxOf = item => item.querySelector(':scope > label input');
    const under = item => Array.from(item.querySelectorAll('li'));
    const above = item => item.parentElement.closest('li');
    const titleOf = item => boxOf(item).nextElementSibling.textContent.trim();
    const uncheck = item => [item, ...under(item)].forEach(each => boxOf(each).checked = false);
    // Раздел в плане уже есть — сам или раздел над ним: тот показывает и всё под собой.
    const inPlan = item => Boolean(item.querySelector(':scope > label .in-plan')) || levels.get(item) > 1 && inPlan(above(item));

    const changed = () => {
        same.hidden = true;
        const checked = items.filter(item => boxOf(item).checked);
        form.elements.sections.value = checked.map(item => item.dataset.node).join(',');
        const material = form.elements.material.value === 'true';
        submit.disabled = !checked.length || !places.querySelector('input') || material && !form.elements.place.value;
        // Со страницы плана — обратно к добавленному: #from-N открывает пункт со ссылкой на раздел N (переход с сервера
        // сохраняет эту часть адреса формы).
        const linked = checked.find(item => !under(item).some(nested => boxOf(nested).checked));
        form.action = topic.selectedOptions[0].dataset.action + (source && linked ? '#from-' + linked.dataset.node : '');
    };
    /** Отмечает вложенные отмеченного раздела; раскрывает раздел, если под ним что-то отмечено. */
    const spread = item => {
        under(item).forEach(nested => boxOf(nested).checked = !inPlan(nested));
        [item, ...under(item)].forEach(each =>
            each.classList.toggle('open', under(each).some(nested => boxOf(nested).checked)));
    };
    const markLinked = () => {
        const linked = new Set((places.querySelector('[data-linked]')?.dataset.linked ?? '').split(','));
        items.forEach(item => boxOf(item).nextElementSibling.classList.toggle('in-plan', linked.has(item.dataset.node)));
    };

    /** Новое дерево в окне: уровни, пометки «уже в плане». */
    const readTree = () => {
        items = Array.from(tree.querySelectorAll('li'));
        levels = new Map();
        items.forEach(item => levels.set(item, (levels.get(above(item)) ?? 0) + 1));
        filter.value = '';
        markLinked();
        changed();
    };

    tree.addEventListener('change', event => {
        const item = event.target.closest('li');
        if (event.target.checked) {
            spread(item);
            changed();
            return;
        }
        uncheck(item);
        changed();
        // «Summary» есть в каждой главе: снят один — предлагается снять все.
        const alike = items.filter(each => boxOf(each).checked && titleOf(each) === titleOf(item));
        same.hidden = !alike.length;
        same.textContent = 'снять все «' + titleOf(item) + '»';
        same.onclick = () => {
            alike.forEach(uncheck);
            changed();
        };
    });
    form.querySelector('[data-check-none]').addEventListener('click', () => {
        items.forEach(uncheck);
        changed();
    });
    // Поиск: разделы без совпадения (у себя и во вложенных) скрыты, у остальных вложенные раскрыты (found).
    filter.addEventListener('input', () => {
        const query = filter.value.trim().toLowerCase();
        items.forEach(item => {
            item.hidden = query !== '' && !item.textContent.toLowerCase().includes(query);
            item.classList.toggle('found', query !== '' && !item.hidden);
        });
    });
    filter.addEventListener('keydown', event => {
        if (event.key === 'Enter') {
            event.preventDefault();     // не отправлять форму
        }
    });

    /** Место — пункт, открытый на странице плана: он там N-й среди заголовков двух верхних уровней (Plan.Item). */
    const choosePlaceOfPage = () => {
        const number = Number(document.querySelector('.study-plan [data-panel]:not([hidden])')?.dataset.panel);
        const open = [];
        let count = 0;
        for (const place of places.querySelectorAll('input[data-level]')) {
            const level = Number(place.dataset.level);
            while (open.length && open.at(-1) >= level) {
                open.pop();
            }
            open.push(level);
            if (open.length <= 2 && ++count === number) {
                place.checked = true;
                form.elements.material.value = place.dataset.item;
                place.scrollIntoView({block: 'center'});
                return;
            }
        }
    };
    const loadPlaces = async () => {
        const option = topic.selectedOptions[0];
        await loadInto(places, option.dataset.places, () => topic.selectedOptions[0] !== option);
        form.elements.material.value = 'false';
        if (source) {
            choosePlaceOfPage();
        }
        markLinked();
        changed();
    };
    const loadTree = async () => {
        const option = source.selectedOptions[0];
        if (!option) {
            tree.textContent = 'В библиотеке пока нет источников.';
            return;
        }
        await loadInto(tree, option.dataset.tree, () => source.selectedOptions[0] !== option);
        if (!tree.textContent.trim()) {
            tree.textContent = 'Оглавление не загружено.';
        }
        readTree();
    };

    places.addEventListener('change', event => {
        form.elements.material.value = String(event.target.dataset.item === 'true');
        changed();
    });
    form.querySelectorAll('input[name=material]').forEach(choice => choice.addEventListener('change', changed));
    topic.addEventListener('change', loadPlaces);
    if (source) {
        rememberChoice(source, 'mindry-plan-add-source');
        source.addEventListener('change', loadTree);
        loadTree();
    } else {
        rememberChoice(topic, 'mindry-plan-add-topic');
        readTree();
        if (fromSection) {
            boxOf(items[0]).checked = true;
            spread(items[0]);
        }
    }
    loadPlaces();
}

// Ключевые понятия узла (§238): рамка под заголовком страницы (<aside data-concepts>). «Изменить» — и «Ключевые
// понятия» в кнопках, пока списка нет, — открывает поле: термин в строке. «Сохранить» отправляет текст без
// перезагрузки страницы (место чтения не теряется); сервер возвращает список после чистки (KeyConcepts) — его и
// показывает рамка. Пустой список прячет рамку и возвращает кнопку «Ключевые понятия».
//
// Подсветка в тексте (§241, решение владельца 22.12): все места каждого термина в тексте раздела отмечены всегда, без
// переключения. Ищется без учёта регистра, целым словом, с окончанием -s / -es у последнего слова, по всему абзацу —
// и через границы оформления. Заголовки не просматриваются; листинги кода (pre) — только для термина, которого в обычном
// тексте нет (§256).
const CONCEPT_SKIP = 'pre, h1, h2, h3, h4, h5, h6, mark, script, style';
const CONCEPT_BLOCK = 'p, li, td, th, dt, dd, blockquote, figcaption, pre, div, article';

function conceptPattern(term) {
    const words = term.replace(/`/g, '').trim().split(/\s+/).map(word => word.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'));
    return words.join('\\s+') + '(?:e?s)?';
}

/** @return текстовые узлы под root, которые подходят, — группами: подряд идущие узлы одного абзаца, ячейки или листинга */
function textGroups(root, accepts) {
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
    const groups = [];
    let block = null;
    while (walker.nextNode()) {
        const node = walker.currentNode;
        if (!accepts(node)) {
            continue;
        }
        const own = node.parentElement.closest(CONCEPT_BLOCK);
        if (!groups.length || own !== block) {
            groups.push([]);
            block = own;
        }
        groups.at(-1).push(node);
    }
    return groups;
}

/**
 * Отмечает термины в группе узлов. Ищет по тексту всей группы: термин бывает разбит оформлением — «main()» кодом, а
 * «method» обычным шрифтом (§256); тогда у одного места несколько отметок, по одной на узел.
 *
 * @param places места каждого термина — дополняются; место — его отметки по порядку
 */
function markGroup(nodes, terms, indexes, places) {
    // Длинные термины — раньше коротких: «single-line comment» не разбивается на «comment».
    const order = [...indexes].sort((a, b) => terms[b].length - terms[a].length);
    const patterns = order.map(index => new RegExp('^' + conceptPattern(terms[index]) + '$', 'i'));
    const any = new RegExp('(?<![\\w-])(?:' + order.map(index => conceptPattern(terms[index])).join('|') + ')(?![\\w-])', 'gi');
    const matches = Array.from(nodes.map(node => node.textContent).join('').matchAll(any), match => {
        const place = [];
        places[order[patterns.findIndex(pattern => pattern.test(match[0]))]].push(place);
        return {start: match.index, end: match.index + match[0].length, place};
    });
    let offset = 0;         // начало узла в тексте группы
    nodes.forEach(node => {
        const text = node.textContent;
        const pieces = [];
        let last = 0;
        matches.forEach(({start, end, place}) => {
            const from = Math.max(start - offset, 0);
            const to = Math.min(end - offset, text.length);
            if (from < to) {
                const mark = element('mark', 'concept-mark', text.slice(from, to));
                place.push(mark);
                pieces.push(document.createTextNode(text.slice(last, from)), mark);
                last = to;
            }
        });
        offset += text.length;
        if (pieces.length) {
            pieces.push(document.createTextNode(text.slice(last)));
            node.replaceWith(...pieces);
        }
    });
}

/**
 * Снимает прежние отметки и отмечает термины в тексте; термин, которого в обычном тексте нет, ищет в листингах (§256).
 *
 * @return места каждого термина по порядку текста; место — его отметки
 */
function markConcepts(article, terms) {
    article.querySelectorAll('mark.concept-mark').forEach(mark => mark.replaceWith(...mark.childNodes));
    article.normalize();
    const places = terms.map(() => []);
    if (!terms.length) {
        return places;
    }
    textGroups(article, node => !node.parentElement.closest(CONCEPT_SKIP))
        .forEach(nodes => markGroup(nodes, terms, terms.keys(), places));
    const missing = [...terms.keys()].filter(index => !places[index].length);
    if (missing.length) {
        textGroups(article, node => node.parentElement.closest('pre'))
            .forEach(nodes => markGroup(nodes, terms, missing, places));
    }
    return places;
}

document.addEventListener('DOMContentLoaded', () => {
    const box = document.querySelector('[data-concepts]');
    if (!box) {
        return;
    }
    const article = document.querySelector('main article.unit:not(.preview)');
    const list = box.querySelector('[data-concepts-list]');
    const form = box.querySelector('[data-concepts-form]');
    const error = box.querySelector('[data-concepts-error]');
    const editButton = box.querySelector('[data-concepts-edit]');
    const add = document.querySelector('[data-concepts-add]');
    // Выделение места, к которому перешли по термину, снимает щелчок в любом месте страницы (§257): сам термин после
    // перехода уже не виден. Щелчок по термину не в счёт — он выделяет новое место.
    const clearCurrent = () => document.querySelectorAll('mark.concept-mark.current')
        .forEach(mark => mark.classList.remove('current'));
    document.addEventListener('click', event => {
        if (!event.target.closest('.concept-term')) {
            clearCurrent();
        }
    });
    // Термины рамки и отметки в тексте — заново. Термин — кнопка (решение владельца 22.12, §243): щелчок прокручивает к
    // его первому месту в тексте и выделяет его — уточнить определение, не ища вручную; нет в тексте — кнопка серая.
    const render = terms => {
        const found = article ? markConcepts(article, terms) : terms.map(() => []);
        list.replaceChildren(...terms.map((term, index) => {
            const item = element('li');
            const button = element('button', 'concept-term', term);
            button.type = 'button';
            const first = found[index][0];
            button.disabled = !first;
            button.title = first ? 'Перейти к первому месту в тексте' : 'В тексте не найдено';
            button.addEventListener('click', () => {
                clearCurrent();
                first.forEach(mark => mark.classList.add('current'));
                first[0].scrollIntoView({block: 'center', behavior: 'smooth'});
            });
            item.append(button);
            return item;
        }));
    };
    render([...list.children].map(item => item.textContent.trim()));
    const close = () => {
        form.hidden = true;
        list.hidden = false;
        editButton.hidden = false;
        box.hidden = !list.children.length;
        add.hidden = !box.hidden;
    };
    const edit = () => {
        form.elements.text.value = [...list.children].map(item => item.textContent).join('\n');
        error.hidden = true;
        list.hidden = true;
        editButton.hidden = true;
        form.hidden = false;
        box.hidden = false;
        add.hidden = true;
        form.elements.text.focus();
    };
    editButton.addEventListener('click', edit);
    add.addEventListener('click', edit);
    form.querySelector('[data-concepts-cancel]').addEventListener('click', close);
    form.addEventListener('submit', async event => {
        event.preventDefault();
        const response = await post(box.dataset.conceptsUrl, new URLSearchParams({text: form.elements.text.value}));
        if (!response.ok) {
            error.textContent = response.status === 400 ? await response.text() : 'Не сохранено: ошибка ' + response.status;
            error.hidden = false;
            return;
        }
        render(await response.json());
        close();
    });
});

// «Подготовить» раздел к обучению в плане (§238): кнопка раздела (data-prepare-open) открывает окно с его названием,
// ссылкой на текст (.md) и полем для ключевых понятий. «Сохранить» отправляет список туда же, куда рамка на странице
// раздела; после сохранения план перезагружается на том же пункте (#item-N в адресе) — «Подготовить» у раздела уходит.
document.addEventListener('DOMContentLoaded', () => {
    const dialog = document.getElementById('prepare-dialog');
    if (!dialog) {
        return;
    }
    const form = dialog.querySelector('[data-prepare-form]');
    const error = dialog.querySelector('[data-prepare-error]');
    let conceptsUrl = null;
    // Раздел уже подготовлен (§240, «Редактировать») — в поле его нынешний список.
    document.querySelectorAll('[data-prepare-open]').forEach(button => button.addEventListener('click', async () => {
        conceptsUrl = button.dataset.conceptsUrl;
        dialog.querySelector('[data-prepare-title]').textContent = button.dataset.title;
        dialog.querySelector('[data-prepare-text]').href = button.dataset.textUrl;
        const questions = dialog.querySelector('[data-prepare-questions]');
        questions.href = button.dataset.questionsUrl;
        // Число — с сервера: папка prepared/ загружает вопросы, пока страница плана открыта (§250); сбой — число страницы.
        const count = await fetch(button.dataset.countUrl);
        questions.textContent = 'Вопросы раздела (' + (count.ok ? await count.json() : button.dataset.questions) + ')';
        form.elements.text.value = button.dataset.prepared === 'true'
            ? (await (await fetch(conceptsUrl)).json()).join('\n') : '';
        error.hidden = true;
        dialog.showModal();
    }));
    form.addEventListener('submit', async event => {
        event.preventDefault();
        const response = await post(conceptsUrl, new URLSearchParams({text: form.elements.text.value}));
        if (!response.ok) {
            error.textContent = response.status === 400 ? await response.text() : 'Не сохранено: ошибка ' + response.status;
            error.hidden = false;
            return;
        }
        location.reload();
    });
});
