<script>
    let { openApi } = $props();
</script>

{#if openApi && openApi.info}
    <div id="nav-service-info" class="list-group">
        <button type="button" class="list-group-item list-group-item-action" onclick={scrollToTop}>
            {openApi.info.title} - {openApi.info.version}
        </button>
    </div>
{/if}

<style>

    .list-group-item {
        font-size: 0.9em;
        padding: 0.5rem 0.75rem;
    }

    #nav-service-info {
        margin-bottom: 15px;
    }

</style>