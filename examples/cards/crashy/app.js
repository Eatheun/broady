// Test card: ask for a permission it did not list, then throw.
// The bridge must deny the volume call and Broady must stay up.
var result = broady.setVolume(0.5);
document.getElementById("card").textContent = "Volume call returned " + result + " (denied), then throwing";
throw new Error("crashy: script failure on purpose");
