/*
 * Našeptávač produktu v detailu nové objednávky.
 *
 * Seznam produktů vykreslí server (Thymeleaf) do <ul>; tady se jen filtruje.
 * Hledá se podle kódu i názvu bez ohledu na velikost písmen a diakritiku,
 * produkty, jejichž kód hledaným textem začíná, jsou nahoře. Vybraný produkt
 * se zapíše do skrytého pole productId, které formulář odešle jako dřív.
 */
(function () {
    const picker = document.querySelector('[data-picker]');
    if (!picker) {
        return;
    }
    const input = picker.querySelector('[data-picker-input]');
    const value = picker.querySelector('[data-picker-value]');
    const list = picker.querySelector('.picker-list');
    const empty = list.querySelector('.picker-empty');
    const options = Array.from(list.querySelectorAll('.picker-option'));
    const priceInput = picker.closest('form').querySelector('[name=unitPrice]');
    const pricePlaceholder = priceInput.placeholder;
    let active = -1;

    const normalize = s => s.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim();
    options.forEach(o => {
        o.code = normalize(o.dataset.code);
        o.text = o.code + ' ' + normalize(o.dataset.name);
    });

    function visible() {
        return options.filter(o => !o.hidden);
    }

    function filter() {
        const q = normalize(input.value);
        // kód začíná hledaným textem → nahoru, ostatní shody pod ně
        const starts = [], contains = [];
        options.forEach(o => {
            o.hidden = true;
            if (o.code.startsWith(q)) {
                starts.push(o);
            } else if (o.text.includes(q)) {
                contains.push(o);
            }
        });
        [...starts, ...contains].forEach(o => {
            o.hidden = false;
            list.insertBefore(o, empty);
        });
        empty.hidden = starts.length + contains.length > 0;
        setActive(q && visible().length ? 0 : -1);
        open();
    }

    function setActive(i) {
        const shown = visible();
        options.forEach(o => o.classList.remove('active'));
        active = i;
        if (i >= 0 && shown[i]) {
            shown[i].classList.add('active');
            shown[i].scrollIntoView({block: 'nearest'});
        }
    }

    function open() {
        list.hidden = false;
        input.setAttribute('aria-expanded', 'true');
    }

    function close() {
        list.hidden = true;
        input.setAttribute('aria-expanded', 'false');
    }

    function select(o) {
        value.value = o.dataset.id;
        input.value = o.dataset.code + ' — ' + o.dataset.name;
        input.setCustomValidity('');
        priceInput.placeholder = 'ceník ' + o.querySelector('.picker-price').textContent;
        close();
    }

    // přesně napsaný kód se vybere sám, i bez kliknutí do seznamu
    function selectExactCode() {
        const q = normalize(input.value);
        const exact = options.find(o => o.code === q);
        if (exact) {
            select(exact);
        }
    }

    input.addEventListener('input', () => {
        value.value = '';
        input.setCustomValidity('');
        priceInput.placeholder = pricePlaceholder;
        filter();
    });
    input.addEventListener('focus', filter);
    input.addEventListener('blur', () => {
        if (!value.value) {
            selectExactCode();
        }
        close();
    });
    input.addEventListener('keydown', e => {
        const shown = visible();
        if (e.key === 'ArrowDown') {
            e.preventDefault();
            open();
            setActive(Math.min(active + 1, shown.length - 1));
        } else if (e.key === 'ArrowUp') {
            e.preventDefault();
            setActive(Math.max(active - 1, 0));
        } else if (e.key === 'Enter' && !list.hidden) {
            // Enter v otevřeném seznamu vybírá produkt, formulář se neodešle
            e.preventDefault();
            if (shown[active]) {
                select(shown[active]);
                const quantity = picker.closest('form').querySelector('[name=quantity]');
                quantity.focus();
                quantity.select();  // psaní rovnou přepíše výchozí 1
            }
        } else if (e.key === 'Escape') {
            close();
        }
    });
    // mousedown místo click: přijde dřív než blur, který seznam zavře
    list.addEventListener('mousedown', e => {
        const o = e.target.closest('.picker-option');
        if (o) {
            e.preventDefault();
            select(o);
        }
    });

    picker.closest('form').addEventListener('submit', e => {
        if (!value.value) {
            selectExactCode();
        }
        if (!value.value) {
            e.preventDefault();
            input.setCustomValidity('Vyberte produkt ze seznamu.');
            input.reportValidity();
        }
    });
})();
