<script>
    import {getOrderedOperations} from "./ordering.mjs";

    let { paths } = $props();

    let orderedOperations = $derived(getOrderedOperations(paths));
    function findMaxLength(paths) {
        let longestFound = 0;
        if (paths) {
            Object.keys(paths).forEach(path => {
                Object.keys(paths[path]).forEach(method => {
                    if (method.length > longestFound) {
                        longestFound = method.length;
                    }
                })
            })
        }
        return longestFound;
    }

    function padRight(value, length) {
        let padded = value;

        while (padded.length < length) {
            padded += ' ';
        }

        return padded;
    }

    const selectOperation = (event) => {
        event.preventDefault();
        let selected = event.currentTarget.dataset.operation;

        selectOperationAndScrollTo(selected);
    }

    let padTo = $derived(findMaxLength(paths));

    const initTooltip = el => {
        initTooltipBox(el);
    }

    function getAccessControlInfo(method) {
        let accessControl = {};

        if (method.security) {
            accessControl.active = true;

            let roles = [];
            Object.keys(method.security).forEach(accessOptionKey => {
                let accessOption = method.security[accessOptionKey];

                if (accessOption['x-roles']) {
                    accessOption['x-roles'].forEach(accessOptionValue => {
                        if (!roles.includes(accessOptionValue)) {
                            roles.push(accessOptionValue);
                        }
                    })
                }
            })

            accessControl.roles = roles.toSorted();
        }

        return accessControl;
    }

</script>

{#if paths}
    <div class="card card-primary">
        <div class="card-body path-toc">
            <ul class="path-toc-list">

                {#each orderedOperations as {path, method, operation} (operation.operationId)}
                    <li>
                        <a class="{operation.deprecated?'path-toc-deprecated':''} path-toc-item"
                           href="?resource={encodeURIComponent(operation.tags.find(tag => tag.startsWith('resource:')).substring(9))}&operation={encodeURIComponent(operation.operationId)}"
                           data-operation="{operation.operationId}"
                           onclick={selectOperation}>
                        <div>
                            <span location="" href="">
                                <span class="path-toc-method">{padRight(method.toUpperCase(), padTo)} -</span>
                                <span data-bs-container="body" data-bs-toggle="tooltip" {@attach initTooltip}
                                      data-bs-placement="left" title=""
                                      data-bs-original-title="{operation.summary}"
                                      class="path-toc-path">{@html path.replaceAll("/", "/<span class='word-wrap'></span>")}</span>
                            </span>

                            {#each [getAccessControlInfo(operation)] as accessControl}
                                {#if accessControl.active}
                                    <div class="path-toc-roles">
                                        <span class="badge" data-bs-container="body" data-bs-toggle="tooltip"
                                              {@attach initTooltip}
                                              data-bs-placement="left" title="" data-bs-html="true"
                                              data-bs-original-title="Access Control"
                                        ><i class="fa-solid fa-lock"></i></span>
                                    </div>
                                {/if}

                                {#if accessControl.roles}
                                    <div class="path-toc-roles">
                                        {#each accessControl.roles as role}
                                            <span class="badge" role="note" data-parameter-highlight-name="role__{role}"
                                                  onmouseover={(event) => highlightParameter(event.currentTarget, event, true)}
                                                  onmouseout={(event) => deHighlightParameter(event.currentTarget, event, true)}
                                                  onfocusin={(event) => highlightParameter(event.currentTarget, event, true)}
                                                  onfocusout={(event) => deHighlightParameter(event.currentTarget, event, true)}
                                            >{role}</span>
                                        {/each}
                                    </div>
                                {/if}
                            {/each}
                        </div>
                        </a>
                    </li>
                {/each}

            </ul>
        </div>
    </div>
{/if}


<style>
    .path-toc-item {
        cursor: pointer;
        display: block;
        color: inherit;
        text-decoration: none;
    }

    .path-toc {
        font-family: monospace;
        font-size: 0.9rem;
        padding-bottom: 5px;
    }

    .path-toc li:hover .path-toc-path {
        text-decoration: underline;
    }

    .path-toc-deprecated {
        text-decoration: line-through;
    }

    .path-toc-list {
        list-style: none;
        margin-left: -29px;
        margin-bottom: 0;
    }

    .path-toc-method {
        float: left;
        white-space: pre;
        padding-right: 8px;
    }

    .path-toc-path {
        word-break: keep-all;
    }

    .path-toc-roles {
        float: right;
    }

    .path-toc-roles span {
        margin-left: 5px;
    }

    .path-toc-roles .badge {
        background-color: #b46a02;
        color: black;
    }

</style>
