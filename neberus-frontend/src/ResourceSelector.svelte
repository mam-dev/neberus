<script>
    import queryString from "query-string";

    let { resources, openApi, onResourceChange } = $props();

    const queryParams = queryString.parse(location.search);
    let selected = $state(queryParams.resource || '');

    const selectResource = () => {
        const url = new URL(window.location);

        if (selected === "") {
            url.searchParams.delete('resource');
        } else {
            url.searchParams.set('resource', selected);
        }

        url.searchParams.delete('operation');
        url.searchParams.delete('usecases');
        url.searchParams.delete('access-control');
        url.hash = '';

        window.history.pushState({}, '', url);
        // window.location = url;

        onResourceChange(selected);
    }

</script>

{#if resources}
    <select bind:value={selected} onchange={selectResource} class="form-select custom-select mb-3">
        <option value="" selected>Overview</option>
        {#each resources as resource}
            <option value="{resource}">Resource -
                {openApi.extensions && openApi.extensions['x-resources-metadata'][resource].label
                    ? openApi.extensions['x-resources-metadata'][resource].label
                    : resource}
            </option>
        {/each}
    </select>
    <i class="fa fa-caret-down select-caret" aria-hidden="true"></i>
{/if}


<style>
    .custom-select {
        padding-right: 0.5rem;
        padding-top: 10px;
        padding-bottom: 10px;
        background-color: #1c1e22;
    }

    .select-caret {
        margin-top: -45px;
        margin-right: 10px;
    }

</style>
