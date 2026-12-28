<script>
    import {getOrderedOperations} from "./ordering.mjs";

    export let paths;
    export let resource;
    export let openApi;

    $: orderedOperations = paths ? getOrderedOperations(paths) : [];

    const selectOperation = (event) => {
        let selected = event.currentTarget.dataset.operation;

        selectOperationAndScrollTo(selected);
    }

    let filter = function (filter) {
        filter = filter.replace(/\W/g, '\\$&');

        try {
            let regex = new RegExp(filter, 'i');

            jQuery('.list-group-item')
                .each(function (index, item) {
                    let value = jQuery(item).text();

                    jQuery(item).toggleClass('hidden', !regex.test(value));
                });
        } catch (e) {
            console.log(e);
        }
    };

    export let handleSubmit = function (event) {
        const {value} = this;
        filter(value);
    };

    export let handleReset = function (event) {
        jQuery('#filter').val('');
        filter('');
    };

</script>


{#if resource && resource !== '' && paths}

    <form class="form-inline w-100" autocomplete="off">
        <div class="form-group filterBox w-100">
            <div class="input-group filterBox w-100">
                <input class="filterBox w-100" id="filter" placeholder="Search..." on:keyup|preventDefault={handleSubmit} type="text">
                <button type="button" class="filter-reset" aria-label="Clear filter" on:click|preventDefault={handleReset}><i id="filterReset" class="fas fa-times form-control-feedback"></i></button>
            </div>
        </div>
    </form>
    <div id="nav-operations" class="list-group">
        <button type="button" class="list-group-item list-group-item-action"
           data-operation=""
           on:click={selectOperation}>
            {#if openApi.extensions && openApi.extensions['x-resources-metadata'][resource].label}
                {openApi.extensions['x-resources-metadata'][resource].label}
            {:else}
                {resource}
            {/if}
        </button>
        {#each orderedOperations as operation (operation.operation.operationId)}
            <button type="button" class="list-group-item list-group-item-action list-group-item-indent {operation.operation.deprecated?'operation-toc-deprecated':''}"
               data-operation="{operation.operation.operationId}"
               on:click={selectOperation}>
                {operation.method.toUpperCase()} - {operation.operation.summary}
            </button>
        {/each}

    </div>

{/if}


<style>

    .operation-toc-deprecated {
        text-decoration: line-through;
    }

    .filterBox {
        padding-bottom: 5px;
    }

    .filter-reset {
        position: absolute;
        top: 0;
        right: 0;
        width: 38px;
        height: 38px;
        border: 0;
        background: none;
        color: inherit;
        z-index: 2;
    }

    .list-group-item {
        font-size: 0.9em;
        padding: 0.5rem 0.75rem;
        border: 1px solid rgba(0,0,0,0.25);
    }

    .list-group-item-indent {
        padding-left: 25px;
    }

    #nav-operations {
        max-height: 90%;
        overflow: auto;
    }

</style>
