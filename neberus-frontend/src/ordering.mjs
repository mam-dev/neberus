const collator = new Intl.Collator('en', {numeric: true, sensitivity: 'base'});

function compareOrder(a, b) {
    const aOrder = a?.['x-order'] ?? Infinity;
    const bOrder = b?.['x-order'] ?? Infinity;
    return aOrder === bOrder ? 0 : aOrder - bOrder;
}

export function getOrderedResources(resources, openApi) {
    const metadata = openApi?.extensions?.['x-resources-metadata'] || {};
    return [...resources].sort((a, b) =>
        compareOrder(metadata[a], metadata[b])
        || collator.compare(metadata[a]?.label || a, metadata[b]?.label || b)
        || collator.compare(a, b)
        || (a < b ? -1 : a > b ? 1 : 0));
}

export function getOrderedOperations(paths) {
    const operations = Object.entries(paths || {}).flatMap(([path, methods]) =>
        Object.entries(methods).map(([method, operation]) => ({path, method, operation})));

    return operations.sort((a, b) =>
        compareOrder(a.operation.extensions, b.operation.extensions)
        || collator.compare(a.operation.summary || a.operation.operationId, b.operation.summary || b.operation.operationId)
        || collator.compare(a.path, b.path)
        || collator.compare(a.method, b.method));
}
