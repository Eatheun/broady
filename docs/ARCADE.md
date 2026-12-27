# The arcade

Three small games for passengers, on a screen of their own. The arcade is off until it is switched on in
Settings, Advanced, and it is away while Advanced is off. Switched on, it has a button in the shell, right
after All Apps, or a tile first in All Apps when the layout's shell has no room for the button or does not
name `arcade` ([LAYOUTS.md](LAYOUTS.md)). It is never a live panel on Home.

The games are Gem Swap, Brick Break and Liquid Tubes. They were written for Broady from scratch: the names,
the pieces and the drawing are its own, and a new game must keep to that too.

The games keep running while the car moves, because they are for passengers. They cover the turn card on Home,
so while a route is on, the panel beside the game shows the next turn. The driver can see this screen too:
many places have rules against games on a screen the driver can see while driving, so check the one where you
drive.

## What it costs

- **Closed, nothing.** No class of `arcade` is loaded and no view is there until the arcade is opened. Only its
  preference file, `arcade`, is loaded with the others at start.
- **Open, one game.** `ArcadeHost` holds the list or one game. Leaving a game, for the list, for another
  screen or because Broady is hidden, saves it, tells it to exit and drops it with its view. While Broady is
  hidden the arcade is not built. A game is also written down while it is played, off the main thread: when a move
  has come to rest, and in Brick Break at most 2 seconds after a brick goes. The log says `arcade: opened <id>`
  and `arcade: let go of <id>`.
- **At rest, no frames.** Frames run only while something in a game moves, and they wait while a dialog or
  another app has the front.

`ci/arcade.sh` checks this on an emulator, and `ci/perf.sh` prints the memory with each game open.

## The parts

```
src/io/github/eatheun/broady/arcade/
    ArcadeGame.java      what every game implements
    Table.java           what a game can say to the panel beside it
    ArcadeRegistry.java  the games on offer: the one place that names them
    ArcadeHost.java      the arcade's screen: the list, or a game with its panel
    GameList.java        the cards to pick from
    GamePanel.java       the name, the numbers, the buttons and the next turn
    TurnRow.java         where the next turn stands in the panel (tested)
    Balls.java           the balls a game still has
    Session.java         the open game, its record and what is kept of it (tested)
    Scores.java          records, and games left half way
    common/              what at least two games share
        GameView.java    a field drawn and touched in units, with frames that run only when asked for
    match3/              Gem Swap: Match3Board has the rules (tested), Match3View the field
    breakout/            Brick Break: BreakoutRules (tested), BreakoutView
    tubes/               Liquid Tubes: TubeRules (tested), TubeView
```

`HomeActivity` knows only `ArcadeHost`, and from `Scores` the name of the preference file. The host knows a
game only as its entry in the registry and as an `ArcadeGame`. No game knows another. The class of a game is
loaded when the registry makes the game, for its picture in the list or to open it.

## The interface

```java
public interface ArcadeGame {
    void picture(Canvas c, float w, float h);                             // the still picture in the list
    boolean reads(float w, float h, String kept);                         // whether that field can carry it on
    View view(Context c, float w, float h, String kept, Table table);     // the field
    void onExit();                                                        // it goes: stop everything
    String save();                                                        // a text to carry on from, or null
    void newGame();                                                       // the New game button
    default int action() { return 0; }                                    // the label of one more button
    default void onAction() { }                                           // that button was tapped
}
```

The arcade makes a game with no arguments and asks it either for its picture or for its field. `view` gets the
size of the field in units, which follows the screen and the shell: about 870 by 590 at 1280x720 under a shell
along the top, and at 1024x600 about 740 by 470 under one, or 640 by 570 beside a shell on the start edge.
`kept` is what `save` last returned, maybe on a screen of another size, or null. A game that cannot read it
starts a new one. `reads` says beforehand whether it can: the list offers to carry a game on
only then, and one that does not fit this field stays kept until the first move in the new one.

`save` is called when the game is left and each time the game calls `keep`, after which it goes on, so it must
leave a field at rest as it is. `onExit` is called once for each field, after the last `save`, and must leave no
timer, frame, thread or listener running. A game that throws in either as it is left is dropped all the same.

`Table` is how a game fills the panel: `value` for the number it shows, which is 0 until the first move,
`record` for the best one, `left` for balls or lives, and `action` to switch its own button on or off. The game
draws none of that itself. `keep` writes down the game and its record: call it when a move has come to rest,
because a head unit goes off with the engine and then nobody leaves the game. A new record shows at once, and is
written by `keep`, or when the game is let go or started again. Starting again also clears what was kept of the
game, so one the player gave up does not come back after a power cut. A game that has ended starts again with
`newGame`.

## Add a game

1. Make a folder in `arcade`, such as `arcade/snake`. Put the rules in a class with no Android in it, with a
   test under `test/`, and add that class to the list in `test.sh`.
2. Draw the field in a class that extends `GameView`. Call `run(true)` when something starts to move and
   `run(false)` when it rests. Everything in a frame reuses what is there: `ui/Pen` holds the paint, the path and
   the rectangle, so a drawing makes nothing. What does not change goes into a bitmap or a view of its own, no
   larger than it needs to be.
3. Take colours from `Theme`: `Theme.PIECE` has the five for pieces, which a theme can change
   ([THEMING.md](THEMING.md#the-arcade)). Do not let colour alone tell two pieces apart where a mistake costs
   the player something.
4. Keep everything a finger must hit 76 units or larger and all text 24 or larger.
5. Write `SnakeGame`, a `public final class` that implements `ArcadeGame`, and stop the frames in its `onExit`.
6. Add one entry to `ArcadeRegistry.GAMES`, and its texts to `res/values/strings.xml` and every translation.
   The `id` in the entry names what is saved, so it never changes.

The list, the panel, saving, the record and letting go come with the interface. The cards of the
list share its width, which is right for three games; a fourth needs `GameList` to scroll or to have a second row.
