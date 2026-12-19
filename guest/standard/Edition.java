package dev.victorious.dreamos.home;

import android.widget.LinearLayout;

final class Edition {
    static final String NAME="STANDARD";
    void panel(Home h, LinearLayout body) {}
    void appMenu(Home h, String title, String id){h.details(id);}
    void stop(){}
}
