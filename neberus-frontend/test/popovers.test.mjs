import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {test} from 'node:test';
import {runInNewContext} from 'node:vm';
import {parse} from 'svelte/compiler';

class Element {
    constructor(popover = false) {
        this.popover = popover;
    }

    closest() {
        return this.popover ? this : null;
    }
}

function mountDismissalHandler() {
    const source = readFileSync(new URL('../src/App.svelte', import.meta.url), 'utf8');
    const callback = parse(source).instance.content.body
        .find(node => node.type === 'ExpressionStatement' && node.expression.callee?.name === 'onMount')
        .expression.arguments[0];
    const listeners = new Map();
    let initialized = 0;
    const hidden = [];
    const triggers = [new Element(), new Element(), new Element()];
    triggers.forEach(trigger => { trigger.contains = target => target === trigger; });
    const setup = runInNewContext(`(${source.slice(callback.start, callback.end)})`, {
        Element,
        initPopoverButton: () => { initialized++; },
        document: {
            addEventListener: (type, handler) => { listeners.set(type, handler); },
            removeEventListener: (type, handler) => {
                assert.equal(listeners.get(type), handler);
                listeners.delete(type);
            },
        },
        bootstrap: {Popover: {getInstance: trigger =>
            trigger === triggers[2] ? null : {hide: () => hidden.push(trigger), dispose() {}}}},
    });
    const cleanup = setup();
    triggers.forEach(target => listeners.get('show.bs.popover')({target}));
    return {click: target => listeners.get('click')({target}), triggers, hidden, cleanup,
        initialized: () => initialized, removed: () => listeners.size === 0};
}

test('outside clicks close initialized popovers without failing on absent instances', () => {
    const handler = mountDismissalHandler();
    handler.click(new Element());
    assert.deepEqual(handler.hidden, handler.triggers.slice(0, 2));
    assert.equal(handler.initialized(), 1);
    handler.cleanup();
    assert.equal(handler.removed(), true);
});

test('clicks inside a popup or its own trigger preserve that popup', () => {
    const handler = mountDismissalHandler();
    handler.click(new Element(true));
    assert.deepEqual(handler.hidden, []);
    handler.click(handler.triggers[0]);
    assert.deepEqual(handler.hidden, [handler.triggers[1]]);
});

test('outside clicks still close popovers after their triggers are removed', () => {
    const handler = mountDismissalHandler();
    handler.triggers.forEach(trigger => { trigger.isConnected = false; });
    handler.click(new Element());
    assert.deepEqual(handler.hidden, handler.triggers.slice(0, 2));
    handler.click(new Element());
    assert.deepEqual(handler.hidden, handler.triggers.slice(0, 2));
});

test('collapse attachments remove their listeners when detached', () => {
    const source = readFileSync(new URL('../public/js/neberus.js', import.meta.url), 'utf8');
    const listeners = new Map();
    const clicked = [];
    const target = {
        addEventListener: (type, handler) => { listeners.set(type, handler); },
        removeEventListener: (type, handler) => {
            assert.equal(listeners.get(type), handler);
            listeners.delete(type);
        },
    };
    const element = {getAttribute: () => '.parent'};
    const context = {
        window: {},
        jQuery: value => {
            if (value === element) return {attr: () => 'collapse'};
            if (value === '.parent') return [target];
            return {trigger: event => { clicked.push([value, event]); }};
        },
    };
    runInNewContext(source, context);
    const cleanup = context.initCollapseToggle(element);
    listeners.get('hide.bs.collapse')();
    assert.deepEqual(clicked, [['.parent-control[aria-expanded="true"]', 'click']]);
    cleanup();
    assert.equal(listeners.size, 0);
});
