import assert from 'node:assert/strict';
import {readdirSync, readFileSync} from 'node:fs';
import {test} from 'node:test';
import {compile} from 'svelte/compiler';
import {warningFilter} from '../rollup.config.js';

test('frontend components compile without actionable warnings', () => {
    const directory = new URL('../src/', import.meta.url);
    for (const file of readdirSync(directory).filter(file => file.endsWith('.svelte'))) {
        const {warnings} = compile(readFileSync(new URL(file, directory), 'utf8'), {
            filename: file,
            warningFilter,
        });
        assert.deepEqual(warnings.map(warning => `${warning.code}: ${warning.message}`), [], file);
    }
});
