#!/usr/bin/env python3
"""Add log lines (tag Sweep) to the cards, for the traced build only: what they show, and how often."""
import sys
R = sys.argv[1] + "/src/io/github/eatheun/broady/"
L = 'android.util.Log.i("Sweep", %s);'
EDITS = [
    ("cards/MediaCard.java", "    private void show() {\n", '"media show " + isShown()'),
    ("cards/MediaCard.java", "    private void say(String state, String track, String by) {\n", '"media says " + state + " | " + track + " | " + by'),
    ("cards/MediaCard.java", "    private void showProgress() {\n", '"media progress"'),
    ("cards/MiniPlayer.java", "    private void show() {\n", '"mini show " + isShown()'),
    ("cards/Controls.java", "    public void setPlaying(boolean p) {\n", '"controls " + (p ? "pause" : "play")'),
    ("cards/TurnCard.java", "    private void show() {\n", '"turn show " + isShown() + " " + Nav.primary'),
    ("cards/SpeedCard.java", "    private void show() {\n", '"speed show " + isShown()'),
    ("cards/DriveCard.java", "    private void showNav() {\n", '"drive show " + isShown()'),
    ("cards/SpeedGauge.java", "        speed = s;\n", '"gauge " + s'),
    ("cards/Shell.java", "    private void refresh() {\n", '"shell refresh " + isShown()'),
    ("cards/Shell.java", "    private void showLevels() {\n", '"shell levels vol " + (vol == null ? -1 : vol.get()) + " bri " + (bri == null ? -1 : bri.get())'),
    ("cards/ClockCard.java", "    private void showTime() {\n", '"clock time"'),
    ("cards/LevelDialog.java", "    private void showValue() {\n", '"dialog " + Math.round(track.value() * 100)'),
    ("cards/SliderCard.java", "    private void showPct(float v) {\n", '"slider " + Math.round(v * 100)'),
    ("core/Media.java", "    private void refreshCache() {\n", '"media fetch"'),
    ("core/Media.java", "    @Override public void onActiveSessionsChanged(List<MediaController> list) {\n", '"media sessions " + (list == null ? -1 : list.size())'),
]
for name, at, what in EDITS:
    p = R + name
    s = open(p, encoding="utf-8").read()
    assert s.count(at) == 1, (name, at, s.count(at))
    open(p, "w", encoding="utf-8").write(s.replace(at, at + "        " + L % what + "\n"))
print("traced", len(EDITS))
