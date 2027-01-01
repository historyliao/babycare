package com.babycare.app;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import com.babycare.app.data.CareRepository;
import com.babycare.app.core.Async;
import com.babycare.app.reminder.ReminderService;
import com.babycare.app.ui.ReminderNextActivity;

public final class BabyCareApp extends Application {
    private CareRepository repository;

    public CareRepository repository() {
        if (repository == null) repository = new CareRepository(this);
        return repository;
    }

    @Override public void onCreate() {
        super.onCreate();
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            private int started;

            @Override public void onActivityCreated(Activity activity, Bundle state) {}
            @Override public void onActivityStarted(Activity activity) {
                if (activity instanceof ReminderNextActivity) return;
                if (started++ == 0) {
                    try { Async.runSync(new Async.Task<Void>() { public Void call() {
                        ReminderService.reconcileNow(BabyCareApp.this); return null;
                    }}); }
                    catch (Exception ignored) { /* settings remain usable, failure state is rendered */ }
                }
            }
            @Override public void onActivityResumed(Activity activity) {}
            @Override public void onActivityPaused(Activity activity) {}
            @Override public void onActivityStopped(Activity activity) {
                if (activity instanceof ReminderNextActivity) return;
                if (started > 0 && --started == 0) {
                    try { Async.runSync(new Async.Task<Void>() { public Void call() {
                        ReminderService.reconcileNow(BabyCareApp.this); return null;
                    }}); }
                    catch (Exception ignored) {}
                }
            }
            @Override public void onActivitySaveInstanceState(Activity activity, Bundle state) {}
            @Override public void onActivityDestroyed(Activity activity) {}
        });
        repository().setOnChangedListener(new Runnable() { public void run() {
            try { Async.runSync(new Async.Task<Void>() { public Void call() {
                ReminderService.reconcileNow(getApplicationContext()); return null;
            }}); }
            catch (Exception ignored) { /* the record is committed; next refresh shows alarm failure without rolling it back */ }
        }});
        // App process creation also covers a stale provider after reboot or a storage restore.
        Async.run(new Async.Task<Void>() { public Void call() {
            ReminderService.reconcileNow(getApplicationContext()); return null;
        }}, new Async.Callback<Void>() {
            @Override public void onSuccess(Void ignored) {}
            @Override public void onError(Throwable error) {}
        });
    }
}
