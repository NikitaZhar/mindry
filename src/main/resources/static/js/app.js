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

function post(url, body, type) {
    return fetch(url, {method: 'POST', headers: type ? {'Content-Type': type} : {}, body: body});
}

document.addEventListener('DOMContentLoaded', () => {
    const dialog = document.getElementById('quiz-dialog');
    const opener = document.querySelector('[data-quiz-open]');
    if (!dialog || !opener) {
        return;
    }
    const body = dialog.querySelector('.quiz-body');
    let cards = [];
    let index = 0;
    let score = 0;
    let mistakes = [];
    let review = false;
    let recorded = false;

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
        const question = element('p', 'quiz-question', card.question);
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
        const next = element('button', 'secondary', index + 1 < cards.length ? 'Next' : 'Finish');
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
            const comment = Object.assign(element('textarea', 'quiz-comment'),
                {placeholder: 'Ваш комментарий к вопросу — сохраняется', value: card.comment || ''});
            comment.addEventListener('change', () => {
                card.comment = comment.value;
                post(dialog.dataset.answerUrl + card.id + '/comment', comment.value, 'text/plain;charset=UTF-8');
            });
            result.append(comment);
            check.disabled = true;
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

    function finish() {
        const summary = element('div', 'quiz-summary');
        summary.append(element('p', 'quiz-question', 'Score: ' + score + ' / ' + cards.length
            + ' (' + Math.round(score * 100 / cards.length) + '%)'));
        const buttons = element('div', 'actions');
        if (mistakes.length > 0) {
            const again = element('button', '', 'Review mistakes (' + mistakes.length + ')');
            again.type = 'button';
            const wrong = mistakes.slice();
            again.addEventListener('click', () => start(wrong, true));
            buttons.append(again);
        }
        const close = element('button', 'secondary', 'Close');
        close.type = 'button';
        close.addEventListener('click', () => dialog.close());
        buttons.append(close);
        body.append(summary, buttons);
    }

    opener.addEventListener('click', async () => {
        const response = await fetch(dialog.dataset.quizUrl);
        dialog.showModal();
        start(await response.json(), false);
    });
    dialog.addEventListener('close', () => {
        if (recorded) {
            location.reload();
        }
    });
});

// Вставка из библиотеки в редактор плана: <dialog data-picker="id textarea">. Источник — кнопка data-picker-source
// (адрес его оглавления: сервер отдаёт кусок HTML); раздел — кнопка data-insert (строка плана). Материал встаёт к
// пункту плана (insertMaterial): новой строкой внутри пункта с курсором; иначе — отдельной строкой после строки с
// курсором, а пока пользователь не ставил курсор в поле — в конец плана.
// Окно помнит открытый источник и прокрутку: следующий раздел того же источника — без повторного выбора. Поле
// «Найти раздел…» оставляет строки, в названии которых (или у вложенных) есть набранный текст.
document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('dialog[data-picker]').forEach(dialog => {
        const editor = document.getElementById(dialog.dataset.picker);
        const sources = dialog.querySelector('.picker-sources');
        const outline = dialog.querySelector('.picker-outline');
        const filter = dialog.querySelector('.picker-filter');
        const tree = outline.querySelector('.picker-tree');
        let scrolled = 0;
        tree.addEventListener('scroll', () => scrolled = tree.scrollTop);
        document.querySelectorAll('[data-picker-open="' + dialog.id + '"]').forEach(opener =>
            opener.addEventListener('click', () => {
                dialog.showModal();
                tree.scrollTop = scrolled;
            }));
        // Поиск: строки без совпадения (у себя и во вложенных) скрываются, у остальных вложенные раскрываются (found).
        filter.addEventListener('input', () => {
            const query = filter.value.trim().toLowerCase();
            outline.querySelectorAll('.picker-tree li').forEach(item => {
                item.hidden = query !== '' && !item.textContent.toLowerCase().includes(query);
                item.classList.toggle('found', query !== '' && !item.hidden);
            });
        });
        // Курсор поставлен пользователем (щелчок или клавиши в поле): до этого selectionStart — 0, начало плана, и
        // кнопка «Вставить из библиотеки» недоступна — иначе материал ушёл бы в конец плана, вне экрана (§107).
        const openers = document.querySelectorAll('[data-picker-open="' + dialog.id + '"]');
        openers.forEach(opener => opener.disabled = !editor.dataset.cursorPlaced);
        ['mouseup', 'keyup'].forEach(name => editor.addEventListener(name, () => {
            editor.dataset.cursorPlaced = 'true';
            openers.forEach(opener => opener.disabled = false);
        }));
        const showSources = () => {
            sources.hidden = false;
            outline.hidden = true;
        };
        dialog.addEventListener('click', event => {
            const source = event.target.closest('[data-picker-source]');
            const choice = event.target.closest('[data-insert]');
            const toggle = event.target.closest('.picker-toggle');
            if (toggle) {
                toggle.parentElement.classList.toggle('open');
            } else if (source) {
                // Ошибка сервера (источник удалён) или сети — сообщение вместо оглавления, а не страница ошибки.
                filter.value = '';
                scrolled = 0;
                fetch(source.dataset.pickerSource)
                    .then(response => response.ok ? response.text() : Promise.reject(response.status))
                    .then(html => tree.innerHTML = html)
                    .catch(() => tree.textContent = 'Оглавление не загрузилось. Обновите страницу.')
                    .finally(() => {
                        sources.hidden = true;
                        outline.hidden = false;
                    });
            } else if (event.target.closest('[data-picker-back]')) {
                showSources();
            } else if (choice) {
                // Сначала закрыть окно: пока модальное окно открыто, поле плана за ним не получает фокус, и вставка
                // ушла бы в поле «Найти раздел…».
                dialog.close();
                insertMaterial(editor, choice.dataset.insert);
            }
        });
    });
});

/**
 * Материал из библиотеки — в пункт плана с курсором, новой строкой внутри пункта (§103): пункт — тема урока, под ней
 * строки материалов; новая строка внутри пункта — «\» в конце предыдущей (жёсткий перенос CommonMark) и отступ пункта.
 * Выделен текст в пункте (например, «[Lauret, гл. 2](https://…)» или прежняя строка материала под темой) — он уходит
 * вместе с разделителем « — » перед ним, ссылка встаёт на его место новой строкой; текст после выделения, если есть, —
 * строкой ниже; выделение внутри маркера «- » не считается. Без выделения — новой
 * строкой в конце пункта (строки с отступом под ним — его продолжение). Курсор не в пункте списка или не ставился —
 * отдельной строкой, как раньше (insertLine).
 *
 * @param line строка плана с сервера: «- 📖 [Раздел](/sections/N) — Источник»
 */
function insertMaterial(editor, line) {
    const text = editor.value;
    const lines = text.split('\n');
    const {selectionStart: start, selectionEnd: end} = editor;
    const continuation = each => /^\s+\S/.test(each) && !LIST_ITEM.test(each);
    let index = text.slice(0, start).split('\n').length - 1;
    while (index > 0 && continuation(lines[index])) {
        index--;
    }
    if (!editor.dataset.cursorPlaced || !LIST_ITEM.test(lines[index])) {
        insertLine(editor, line);
        return;
    }
    const marker = lines[index].match(LIST_ITEM)[1];
    const indent = marker.replace(/./g, ' ');
    const material = indent + line.replace(/^- /, '');
    const lineEnd = position => {
        const found = text.indexOf('\n', position);
        return found < 0 ? text.length : found;
    };
    const breakAfter = before => before.replace(/\s+$/, '').endsWith('\\') ? '\n' : '\\\n';
    const lineStart = text.lastIndexOf('\n', start - 1) + 1;
    const itemStart = index === 0 ? 0 : lines.slice(0, index).join('\n').length + 1;
    const minimum = lineStart + (lineStart === itemStart ? marker.length : 0);   // маркер «- » не срезается
    if (end > Math.max(start, minimum)) {
        const before = text.slice(lineStart, start);
        let cut = Math.max(minimum, start - before.match(/\s*(?:[—–-]\s*)?$/)[0].length);
        // Выделение с начала строки-продолжения (прежний материал под темой): перенос — в конец строки над ней.
        if (lineStart !== itemStart && !text.slice(lineStart, cut).trim()) {
            cut = lineStart - 1;
        }
        const head = text.slice(text.lastIndexOf('\n', cut - 1) + 1, cut);
        const tail = text.slice(end, lineEnd(end));
        const rest = tail.trim() ? '\\\n' + indent + tail.trim() : '';
        insertText(editor, cut, lineEnd(end), breakAfter(head) + material + rest);
        return;
    }
    let last = index;
    while (last + 1 < lines.length && continuation(lines[last + 1])) {
        last++;
    }
    const itemEnd = lines.slice(0, last + 1).join('\n').length;
    const trimmed = lines[last].replace(/\s+$/, '');
    insertText(editor, itemEnd - lines[last].length + trimmed.length, itemEnd, breakAfter(trimmed) + material);
}

/** Строка пункта списка; группа 1 — отступ и маркер с пробелом (их ширина — отступ продолжения пункта). */
const LIST_ITEM = /^(\s*[-*+] )\S/;

function insertLine(editor, line) {
    const text = editor.value;
    let end = editor.dataset.cursorPlaced ? text.indexOf('\n', editor.selectionStart) : text.length;
    if (end < 0) {
        end = text.length;
    }
    const lineStart = text.lastIndexOf('\n', end - 1) + 1;
    const insert = (text.slice(lineStart, end).trim() ? '\n' : '') + line;
    insertText(editor, end, end, insert);
    editor.dataset.cursorPlaced = 'true';
}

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
// странице → «Вставить»: область рисуется заново крупнее (ORIGINAL_CROP_SCALE) и уходит на сервер как картинка из
// буфера (uploadImage) — встаёт в текст на место курсора или вместо выделенного текста.
const ORIGINAL_CROP_SCALE = 2;          // вырезка — 2 точки картинки на точку PDF (144 на дюйм): чётко и на Retina
const ORIGINAL_SYNC_DELAY_MS = 300;     // синхронизация — через столько после последнего движения курсора
const ORIGINAL_PROBE_WORDS = 8;         // столько первых слов абзаца ищется в книге
const ORIGINAL_MIN_WORDS = 4;           // в абзаце меньше слов — ищется абзац выше (заголовок «5.2», рисунок)
const ORIGINAL_MAX_PARAGRAPHS = 20;     // выше стольких абзацев не поднимаемся
const ORIGINAL_MIN_FRAME_PX = 8;        // рамка уже — случайный щелчок, а не выделение
const ORIGINAL_STATUS_EVERY = 25;       // строка состояния и повтор поиска — после стольких прочитанных страниц
const ORIGINAL_PAGE_KEY = 'mindry.original.page.';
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

document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('section.original').forEach(pane => {
        const editor = pane.closest('.editor').querySelector('textarea');
        const preview = pane.closest('.editor').querySelector('.preview');
        const toggle = pane.closest('form').querySelector('.pane-toggle');
        const [file, name, prev, next, pageField, count, status, view, sheet, canvas, mark, frame, insert] =
            ['file', 'name', 'prev', 'next', 'page', 'count', 'status', 'view', 'sheet', 'canvas', 'mark',
                'frame', 'insert'].map(key => pane.querySelector('[data-original-' + key + ']'));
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
            frame.hidden = true;
            insert.hidden = true;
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
            if (original && doc) {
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
        sheet.addEventListener('mousedown', event => {
            if (!doc || event.button !== 0 || event.target === insert) {
                return;
            }
            event.preventDefault();
            const box = sheet.getBoundingClientRect();
            origin = {x: event.clientX - box.left, y: event.clientY - box.top};
            insert.hidden = true;
            drawFrame({left: origin.x, top: origin.y, width: 0, height: 0});
        });
        window.addEventListener('mousemove', event => {
            if (!origin) {
                return;
            }
            const box = sheet.getBoundingClientRect();
            const x = Math.min(Math.max(event.clientX - box.left, 0), box.width);
            const y = Math.min(Math.max(event.clientY - box.top, 0), box.height);
            drawFrame({left: Math.min(origin.x, x), top: Math.min(origin.y, y),
                width: Math.abs(x - origin.x), height: Math.abs(y - origin.y)});
        });
        window.addEventListener('mouseup', () => {
            if (!origin) {
                return;
            }
            origin = null;
            if (frameBox.width < ORIGINAL_MIN_FRAME_PX || frameBox.height < ORIGINAL_MIN_FRAME_PX) {
                clearFrame();
                return;
            }
            Object.assign(insert.style, {left: frameBox.left + frameBox.width + 'px', top: frameBox.top + frameBox.height + 'px'});
            insert.hidden = false;
        });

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
            const start = editor.selectionStart;
            const end = editor.selectionEnd;
            insert.disabled = true;
            try {
                await uploadImage(editor, await crop(frameBox), start, end);
                clearFrame();
            } finally {
                insert.disabled = false;
            }
        });

        // Пометка «проверить» открыта из списка над редактором — колонка «Оригинал» на её странице (без файла — откроется
        // на ней, когда файл выбран).
        pane.addEventListener('original-page', event => {
            pane.dataset.startPage = event.detail;
            if (pane.hidden) {
                pane.hidden = false;
                preview.hidden = true;
                toggle.querySelectorAll('[data-pane]').forEach(each =>
                    each.setAttribute('aria-pressed', String(each.dataset.pane === 'original')));
            }
            if (doc) {
                lastProbe = null;
                show(event.detail);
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
    if (fix !== undefined && reason.startsWith(DOUBT_MISSING) && containsLine(text.replace(DOUBT, ' '), fix)) {
        return {from: match.index, to: end, insert: '', note: 'Строка уже есть в тексте — пометка снята, текст не менялся.'};
    }
    if (fix !== undefined) {
        return {from: match.index, to: end, insert: fix};
    }
    if (reason.startsWith('сноска без текста')) {
        // Ссылка на сноску в конце цитаты — верхний индекс; цитата — в абзаце перед пометкой.
        const reference = quote.match(/\[\^([^\]]+)\]$/);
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
        // «Исправить» доступна только у пометки, выделенной «Следующей» (§115): после исправления — недоступна, к
        // следующей пометке ведёт «Следующая».
        const selected = () => Array.from(editor.value.matchAll(DOUBT)).find(each => each.index === editor.selectionStart
            && each.index + each[0].length === editor.selectionEnd);
        const refresh = () => fix.disabled = !selected();
        const render = () => {
            const total = Array.from(editor.value.matchAll(DOUBT)).length;
            list.hidden = total === 0;
            count.textContent = 'Проверить: ' + total;
        };
        const select = match => {
            editor.focus();
            editor.setSelectionRange(match.index, match.index + match[0].length);
            note.textContent = '';
            refresh();
            const line = editor.value.slice(0, match.index).split('\n').length - 1;
            editor.scrollTop = Math.max(0, (lineOffsets(editor)[line] || 0) - editor.clientHeight / 3);
            if (match[1] && pane) {
                pane.dispatchEvent(new CustomEvent('original-page', {detail: Number(match[1])}));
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
            if (!match) {
                refresh();
                return;
            }
            const change = doubtFix(editor.value, match);
            if (!change) {
                note.textContent = 'Готового исправления нет — поправьте по оригиналу и удалите пометку.';
                return;
            }
            insertText(editor, change.from, change.to, change.insert);
            // Вставленное — выделено: видно, что встало в текст; страница книги уже открыта «Следующей».
            editor.setSelectionRange(change.from, change.from + change.insert.length);
            note.textContent = change.insert ? 'Вставлено и выделено — сверьте место с оригиналом.' : change.note;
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
    });
});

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
            editor.dataset.cursorPlaced = 'true';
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
// В других браузерах — обычное поле файла.
document.addEventListener('DOMContentLoaded', () => {
    if (!('showOpenFilePicker' in window && 'indexedDB' in window)) {
        return;
    }
    document.querySelectorAll('input[type="file"][data-book-source]').forEach(input =>
        input.addEventListener('click', async event => {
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

// Ссылки на другие сайты — в новой вкладке (§108): в тексте разделов, плане, предпросмотре, карточке источника. Сохранённый
// HTML не меняется — вкладка выбирается при щелчке: адрес ссылки с другим сервером, чем у приложения.
document.addEventListener('click', event => {
    const link = event.target.closest('a[href]');
    if (link && link.origin !== location.origin && /^https?:$/.test(link.protocol)) {
        link.target = '_blank';
        link.rel = 'noopener';
    }
});

// Возврат из раздела в план: адрес страницы темы с #from-45 — раскрыть узлы плана, где стоит материал-ссылка на
// раздел 45 (from=45 в её адресе), и показать его посреди экрана с подсветкой.
document.addEventListener('DOMContentLoaded', () => {
    const match = location.hash.match(/^#from-(\d+)$/);
    if (!match) {
        return;
    }
    const pattern = new RegExp('[?&]from=' + match[1] + '(&|$)');
    const link = Array.from(document.querySelectorAll('.plan a[href]')).find(each => pattern.test(each.getAttribute('href')));
    if (!link) {
        return;
    }
    for (let node = link.closest('details'); node; node = node.parentElement.closest('details')) {
        node.open = true;
    }
    link.classList.add('plan-current');
    link.scrollIntoView({block: 'center'});
});

