# Arcade

The arcade is a view of its own, opened from the Arcade button in the sidebar. It is never
shown as live panels on the home screen. Games are built when the view opens and dropped when
it closes, so the arcade costs nothing - no loaded game class, no view, no timer - while Broady
is doing anything else.

## The game interface

Every game implements one interface, `arcade/ArcadeGame`:

```java
public interface ArcadeGame {
    String id();                 // registry id, stable and unique
    int titleRes();              // string resource with the game's title
    View view(Context c);        // build the game's view, once, when opened
    void onEnter();              // the view is on screen: start timers and animations here
    void onExit();               // the view is being dropped: stop every timer and animation here
    default void setDrivingPause(boolean paused) { }
}
```

`onExit` is called exactly once per `onEnter`, and it must leave nothing running: no Handler
callbacks, no `Choreographer` frames, no threads, no receivers. The host removes the view and
nulls its reference afterwards, and the activity also calls the host when it pauses, so a game
is dropped when the arcade is left, when Home is shown, or when another app comes to the front.

`setDrivingPause` is called when `Loc` reports a speed above walking pace (more than
5 km/h, see `arcade/common/DrivingPause`); a game that animates or takes input pauses while it
is true, and the host shows a "Paused while driving" banner. With no GPS fix the speed reads 0
and the game stays playable. The default does nothing, which is right for a game with no
animation of its own.

## The registry

`ArcadeHost` never names a game. `arcade/ArcadeRegistry` holds, per game, only an id, a class
name and a title resource. The host reads the registry to draw the game list, and loads the
game class with `Class.forName` only when that game is chosen. A game that throws while its
view is built is refused and the list stays up.

## Layout

```
src/io/github/eatheun/broady/arcade/
    ArcadeGame.java          the interface above
    ArcadeRegistry.java      id, class name and title per game; loads a game on demand
    ArcadeHost.java          the list, the title bar, speed polling and release
    common/                  shared only by games that really use it
        DrivingPause.java    the walking-pace rule (pure, tested)
        GameView.java        Choreographer frame loop with preallocated paints
    match3/                  Gem Swap
        Match3Board.java     the rules: swap, match, cascade, reshuffle (pure, tested)
        Match3Game.java      ArcadeGame, lifecycle only
        Match3View.java      drawing and touch
    breakout/                Brick Break
        BreakoutRules.java   ball, paddle and bricks (pure, tested)
        BreakoutGame.java
        BreakoutView.java    static background drawn once into a bitmap
    tubes/                   Liquid Tubes
        TubeRules.java       pouring and solved rules (pure, tested)
        TubeGame.java
        TubeView.java
```

Put shared code in `common/` only when two games really share it; a rule used by one game
stays in that game's folder, next to its view.

## Adding a game

1. Make a folder under `arcade/`, e.g. `arcade/peggle/`. Put the pure rules in a class with no
   Android imports and test it under `test/` (see CONTRIBUTING.md), and put the drawing and
   touch in a view class. The `*Game` class implements `ArcadeGame` and does lifecycle only:
   `view()` builds the view, `onEnter()` starts it, `onExit()` stops it completely.
2. Keep the cost rules: paints, paths and rects are fields, no per-frame allocation, static
   decoration drawn once into a bitmap, no full-screen bitmap beyond what the screen already
   holds, no blur or per-frame shader work. No game class is loaded or view created until the
   arcade opens.
3. Add one entry to `ArcadeRegistry.ENTRIES` and one title string to `res/values/strings.xml`
   (and every translation). Nothing else needs to change: the host, the release rules and the
   driving pause come from the interface.
4. Build and test with `./build.sh` and `./test.sh`, and check the game on the emulator in
   the day and night themes, at the largest text size and in a right-to-left language.

The games shipped are originals written from scratch for Broady: Gem Swap, Brick Break and
Liquid Tubes. Their names, pieces and art are Broady's own.
