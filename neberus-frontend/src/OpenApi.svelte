<script>
    import {onMount, tick} from "svelte";
    import ResourceInfo from "./ResourceInfo.svelte";
    import ResourceSelector from "./ResourceSelector.svelte";
    import Operations from "./Operations.svelte";
    import ServiceInfo from "./ServiceInfo.svelte";
    import OperationsTOC from "./OperationsTOC.svelte";
    import queryString from "query-string";
    import Usecases from "./Usecases.svelte";
    import UsecaseTOC from "./UsecaseTOC.svelte";
    import ServiceInfoTOC from "./ServiceInfoTOC.svelte";
    import ServiceSecurity from "./ServiceSecurity.svelte";
    import ServiceSecurityToc from "./ServiceSecurityTOC.svelte";
    import {getOrderedResources} from "./ordering.mjs";

    const queryParams = queryString.parse(location.search);

    let openApi = $state.raw({});
    let resources = $state.raw([]);
    let activeResource = $state("");

    let activePaths = $state.raw([]);

    onMount(loadOpenApiJson);

    async function loadOpenApiJson() {
        const json = JSON.parse(openApiJsonString); // openApiJsonString from generated openApi.js

        let paths = Object.keys(json.paths);
        let resourceSet = new Set();

        paths.forEach(path => {
            let operations = Object.keys(json.paths[path]);

            operations.forEach(operation => {
                let tags = json.paths[path][operation].tags.filter(t => t.startsWith("resource:"));
                let resource = tags[0].replace('resource:', '');

                if (!resourceSet.has(resource)) {
                    resourceSet.add(resource);
                    resources.push(resource);
                }
            });
        });
        resources = getOrderedResources(resources, json);

        openApi = json;

        document.title = openApi.info.title;

        if (queryParams.resource) {
            updateActiveResource(queryParams.resource);
        } else {
            await tick();
            scrollToStartPageAnchor();
        }
    }

    let paths = $derived(openApi.paths);

    function updateActiveResource(resource) {
        activeResource = resource

        let paths = Object.keys(openApi.paths);
        let newActivePaths = Object.create(null);

        paths.forEach(path => {
            let methods = Object.keys(openApi.paths[path]);

            methods.filter(method => openApi.paths[path][method].tags.includes("resource:" + activeResource))
                .forEach(method => {
                    if (!newActivePaths[path]) {
                        newActivePaths[path] = {};
                    }

                    newActivePaths[path][method] = openApi.paths[path][method];
                });
        });

        activePaths = Object.keys(newActivePaths).length === 0 ? undefined : newActivePaths;

        document.title = openApi.info.title;

        if (activeResource && activeResource !== ''
            && openApi.extensions && openApi.extensions['x-resources-metadata'] && openApi.extensions['x-resources-metadata'][activeResource]) {
            let resourceLabel = openApi.extensions['x-resources-metadata'][activeResource].label;
            document.title += ' - ' + resourceLabel;
        }

    }

    async function updateResource(resource) {
        updateActiveResource(resource);
        await tick();
        // Let attachments finish updating the new view's layout.
        await new Promise(resolve => requestAnimationFrame(resolve));
        clearTimeout(window.scrollTimeout);
        jQuery('html, body').stop(true);
        window.scrollTo({top: 0, left: 0, behavior: 'instant'});
    }

</script>

<div class="">
    <div class="navigationContainer">
        <ResourceSelector resources={resources} openApi={openApi} onResourceChange={updateResource}/>
        <OperationsTOC paths={activePaths} resource={activeResource} openApi={openApi}/>
        {#if !activeResource}
            <ServiceInfoTOC openApi={openApi}/>
            <UsecaseTOC openApi={openApi}/>
            <ServiceSecurityToc openApi={openApi}/>
        {/if}
    </div>
    <div class="serviceContainer">
        {#if activeResource}
            <ResourceInfo resource={activeResource} openApi={openApi}/>
            <Operations paths={activePaths} openApi={openApi}/>
        {:else}
            <ServiceInfo openApi={openApi}/>
            <Usecases openApi={openApi}/>
            <ServiceSecurity openApi={openApi}/>
        {/if}
    </div>
</div>

<style>

</style>
