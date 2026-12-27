// Reads the speed and the theme once a second. card.json asks for both, and the driver approves them once.
// To make it a card of your own, give the folder and the id in card.json the same new name, then change what you like.
// The format, and all a card can ask for: https://github.com/Eatheun/broady/blob/main/docs/CUSTOM_CARDS.md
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
