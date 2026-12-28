import assert from 'node:assert/strict';
import {test} from 'node:test';
import {getOrderedOperations, getOrderedResources} from '../src/ordering.mjs';

test('resources sort naturally by displayed labels, falling back to resource names', () => {
    const resources = ['Zulu', 'resource10', 'resource2', 'Named'];
    const openApi = {extensions: {'x-resources-metadata': {Named: {label: 'alpha'}}}};
    assert.deepEqual(getOrderedResources(resources, openApi), ['Named', 'resource2', 'resource10', 'Zulu']);
    assert.deepEqual(resources, ['Zulu', 'resource10', 'resource2', 'Named']);
});

test('explicit resource order comes first, including negative, zero and maximum values', () => {
    const metadata = {
        First: {label: 'Zulu', 'x-order': -1},
        Second: {'x-order': 0},
        Tie10: {label: 'Resource 10', 'x-order': 2},
        Tie2: {label: 'Resource 2', 'x-order': 2},
        LastOrdered: {'x-order': 2147483647},
        Unordered: {label: 'Alpha'},
    };
    assert.deepEqual(getOrderedResources(Object.keys(metadata).reverse(), {
        extensions: {'x-resources-metadata': metadata},
    }), ['First', 'Second', 'Tie2', 'Tie10', 'LastOrdered', 'Unordered']);
});

test('operation lists use explicit order then natural labels, not path insertion order', () => {
    const paths = {
        '/a': {get: {summary: 'Zulu', operationId: 'first', extensions: {'x-order': -1}}},
        '/b': {get: {summary: 'Resource 10', operationId: 'ten'}},
        '/c': {get: {summary: 'Resource 2', operationId: 'two'}},
        '/d': {get: {summary: 'Zulu', operationId: 'second', extensions: {'x-order': 0}}},
        '/e': {get: {summary: 'Tie 10', operationId: 'tie-ten', extensions: {'x-order': 1}}},
        '/f': {get: {summary: 'Tie 2', operationId: 'tie-two', extensions: {'x-order': 1}}},
    };
    assert.deepEqual(getOrderedOperations(paths).map(entry => entry.operation.operationId),
        ['first', 'second', 'tie-two', 'tie-ten', 'two', 'ten']);
});

test('operation ties use path and HTTP method and missing labels fall back to operation IDs', () => {
    const paths = {
        '/items10': {post: {summary: 'Same', operationId: 'post-ten'}},
        '/items2': {
            post: {summary: 'Same', operationId: 'post-two'},
            get: {summary: 'Same', operationId: 'get-two'},
        },
        '/unlabelled': {get: {operationId: 'Alpha'}},
    };
    assert.deepEqual(getOrderedOperations(paths).map(entry => entry.operation.operationId),
        ['Alpha', 'get-two', 'post-two', 'post-ten']);
    assert.deepEqual(getOrderedOperations(undefined), []);
    assert.deepEqual(getOrderedResources([], undefined), []);
});
