<script>

    let { openApi } = $props();

    const selectScheme = (event) => {
        let selected = event.currentTarget.dataset.scheme;

        selectSchemeAndScrollTo(selected);

        jQuery('.scheme > .highlight').removeClass('highlight');
        jQuery('#scheme-' + selected + ' > .card-header').addClass('highlight');
    }

</script>


{#if openApi && openApi.paths && openApi.components.securitySchemes}


    <div id="nav-access-control" class="list-group">
        <button type="button" class="list-group-item list-group-item-action"
           data-scheme=""
           onclick={selectScheme}>
            Access Control
        </button>
        {#each Object.keys(openApi.components.securitySchemes).sort() as schemeKey}
            <button type="button" class="list-group-item list-group-item-action list-group-item-indent html-content"
                  data-scheme={schemeKey} onclick={selectScheme}>
                {#if openApi.components.securitySchemes[schemeKey].extensions && openApi.components.securitySchemes[schemeKey].extensions['x-title']}
                    {@html openApi.components.securitySchemes[schemeKey].extensions['x-title']}
                {:else}
                   {schemeKey}
                {/if}
            </button>
        {/each}

    </div>
{/if}


<style>

    .list-group-item {
        font-size: 0.9em;
        padding: 0.5rem 0.75rem;
        border: 1px solid rgba(0,0,0,0.25);
    }

    .list-group-item-indent {
        padding-left: 25px;
    }

</style>
