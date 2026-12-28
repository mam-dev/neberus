import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {test} from 'node:test';
import {runInNewContext} from 'node:vm';
import {parse} from 'svelte/compiler';

function getHandler(file, name, context) {
    const source = readFileSync(new URL(`../src/${file}`, import.meta.url), 'utf8');
    const handler = parse(source).instance.content.body
        .find(node => node.type === 'FunctionDeclaration' && node.id.name === name);
    return runInNewContext(`(${source.slice(handler.start, handler.end)})`, context);
}

test('Curl controls forward the actual input to their callback props', () => {
    for (const [handler, callback] of [
        ['handleToggleParam', 'onToggleParam'],
        ['handleUpdateParam', 'onUpdateParam'],
        ['handleUpdateEnumParam', 'onUpdateEnumParam'],
    ]) {
        const element = {value: 'selected value', checked: true};
        let received;
        getHandler('CurlParamControl.svelte', handler, {
            [callback]: value => { received = value; },
        })({target: {}, currentTarget: element});
        assert.equal(received, element, handler);
    }
});

test('Curl text and enum callbacks read input values and encode query parameters', () => {
    for (const handler of ['updateParam', 'updateEnumParam']) {
        for (const [type, expected] of [
            ['query_value', 'a%20b%26'],
            ['header_value', 'a b&'],
        ]) {
            const element = {dataset: {type, name: 'param'}, value: 'a b&'};
            let updated;
            getHandler('Curl.svelte', handler, {
                reference: (type, name) => `${type}_${name}`,
                jQuery: target => target === element ? {
                    data: key => element.dataset[key],
                    val: () => element.value,
                } : {
                    html: value => { updated = {target, value}; },
                },
            })(element);
            assert.deepEqual(updated, {target: `#${type}_param`, value: expected}, handler);
        }
    }
});

test('Curl checkbox callbacks use the input checked state without relying on this', () => {
    for (const checked of [true, false]) {
        const element = {dataset: {type: 'header', name: 'Accept'}, checked};
        let visible;
        const holder = {toggle: value => { visible = value; }, parent() { return this; }};
        getHandler('Curl.svelte', 'toggleParam', {
            reference: (type, name) => `${type}_${name}`,
            jQuery: target => {
                if (target === element) return {data: key => element.dataset[key]};
                if (target === '#header_Accept') return holder;
                if (target === '#header_Accept_controls') return {toggleClass() {}};
                return {each() {}};
            },
        })(element);
        assert.equal(visible, checked);
    }
});
