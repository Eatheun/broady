// Test card: loop forever. The script runs on the web engine's own thread, so the
// dash stays responsive. The watchdog finds that the page no longer answers and takes
// the card off Home; on Android 10 and later it also stops the renderer.
while (true) {
}
