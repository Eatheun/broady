package io.github.eatheun.broady;

import android.location.Location;

import io.github.eatheun.broady.core.AppLanguages;
import io.github.eatheun.broady.core.LanguageShelf;
import io.github.eatheun.broady.core.Loc;

/**
 * When Broady changes over to a language that came: at once while a screen to choose one on is up, else once the car stands
 * still, so no text changes on the move. At the next start it is in that language anyway.
 */
final class LanguageSwitch implements LanguageShelf.Listener, Loc.Listener {
    private final HomeActivity act;

    LanguageSwitch(HomeActivity act) {
        this.act = act;
    }

    /** Home is up: get what is still to be downloaded. */
    void begin() {
        shelf().listen(this);
        shelf().begin();
    }

    void end() {
        shelf().leave(this);
        Loc.get(act).remove(this);
    }

    /** A screen to choose a language on came up. */
    void look() {
        shelf().change();
        shelf().look();
    }

    @Override public void listed() {
        act.languagesListed();
    }

    @Override public void changed(String tag) {
        act.languageRow(tag);
    }

    @Override public void came() {
        Loc.get(act).remove(this);
        if (act.choosesLanguage()) shelf().change();
        else Loc.get(act).add(this);
    }

    @Override public void changedOver() {
        act.languageChanged();
    }

    @Override public void onLocation(Location l) {
        if (!Loc.get(act).parked()) return;
        Loc.get(act).remove(this);
        shelf().change();
    }

    private LanguageShelf shelf() {
        return AppLanguages.get(act);
    }
}
