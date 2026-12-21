// Test card: loop forever. The script runs on the web engine's own thread, so the
// dash stays responsive, and the load watchdog drops the card after it times out.
while (true) {
}
