package com.zubie.stingerhome;

import android.app.Application;

public class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Prefs.init(this);
        CrashGuard.install(this);
        Live.start(this);
    }
}
