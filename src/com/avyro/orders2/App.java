package com.avyro.orders2;

import android.app.Application;

/** Installs the crash reporter before anything else in the app runs. */
public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Ui.init(this);
        Crash.install(this);
    }
}
