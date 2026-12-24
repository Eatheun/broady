// The time, in the accent of Broady's theme. The page changes only when the minute does.
var shown = "";

function refresh() {
  var time = new Date().toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
  if (time === shown) return;
  shown = time;
  document.getElementById("time").textContent = time;
}

var theme = JSON.parse(broady.getTheme());
if (!theme.error) {
  document.body.className = theme.dark ? "night" : "";
  document.body.style.setProperty("--accent", theme.accent);
}
refresh();
setInterval(refresh, 1000);
