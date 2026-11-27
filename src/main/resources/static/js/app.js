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

// Окно «Добавить раздел»: переключатель режима (<input name="mode">) показывает блок своего режима (data-mode).
document.addEventListener('change', event => {
    if (event.target.name !== 'mode') {
        return;
    }
    event.target.form.querySelectorAll('[data-mode]')
        .forEach(part => part.hidden = part.dataset.mode !== event.target.value);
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
