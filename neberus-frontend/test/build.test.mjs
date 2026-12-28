import assert from 'node:assert/strict';
import {readdirSync, readFileSync} from 'node:fs';
import {test} from 'node:test';
import {compile} from 'svelte/compiler';

test('frontend components compile in runes mode without warnings or deprecated APIs', () => {
    const directory = new URL('../src/', import.meta.url);
    for (const file of readdirSync(directory).filter(file => file.endsWith('.svelte'))) {
        const source = readFileSync(new URL(file, directory), 'utf8');
        const {warnings} = compile(source, {
            filename: file,
            runes: true,
        });
        assert.deepEqual(warnings.map(warning => `${warning.code}: ${warning.message}`), [], file);
        assert.doesNotMatch(source, /svelte\/legacy|\b(createEventDispatcher|beforeUpdate|afterUpdate)\b/, file);
    }
});
