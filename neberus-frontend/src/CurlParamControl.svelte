<script>
    let {
        params,
        name,
        type,
        baseReference,
        onToggleParam,
        onUpdateParam,
        onUpdateEnumParam
    } = $props();

    function handleToggleParam(event) {
        onToggleParam(event.currentTarget);
    }

    function handleUpdateParam(event) {
        onUpdateParam(event.currentTarget);
    }

    function handleUpdateEnumParam(event) {
        onUpdateEnumParam(event.currentTarget);
    }

    function reference(type, escapedName) {
        return baseReference + type + '_' + escapedName;
    }

    function getPlaceholder(param) {
        if (param.extensions && param.extensions['x-allowed-values']) {
            //FIXME return first valueHint?
        }
        return '';
    }

</script>


{#if params.length > 0}
    {#if name}
        <tr>
            <th colspan="4">{name}</th>
        </tr>
    {/if}
    {#each params as param}
        <tr id="{reference(type, param.extensions['x-name-escaped'])}_controls"
            class="controls-row parameter-highlight {(param.required || !param.deprecated) ? '' : 'deactivated'}"
            data-parameter-highlight-name="{baseReference.replaceAll('_curl_', '')}_param_{param.extensions['x-name-escaped']}"
            onmouseover={(event) => highlightParameter(event.currentTarget, event)} onmouseout={(event) => deHighlightParameter(event.currentTarget, event)}
            onfocusin={(event) => highlightParameter(event.currentTarget, event)} onfocusout={(event) => deHighlightParameter(event.currentTarget, event)}>
            <th></th>
            <td>
                <div class="form-check">
                    <input class="form-check-input" data-type="{type}" data-name="{param.extensions['x-name-escaped']}"
                           type="checkbox" onchange={handleToggleParam} checked={param.required || !param.deprecated}
                           disabled={param.required}/>
                </div>
            </td>
            <td>
                <label for="{reference(type, param.extensions['x-name-escaped'])}_value" class="{param.deprecated ? 'curl-param-deprecated' : ''}">{param.name}</label>
            </td>
            <td>
                {#if param.schema.enum}
                    <select id="{reference(type, param.extensions['x-name-escaped'])}_value" class="form-select custom-select mb-3" onchange={handleUpdateEnumParam}
                            data-type="{type}_value" data-name="{param.extensions['x-name-escaped']}">
                        {#each param.schema.enum as enumValue}
                            <option value="{enumValue}">{enumValue}</option>
                        {/each}
                    </select>
                    <i class="fa fa-caret-down select-caret" aria-hidden="true"></i>
                {:else}
                    <input id="{reference(type, param.extensions['x-name-escaped'])}_value" data-type="{type}_value" data-name="{param.extensions['x-name-escaped']}" type="text"
                           placeholder="{getPlaceholder(param)}"
                           onkeyup={handleUpdateParam}/>
                {/if}
            </td>
        </tr>
    {/each}
{/if}


<style>

    label {
        margin-bottom: 0px;
    }

    .form-check {
        padding-left: 30px;
        padding-right: 10px;
    }

    .controls-row input[type="text"] {
        width: 100%;
    }

    tr th {
        width: 150px;
    }

    tr td:first-of-type {
        max-width: 21px;
    }

    tr td:nth-of-type(2) {
        min-width: 150px;
        padding-right: 10px;
    }

</style>