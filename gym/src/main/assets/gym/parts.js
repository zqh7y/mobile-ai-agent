'use strict';

// Draws everything that nobody can press. Every kind of part has two functions: "make" builds an empty element, and
// "fill" writes the part into it. When the page changes, elements of the same kind are filled again instead of being
// replaced. That way nothing loses its place, its text or the cursor.
const kinds = {};

/** How this page was made. A tidy one uses real buttons and links and has ids, the others are heaps of divs. */
const made = { tidy: false, rtl: false };

/** Our own notes go into "own", because elements already have properties called "part" or "shape". */
function element(tag, name) {
    const result = document.createElement(tag);
    if (name) result.className = name;
    result.own = {};
    return result;
}

function fit(old, part) {
    const kind = kinds[part.k];
    const shape = part.k + (part.card ? ' card' : '') + (part.height > 100 ? ' tall' : '') + (part.end ? ' end' : '');
    let result = old;
    if (!old || old.own.shape !== shape) {
        result = kind.make(part);
        result.own.shape = shape;
    }
    kind.fill(result, part);
    return result;
}

/** Makes the children of an element fit to a list of parts. */
function fitAll(parent, parts, place) {
    parts.forEach(function (part, i) {
        const old = parent.children[i];
        const fresh = fit(old, part);
        if (!old) parent.appendChild(fresh);
        else if (old !== fresh) parent.replaceChild(fresh, old);
        if (place) place(fresh, part);
    });
    while (parent.children.length > parts.length) parent.removeChild(parent.lastChild);
}

/** Parts below each other. */
function fitColumn(parent, parts) {
    fitAll(parent, parts, function (child, part) {
        const style = child.style;
        style.marginTop = part.top + 'px';
        style.marginLeft = style.marginRight = part.edge + 'px';
        style.alignSelf = part.wide ? 'stretch' : 'flex-start';
        style.flex = part.fills ? '1 1 0' : 'none';
        style.minHeight = part.fills ? '0' : style.minHeight;
    });
}

/** Parts next to each other. */
function fitLine(parent, parts) {
    fitAll(parent, parts, function (child, part) {
        child.style[made.rtl ? 'marginRight' : 'marginLeft'] = part.before + 'px';
        child.style.flex = part.grow ? '1 1 0' : 'none';
        if (part.grow) child.style.minWidth = '0';
    });
}

/** Sets an attribute, or takes it away when there is nothing to say. */
function attribute(target, name, value) {
    if (value === undefined || value === null) target.removeAttribute(name);
    else if (target.getAttribute(name) !== String(value)) target.setAttribute(name, value);
}

/** Changes a text only when it is another one. */
function write(target, text) {
    if (target.textContent !== text) target.textContent = text;
}

function classes(target, map) {
    Object.keys(map).forEach(function (name) { target.classList.toggle(name, !!map[name]); });
}

/** The sign of a button or a picture. It is only drawn, nobody reads it out. */
function sign(parent, icon) {
    let svg = parent.querySelector('svg');
    if (!icon) {
        if (svg) svg.parentNode.removeChild(svg);
        return;
    }
    if (!svg) {
        svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
        svg.setAttribute('viewBox', '0 0 24 24');
        svg.setAttribute('aria-hidden', 'true');
        const path = document.createElementNS('http://www.w3.org/2000/svg', 'path');
        path.setAttribute('fill-rule', 'evenodd');
        svg.appendChild(path);
        parent.insertBefore(svg, parent.firstChild);
    }
    attribute(svg.firstChild, 'd', icon.path);
    attribute(svg, 'class', icon.mirrors ? 'mirrors' : null);
}

kinds.words = {
    make: function (part) {
        const heading = made.tidy && (part.size === 'heading' || part.size === 'big');
        return element(heading ? 'h2' : 'p');
    },
    fill: function (target, part) {
        target.className = 'text-' + part.size;
        classes(target, { centered: part.centered });
        attribute(target, 'id', part.id);
        write(target, part.text);
    },
};

kinds.picture = {
    make: function () { return element('div', 'picture'); },
    fill: function (target, part) {
        target.style.height = part.height + 'px';
        target.style.width = part.width ? part.width + 'px' : '';
        classes(target, { drawn: part.icon, strong: part.strong, large: part.height >= 60 });
        attribute(target, 'role', part.label ? 'img' : null);
        attribute(target, 'aria-label', part.label);
        sign(target, part.icon);
    },
};

kinds.progress = {
    make: function () {
        const target = element('div', 'progress');
        target.setAttribute('role', 'progressbar');
        target.appendChild(element('div'));
        return target;
    },
    fill: function (target, part) {
        target.style.height = part.height + 'px';
        target.firstChild.style.width = part.share * 100 + '%';
        attribute(target, 'aria-valuenow', Math.round(part.share * 100));
    },
};

function stack(name, fitInside) {
    return {
        make: function (part) { return element('div', name + (part.card ? ' card' : '')); },
        fill: function (target, part) {
            attribute(target, 'id', part.id);
            target.style.width = part.width ? part.width + 'px' : '';
            fitInside(target, part.parts);
        },
    };
}

kinds.column = stack('column', fitColumn);
kinds.line = stack('line', fitLine);

kinds.list = {
    make: function (part) {
        const target = element('div', 'list');
        target.addEventListener('scroll', function () { tellEnd(target); });
        target.own.count = 0;
        return target;
    },
    fill: function (target, part) {
        const longer = part.parts.length > target.own.count;
        target.own.n = part.n;
        target.own.count = part.parts.length;
        attribute(target, 'id', part.id);
        fitAll(target, part.parts, function (child, row) { classes(child, { loose: row.loose }); });
        // The newest message is at the bottom, and a new one comes into view, like in every chat.
        if (part['from-end']) later(function () {
            sinkDown(target);
            if (longer) target.scrollTop = target.scrollHeight;
        });
        later(function () { tellEnd(target); });
    },
};

/** Waits until the page has its sizes. */
function later(action) {
    window.requestAnimationFrame(action);
}

/** Moves the few lines of a short list down to its lower edge. */
function sinkDown(list) {
    const first = list.firstChild;
    if (!first) return;
    first.style.marginTop = '';
    const free = list.getBoundingClientRect().bottom - list.lastChild.getBoundingClientRect().bottom - 12;
    if (free > 0) first.style.marginTop = free + 12 + 'px';
}

/** Feeds without an end ask for more a little before the end is there. Once for every length. */
function tellEnd(list) {
    const own = list.own;
    if (list.scrollTop + list.clientHeight < list.scrollHeight - 200 || own.asked === own.count) return;
    own.asked = own.count;
    phone.end(own.n);
}

kinds.shelf = {
    make: function () { return element('div', 'shelf'); },
    fill: function (target, part) {
        attribute(target, 'id', part.id);
        fitAll(target, part.parts);
    },
};

kinds.pages = {
    make: function (part) {
        const target = element('div', 'pages');
        let timer = 0;
        // The page is turned when the scrolling has come to rest.
        target.addEventListener('scroll', function () {
            window.clearTimeout(timer);
            timer = window.setTimeout(function () {
                const now = Math.round(Math.abs(target.scrollLeft) / target.clientWidth);
                if (now !== target.own.open) phone.turn(target.own.n, now);
            }, 200);
        });
        target.own.open = 0;
        return target;
    },
    fill: function (target, part) {
        target.own.n = part.n;
        attribute(target, 'id', part.id);
        while (target.children.length < part.pages.length) target.appendChild(element('div', 'body'));
        part.pages.forEach(function (parts, i) { fitColumn(target.children[i], parts); });
        if (target.own.open === part.open) return;
        target.own.open = part.open;
        later(function () { target.children[part.open].scrollIntoView({ block: 'nearest', inline: 'start' }); });
    },
};

kinds.layers = {
    make: function () { return element('div', 'layers'); },
    fill: function (target, part) {
        target.style.height = part.height ? part.height + 'px' : '';
        const base = fit(target.children[0], part.base);
        if (base !== target.children[0]) target.insertBefore(base, target.firstChild);
        part.corners.forEach(function (corner, i) {
            const box = target.children[i + 1] || target.appendChild(element('div'));
            const atStart = corner.at.indexOf('start') > 0;
            const side = atStart !== made.rtl ? 'left' : 'right';
            box.className = 'corner ' + (corner.at.indexOf('top') === 0 ? 'top ' : 'bottom ') + side;
            fitAll(box, [corner]);
        });
        while (target.children.length > part.corners.length + 1) target.removeChild(target.lastChild);
    },
};
