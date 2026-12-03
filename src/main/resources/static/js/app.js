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
// (адрес его оглавления: сервер отдаёт кусок HTML); раздел — кнопка data-insert (строка плана). Строка встаёт
// отдельной строкой после строки с курсором, а пока пользователь не ставил курсор в поле — в конец плана.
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
        filter.addEventListener('input', () => {
            const query = filter.value.trim().toLowerCase();
            outline.querySelectorAll('.picker-tree li').forEach(item =>
                item.hidden = query !== '' && !item.textContent.toLowerCase().includes(query));
        });
        // Курсор поставлен пользователем (щелчок или клавиши в поле): до этого selectionStart — 0, начало плана.
        ['mouseup', 'keyup'].forEach(name => editor.addEventListener(name, () => editor.dataset.cursorPlaced = 'true'));
        const showSources = () => {
            sources.hidden = false;
            outline.hidden = true;
        };
        dialog.addEventListener('click', event => {
            const source = event.target.closest('[data-picker-source]');
            const choice = event.target.closest('[data-insert]');
            if (source) {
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
                insertLine(editor, choice.dataset.insert);
            }
        });
    });
});

function insertLine(editor, line) {
    const text = editor.value;
    let end = editor.dataset.cursorPlaced ? text.indexOf('\n', editor.selectionStart) : text.length;
    if (end < 0) {
        end = text.length;
    }
    const lineStart = text.lastIndexOf('\n', end - 1) + 1;
    const insert = (text.slice(lineStart, end).trim() ? '\n' : '') + line;
    editor.focus();
    editor.setSelectionRange(end, end);
    // insertText — как ввод с клавиатуры: вставка попадает в историю поля (Ctrl+Z её отменяет) и сама даёт событие
    // input (предпросмотр обновляется). Браузер без этой команды — запасной путь без истории.
    // Команда пишет в поле с фокусом: если фокус не в поле плана — тоже запасной путь, а не вставка в чужое поле.
    if (document.activeElement !== editor || !document.execCommand('insertText', false, insert)) {
        editor.setRangeText(insert, end, end, 'end');
        editor.dispatchEvent(new Event('input'));
    }
    editor.dataset.cursorPlaced = 'true';
}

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

