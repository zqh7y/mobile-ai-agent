'use strict';

// Everything that can be pressed. The script decides nothing itself: it tells the app what was touched, by number, and
// the app sends the next version of the page.

/** [outer] is the whole thing, [touch] the element inside that takes the press. Often they are the same. */
function listen(outer, touch) {
    outer.classList.add('thing');
    outer.own.touch = touch;
    touch.addEventListener('click', function (event) {
        // A link goes nowhere, and a press on a star doesn't open its row.
        if (touch.tagName === 'A') event.preventDefault();
        if (!outer.own.part.off && !outer.own.held) phone.press(outer.own.part.n);
    });
    return outer;
}

/** Holding: a finger that stays, or an accessibility service that asks for it. A browser may tell the same twice. */
function holdable(own) {
    let down = false;
    let timer = 0;
    const hold = function () {
        window.clearTimeout(timer);
        if (own.held) return;
        own.held = down;
        if (own.part.hold && !own.part.off) phone.hold(own.part.n);
    };
    const stop = function () {
        down = false;
        window.clearTimeout(timer);
        // The click that comes when the finger lifts is not a press. The next one is.
        window.setTimeout(function () { own.held = false; }, 300);
    };
    own.touch.addEventListener('touchstart', function () {
        down = true;
        own.held = false;
        window.clearTimeout(timer);
        timer = window.setTimeout(hold, 500);
    }, { passive: true });
    own.touch.addEventListener('touchmove', function () { window.clearTimeout(timer); }, { passive: true });
    own.touch.addEventListener('touchend', stop);
    own.touch.addEventListener('touchcancel', stop);
    own.touch.addEventListener('contextmenu', function (event) {
        event.preventDefault();
        hold();
    });
}

function describe(outer, part) {
    const own = outer.own;
    const touch = own.touch;
    own.part = part;
    if (part.hold && !own.holds) {
        own.holds = true;
        holdable(own);
    }
    outer.style.minHeight = part.height + 'px';
    classes(outer, { on: part.on, off: part.off });
    attribute(touch, 'id', part.id);
    attribute(touch, 'aria-label', part.label);
    if ('disabled' in touch) touch.disabled = !!part.off;
    else attribute(touch, 'aria-disabled', part.off ? 'true' : null);
}

/** A real element, or a div on pages that were not made with care. */
function simple(tag, name) {
    const target = element(made.tidy ? tag : 'div', name);
    if (target.tagName === 'A') target.href = '#';
    return listen(target, target);
}

kinds.button = {
    make: function () { return simple('button', 'button'); },
    fill: function (target, part) {
        describe(target, part);
        classes(target, { filled: part.loud === 'filled', outlined: part.loud === 'outlined' });
        write(target, part.text || '');
    },
};

kinds.link = {
    make: function () { return simple('a', 'link'); },
    fill: function (target, part) {
        describe(target, part);
        write(target, part.text || '');
    },
};

kinds.icon = {
    make: function () { return simple('button', 'icon'); },
    fill: function (target, part) {
        describe(target, part);
        target.style.minWidth = part.height + 'px';
        sign(target, part.icon);
    },
};

kinds.day = {
    make: function () { return simple('button', 'day'); },
    fill: function (target, part) {
        describe(target, part);
        if (part.icon) write(target, '');
        else write(target, part.text || '');
        sign(target, part.icon);
        attribute(target, 'aria-pressed', part.on ? 'true' : null);
    },
};

kinds.tab = {
    make: function () {
        const target = simple('button', 'tab');
        if (made.tidy) target.setAttribute('role', 'tab');
        target.appendChild(element('span'));
        return target;
    },
    fill: function (target, part) {
        describe(target, part);
        if (made.tidy) attribute(target, 'aria-selected', part.on ? 'true' : 'false');
        write(target.lastChild, part.text || '');
        sign(target, part.icon);
    },
};

/** The texts of a line: a title, maybe a second line, and something short at the end. */
function lineOfTexts(main) {
    const texts = main.appendChild(element('div', 'texts'));
    main.own.words = [
        texts.appendChild(element('div')),
        texts.appendChild(element('div', 'text-small')),
        main.appendChild(element('div', 'text-small')),
    ];
}

function fillLine(main, part) {
    const ids = part.ids || {};
    [['text', 'title'], ['sub', 'sub'], ['side', 'side']].forEach(function (names, i) {
        const text = part[names[0]];
        const word = main.own.words[i];
        write(word, text || '');
        classes(word, { gone: !text, off: part.off });
        attribute(word, 'id', ids[names[1]]);
    });
    classes(main, { on: part.on });
    sign(main, part.icon);
}

kinds.row = {
    make: function () {
        const outer = element('div', 'row');
        const main = element(made.tidy ? 'a' : 'div', 'main');
        if (made.tidy) main.href = '#';
        lineOfTexts(main);
        outer.appendChild(main);
        return listen(outer, main);
    },
    fill: function (target, part) {
        describe(target, part);
        fillLine(target.own.touch, part);
        const old = target.children[1];
        if (!part.end) return;
        const end = fit(old, part.end);
        if (end !== old) target.appendChild(end);
    },
};

/** Checkboxes change by themselves when they are pressed. The page of the app has the last word. */
function boxed(outer, type) {
    const input = element('input');
    input.type = type;
    return listen(outer, input);
}

kinds.switch = {
    make: function () {
        const outer = element('label', 'row');
        const main = outer.appendChild(element('div', 'main'));
        lineOfTexts(main);
        boxed(outer, 'checkbox');
        if (made.tidy) outer.own.touch.setAttribute('role', 'switch');
        main.appendChild(outer.own.touch);
        return outer;
    },
    fill: function (target, part) {
        describe(target, part);
        fillLine(target.firstChild, part);
        target.own.touch.checked = !!part.on;
    },
};

function checkable(type) {
    return {
        make: function () {
            const outer = boxed(element('label', 'check'), type);
            outer.appendChild(outer.own.touch);
            outer.appendChild(element('span'));
            return outer;
        },
        fill: function (target, part) {
            describe(target, part);
            write(target.lastChild, part.text || '');
            target.own.touch.checked = !!part.on;
        },
    };
}

kinds.check = checkable('checkbox');
kinds.radio = checkable('radio');

kinds.field = {
    make: function (part) {
        const target = element(part.height > 100 ? 'textarea' : 'input', 'field');
        target.autocomplete = 'off';
        target.addEventListener('input', function () { phone.type(target.own.part.n, target.value); });
        return listen(target, target);
    },
    fill: function (target, part) {
        describe(target, part);
        if (target.tagName === 'INPUT') target.type = part.password ? 'password' : 'text';
        target.placeholder = part.text || '';
        const value = part.value || '';
        if (target.value !== value) target.value = value;
    },
};

/** A drawn map. It says nothing about itself. */
kinds.area = {
    make: function () {
        const target = element('canvas', 'area');
        return listen(target, target);
    },
    fill: function (target, part) {
        describe(target, part);
        target.style.minHeight = '';
        later(function () { drawMap(target); });
    },
};

/** The same map as in the other kits, see MapDrawing.kt. */
function drawMap(canvas) {
    const zoom = parseInt(canvas.own.part.value, 10) || 1;
    const width = canvas.clientWidth;
    const height = canvas.clientHeight;
    const colour = function (name) { return getComputedStyle(document.body).getPropertyValue('--' + name); };
    const density = window.devicePixelRatio;
    canvas.width = width * density;
    canvas.height = height * density;
    const pen = canvas.getContext('2d');
    pen.scale(density, density);
    pen.fillStyle = colour('card');
    pen.fillRect(0, 0, width, height);
    const block = 24 + zoom * 16;
    pen.fillStyle = made.dark ? '#2f4a36' : '#cfe8d2';
    for (let x = 0; x * block < width; x++) {
        for (let y = 0; y * block < height; y++) {
            if ((x * 7 + y * 3) % 11 === 0) pen.fillRect(x * block, y * block, block, block);
        }
    }
    const line = function (fromX, fromY, toX, toY) {
        pen.beginPath();
        pen.moveTo(fromX, fromY);
        pen.lineTo(toX, toY);
        pen.stroke();
    };
    pen.strokeStyle = made.dark ? '#2b4560' : '#bfddf7';
    pen.lineWidth = block / 2;
    line(0, height * .7, width, height * .35);
    pen.strokeStyle = colour('line');
    pen.lineWidth = 3;
    for (let x = block; x < width; x += block) line(x, 0, x, height);
    for (let y = block; y < height; y += block) line(0, y, width, y);
}
