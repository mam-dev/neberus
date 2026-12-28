<script>
    import OpenApi from "./OpenApi.svelte";
    import {onMount} from "svelte";

    onMount(() => {
        initPopoverButton();

        const openPopovers = new Map();
        const trackPopover = (event) => {
            const popover = bootstrap.Popover.getInstance(event.target);
            if (popover) {
                openPopovers.set(event.target, popover);
            }
        };
        const untrackPopover = (event) => openPopovers.delete(event.target);

        const closePopovers = (event) => {
            if (!(event.target instanceof Element) || event.target.closest('.popover')) {
                return;
            }

            openPopovers.forEach((popover, trigger) => {
                if (!trigger.contains(event.target)) {
                    popover.hide();
                    openPopovers.delete(trigger);
                }
            });
        };

        document.addEventListener('show.bs.popover', trackPopover);
        document.addEventListener('hidden.bs.popover', untrackPopover);
        document.addEventListener('click', closePopovers);
        return () => {
            document.removeEventListener('show.bs.popover', trackPopover);
            document.removeEventListener('hidden.bs.popover', untrackPopover);
            document.removeEventListener('click', closePopovers);
            openPopovers.forEach(popover => popover.dispose());
            openPopovers.clear();
        };
    });

</script>

<main>
    <OpenApi/>
    <div class="credits">Proudly presented by <a href="https://github.com/mam-dev/neberus">Neberus</a></div>
</main>

<style>
    .credits {
        float: right;
        width: 100vw;
        text-align: right;
        padding-bottom: 10px;
        padding-right: 30px;
        margin-top: -10px;
    }
</style>
