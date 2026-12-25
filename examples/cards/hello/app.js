// Reads the speed and the theme once a second. Both are approved in card.json.
function refresh() {
  var speed = JSON.parse(broady.getSpeed());
  var unit = JSON.parse(broady.getSpeedUnit());
  var theme = JSON.parse(broady.getTheme());
  if (speed.error) return;
  document.getElementById("speed").textContent = speed.speed === null ? "\u2013" : speed.speed;
  document.getElementById("unit").textContent = unit === "kmh" ? "km/h" : "mph";
  document.getElementById("theme").textContent = theme.dark ? "Night" : "Day";
  document.body.classList.toggle("night", theme.dark);
}

refresh();
setInterval(refresh, 1000);
