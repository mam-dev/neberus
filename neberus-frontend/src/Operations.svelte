<script>
    import PathOverview from "./PathOverview.svelte";
    import Operation from "./Operation.svelte";
    import queryString from "query-string";
    import {getOrderedOperations} from "./ordering.mjs";

    let {paths, openApi} = $props();

    let orderedOperations = $derived(paths ? getOrderedOperations(paths) : []);

    $effect(() => {
        if (paths) {
            let queryParams = queryString.parse(location.search);
            if (queryParams.operation) {
                selectOperationAndScrollTo(queryParams.operation);
            } else {
                scrollToTop();
            }
        }

    });

</script>

<PathOverview paths={paths}/>

<div data-spy="scroll" data-bs-target="#nav-operations" data-offset="0" class="scrollspy-example">
    {#if paths}
        {#each orderedOperations as operation (operation.operation.operationId)}
            <Operation path={operation.path} method={operation.method} operation={operation.operation} openApi={openApi}/>
        {/each}
    {/if}
</div>
