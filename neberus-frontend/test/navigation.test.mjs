import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {test} from 'node:test';
import {runInNewContext} from 'node:vm';
import {compile, parse} from 'svelte/compiler';
import {render} from 'svelte/server';

const handlers = [
    ['ServiceSecurityTOC.svelte', 'selectScheme', 'scheme', 'selectSchemeAndScrollTo'],
    ['UsecaseTOC.svelte', 'selectUsecase', 'usecase', 'selectUsecaseAndScrollTo'],
    ['OperationsTOC.svelte', 'selectOperation', 'operation', 'selectOperationAndScrollTo'],
    ['PathOverview.svelte', 'selectOperation', 'operation', 'selectOperationAndScrollTo'],
];

function invokeHandler(file, name, navigation, event) {
    const source = readFileSync(new URL(`../src/${file}`, import.meta.url), 'utf8');
    const declarations = parse(source).instance.content.body
        .filter(node => node.type === 'VariableDeclaration')
        .flatMap(node => node.declarations);
    const handler = declarations.find(node => node.id.name === name).init;
    let selected;
    const jquery = {
        removeClass() { return this; },
        addClass() { return this; },
        parents() { return this; },
        data() { return undefined; },
    };
    const callback = runInNewContext(`(${source.slice(handler.start, handler.end)})`, {
        [navigation]: value => { selected = value; },
        jQuery: () => jquery,
    });
    callback(event);
    return selected;
}

test('navigation uses the item ID when a nested label element is clicked', () => {
    for (const [file, name, key, navigation] of handlers) {
        const item = {dataset: {[key]: 'selected-item'}};
        assert.equal(invokeHandler(file, name, navigation, {
            target: {dataset: {}},
            currentTarget: item,
            preventDefault() {},
        }), 'selected-item', file);
    }
});

test('navigation preserves direct item clicks and empty section-header selections', () => {
    for (const [file, name, key, navigation] of handlers) {
        for (const value of ['selected-item', '']) {
            const item = {dataset: {[key]: value}};
            assert.equal(invokeHandler(file, name, navigation, {
                target: item,
                currentTarget: item,
                preventDefault() {},
            }), value, file);
        }
    }
});

test('start-page deep links scroll to the exact item without changing the URL', () => {
    const source = readFileSync(new URL('../public/js/neberus.js', import.meta.url), 'utf8');
    for (const [suffix, expected] of [
        ['?access-control=BasicAuth', 'access-control-BasicAuth'],
        ['?usecases=first,second', 'usecase-first'],
        ['#access-control-container', 'access-control-container'],
        ['#heading%20with%20spaces', 'heading with spaces'],
        ['?usecases=first&access-control=BasicAuth#custom-heading', 'custom-heading'],
        ['', undefined],
    ]) {
        const href = 'https://example.test/index.html' + suffix;
        const context = {URL, window: {location: href}};
        runInNewContext(source, context);
        let selected;
        context.scrollToHeading = value => { selected = value; };
        context.scrollToStartPageAnchor();
        assert.equal(selected, expected, suffix);
        assert.equal(context.window.location, href);
    }
});

test('switching resources clears in-page anchors while preserving unrelated parameters', () => {
    const source = readFileSync(new URL('../src/ResourceSelector.svelte', import.meta.url), 'utf8');
    const handler = parse(source).instance.content.body
        .filter(node => node.type === 'VariableDeclaration')
        .flatMap(node => node.declarations)
        .find(node => node.id.name === 'selectResource').init;

    for (const selected of ['RestService', 'RestServiceWithInterfaceDoc', '']) {
        let updatedUrl;
        let dispatchedResource;
        const callback = runInNewContext(`(${source.slice(handler.start, handler.end)})`, {
            URL,
            selected,
            window: {
                location: 'https://example.test/index.html?resource=OldResource&operation=old-method'
                    + '&usecases=first&access-control=BasicAuth&theme=dark#old-heading',
                history: {pushState: (_state, _title, url) => { updatedUrl = url; }},
            },
            onResourceChange: resource => { dispatchedResource = resource; },
        });

        callback();
        assert.equal(updatedUrl.searchParams.get('resource'), selected || null);
        for (const key of ['operation', 'usecases', 'access-control']) {
            assert.equal(updatedUrl.searchParams.has(key), false, key);
        }
        assert.equal(updatedUrl.hash, '');
        assert.equal(updatedUrl.searchParams.get('theme'), 'dark');
        assert.equal(dispatchedResource, selected);
    }
});

test('usecase deep links render selected bodies expanded and unselected bodies collapsed', async () => {
    const source = readFileSync(new URL('../src/Usecases.svelte', import.meta.url), 'utf8');
    const child = 'data:text/javascript,' + encodeURIComponent('export default function() {}');
    const code = compile(source, {generate: 'server'}).js.code
        .replace(/from ['"](svelte\/internal\/server|query-string)['"]/g,
            (_match, name) => `from ${JSON.stringify(import.meta.resolve(name))}`)
        .replace(/from "\.\/UsecaseMethod\.svelte"/g, `from ${JSON.stringify(child)}`);
    const {default: Usecases} = await import('data:text/javascript,' + encodeURIComponent(code));
    const openApi = {extensions: {'x-usecases': {description: '', usecases: {
        first: {name: 'First', description: '', methods: []},
        second: {name: 'Second', description: '', methods: []},
    }}}};
    const originalLocation = globalThis.location;
    try {
        for (const selected of ['', 'first', 'first,second']) {
            globalThis.location = {search: selected ? '?usecases=' + selected : ''};
            const {body: html} = await render(Usecases, {props: {openApi}});
            for (const id of ['first', 'second']) {
                const expanded = selected.split(',').includes(id);
                assert.ok(html.includes(`usecase-body-${id} collapse ${expanded ? 'show' : ''}`));
                assert.ok(html.includes(`data-bs-target=".usecase-body-${id}" aria-expanded="${expanded}"`));
            }
        }
    } finally {
        if (originalLocation === undefined) delete globalThis.location;
        else globalThis.location = originalLocation;
    }
});
