package com.babycare.app.core;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;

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
    /**
     * True only while this thread is executing a task on the single IO queue. A task may call
     * runSync to do follow-up work that must stay ordered with the write (for example, rescheduling
     * reminders after a care record commits). Re-submitting to IO and waiting here would deadlock.
     */
    private static final ThreadLocal<Boolean> ON_IO_WORKER = new ThreadLocal<>();

    private Async() {}

    public static <T> T runSync(Task<T> task) throws Exception {
        // Already on the unique worker: run inline so committed records can refresh reminders
        // before the save callback is delivered to the UI. Other callers (UI, broadcast receiver)
        // still execute on IO, keeping all state changes serialized.
        if (Boolean.TRUE.equals(ON_IO_WORKER.get())) return task.call();
        final FutureTask<T> result = new FutureTask<>(() -> task.call());
        IO.execute(result);
        try { return result.get(); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw e; }
        catch (java.util.concurrent.ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof Exception) throw (Exception) cause;
            if (cause instanceof Error) throw (Error) cause;
            throw new RuntimeException(cause);
        }
    }

    public static <T> void run(final Task<T> task, final Callback<T> callback) {
        IO.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    ON_IO_WORKER.set(Boolean.TRUE);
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
                } finally {
                    ON_IO_WORKER.remove();
                }
            }
        });
    }
}
