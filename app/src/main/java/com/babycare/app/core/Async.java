package com.babycare.app.core;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** All database and file work runs on one background queue, then returns to the main thread. */
public final class Async {
    public interface Task<T> {
        T call() throws Exception;
    }

    public interface Callback<T> {
        void onSuccess(T value);
        void onError(Throwable error);
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Async() {}

    public static <T> void run(final Task<T> task, final Callback<T> callback) {
        IO.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final T value = task.call();
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onSuccess(value);
                        }
                    });
                } catch (final Throwable error) {
                    MAIN.post(new Runnable() {
                        @Override
                        public void run() {
                            callback.onError(error);
                        }
                    });
                }
            }
        });
    }
}

