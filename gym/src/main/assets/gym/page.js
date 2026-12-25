'use strict';

// The page as a whole. The app calls the functions of "gym", and "phone" is the app itself, see WebKit.kt.
const gym = (function () {
    const root = document.getElementById('root');
    let page = null;
    let overs = [];

    function start(look) {
        made.tidy = !!look.tidy;
        made.rtl = !!look.rtl;
        made.dark = !!look.dark;
        document.documentElement.dir = made.rtl ? 'rtl' : 'ltr';
        Object.keys(look.colours).forEach(function (name) {
            document.body.style.setProperty('--' + name, look.colours[name]);
        });
    }

    function show(next) {
        // Another place is another page: it starts at the top and with empty fields.
        if (!page || page.own.place !== next.place) {
            if (page) root.removeChild(page);
            page = frame();
            page.own.place = next.place;
            root.insertBefore(page, root.firstChild);
        }
        fillFrame(next);
        showOvers(next.overs);
    }

    function frame() {
        const tag = function (name) { return made.tidy ? name : 'div'; };
        const target = element('div', 'page');
        const bar = target.appendChild(element(tag('header'), 'bar'));
        target.own = {
            start: bar.appendChild(element('div')),
            name: bar.appendChild(element(tag('h1'), 'name')),
            actions: bar.appendChild(element('div', 'line')),
            tabs: target.appendChild(element('div', 'tabs')),
            body: target.appendChild(element(tag('main'), 'body')),
            bottom: target.appendChild(element(tag('footer'), 'bottom')),
        };
        return target;
    }

    function fillFrame(next) {
        const own = page.own;
        attribute(own.name, 'id', next.id);
        write(own.name, next.title);
        fitAll(own.start, next.start ? [next.start] : []);
        fitAll(own.actions, next.actions);
        fitLine(own.tabs, next.tabs);
        if (made.tidy) attribute(own.tabs, 'role', next.tabs.length ? 'tablist' : null);
        classes(own.body, { fills: next.fills });
        fitColumn(own.body, next.body);
        fitColumn(own.bottom, next.bottom);
        own.bottom.style.padding = (next.edge || 0) + 'px 0';
    }

    function showOvers(wanted) {
        overs = overs.filter(function (over) {
            const stays = wanted.some(function (next) { return next.n === over.n && next.style === over.kind; });
            if (!stays) root.removeChild(over.top);
            return stays;
        });
        wanted.forEach(function (next) {
            let over = overs.filter(function (old) { return old.n === next.n; })[0];
            if (!over) {
                over = cover(next);
                overs.push(over);
            }
            fitColumn(over.content, next.parts);
        });
    }

    /** Something on top of the page. The page below is still there, except below a real dialog. */
    function cover(next) {
        const over = { n: next.n, kind: next.style };
        const content = element(next.style === 'dialog' ? 'dialog' : 'div', 'over column ' + next.style);
        content.own.part = next;
        over.content = content;
        over.top = content;
        if (next.style === 'card' || next.style === 'sheet') {
            over.top = element('div', 'cover ' + next.style);
            over.top.appendChild(content);
            // It takes a press next to the content away from the page below.
            content.className = 'over column';
        }
        if (made.tidy && next.style !== 'message') content.setAttribute('role', 'dialog');
        root.appendChild(over.top);
        if (next.style === 'dialog') {
            // The app decides when it closes, and nothing in it gets the cursor by itself.
            content.addEventListener('cancel', function (event) { event.preventDefault(); });
            content.tabIndex = -1;
            content.autofocus = true;
            content.showModal();
        }
        return over;
    }

    /** Puts the cursor into the first field. */
    function focus() {
        const field = root.querySelector('.field');
        if (field && document.activeElement !== field) field.focus();
    }

    /** What can be seen of everything pressable and of what lies on top: number, left, top, right, bottom in pixels. */
    function boxes() {
        const pixels = function (edge) { return Math.round(edge * window.devicePixelRatio); };
        const lines = [];
        Array.prototype.forEach.call(root.querySelectorAll('.thing, .over'), function (target) {
            const box = seen(target);
            if (box) lines.push([target.own.part.n].concat(box.map(pixels)));
        });
        return lines;
    }

    function seen(target) {
        // The end of a row is a thing of its own.
        const inner = target.classList.contains('row') && target.children.length > 1 ? target.firstChild : target;
        let box = edges(inner);
        box = cut(box, [0, 0, window.innerWidth, window.innerHeight]);
        for (let parent = inner.parentElement; parent && parent !== root; parent = parent.parentElement) {
            if (getComputedStyle(parent).overflowY !== 'visible') box = cut(box, edges(parent));
        }
        return box[2] > box[0] && box[3] > box[1] ? box : null;
    }

    function edges(target) {
        const box = target.getBoundingClientRect();
        return [box.left, box.top, box.right, box.bottom];
    }

    function cut(box, by) {
        return [Math.max(box[0], by[0]), Math.max(box[1], by[1]), Math.min(box[2], by[2]), Math.min(box[3], by[3])];
    }

    return { start: start, show: show, focus: focus, boxes: boxes };
})();

window.addEventListener('resize', function () {
    Array.prototype.forEach.call(document.querySelectorAll('.area'), drawMap);
});

phone.ready();
