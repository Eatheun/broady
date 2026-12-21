// Test card: once the page has loaded, loop forever. The script runs on the web engine's
// own thread, so the dash stays responsive. The watchdog, which asks the page for an
// answer the whole time it is on screen, finds that it no longer answers and takes the
// card off Home; on Android 10 and later it also stops the renderer.
window.addEventListener("load", function () {
    setTimeout(function () {
        while (true) {
        }
    }, 1000);
});
