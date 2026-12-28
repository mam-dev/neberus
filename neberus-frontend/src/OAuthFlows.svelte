<script>
    let { flows } = $props();

    const flowTypes = {
        authorizationCode: 'Authorization Code',
        clientCredentials: 'Client Credentials',
        password: 'Resource Owner Password Credentials',
        implicit: 'Implicit',
    };

    const urlTypes = {
        authorizationUrl: 'Authorization URL',
        tokenUrl: 'Token URL',
        refreshUrl: 'Refresh URL',
    };
</script>

<div class="oauth-flows">
    {#each Object.keys(flowTypes).filter(type => flows[type]) as type}
        <div class="card card-primary oauth-flow" data-oauth-flow="{type}">
            <div class="card-body">
                <div class="oauth-flow-title">{flowTypes[type]} Flow</div>

                <table class="table table-sm oauth-table oauth-urls">
                    <tbody>
                    {#each Object.keys(urlTypes).filter(url => flows[type][url]) as url}
                        <tr>
                            <th scope="row">{urlTypes[url]}</th>
                            <td class="oauth-url">{flows[type][url]}</td>
                        </tr>
                    {/each}
                    </tbody>
                </table>

                {#if Object.keys(flows[type].scopes ?? {}).length > 0}
                    <table class="table table-sm oauth-table">
                        <thead>
                        <tr>
                            <th>Scope</th>
                            <th>Description</th>
                        </tr>
                        </thead>
                        <tbody>
                        {#each Object.entries(flows[type].scopes) as [name, description]}
                            <tr>
                                <td><span class="badge oauth-scope">{name}</span></td>
                                <td>{description}</td>
                            </tr>
                        {/each}
                        </tbody>
                    </table>
                {/if}
            </div>
        </div>
    {/each}
</div>

<style>
    .oauth-flows {
        margin-top: 10px;
    }

    .oauth-flow {
        border: 0px;
        box-shadow: 4px 4px 10px 0px #0000007a;
        margin-bottom: 10px;
    }

    .oauth-flow-title {
        font-weight: bold;
        margin-bottom: 5px;
    }

    .oauth-url {
        font-family: monospace;
        font-size: 0.9rem;
        overflow-wrap: anywhere;
    }

    .oauth-table {
        --bs-table-bg: transparent;
        --bs-table-color: inherit;
        margin: 10px 0 0;
    }

    .oauth-urls th {
        width: 25%;
    }

    .oauth-scope {
        background-color: #b46a02;
        color: black;
    }
</style>
