package com.zubie.stingerhome;

import android.app.Application;

public class App extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Prefs.init(this);
        CrashGuard.install(this);
        Live.start(this);
        DatcOutsideTemp.init(this);
        // v1.1: tell CarPower when any launcher screen is showing, so polling resumes at once
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            public void onActivityStarted(android.app.Activity a) { CarPower.visible(true); }
            public void onActivityStopped(android.app.Activity a) { CarPower.visible(false); }
            public void onActivityCreated(android.app.Activity a, android.os.Bundle b) { }
            public void onActivityResumed(android.app.Activity a) { }
            public void onActivityPaused(android.app.Activity a) { }
            public void onActivitySaveInstanceState(android.app.Activity a, android.os.Bundle b) { }
            public void onActivityDestroyed(android.app.Activity a) { }
        });
    }
}
