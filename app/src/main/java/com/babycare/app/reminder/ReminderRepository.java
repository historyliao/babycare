package com.babycare.app.reminder;

import android.content.Context;

import com.babycare.app.core.AppPrefs;
import com.babycare.app.data.DataException;
import com.babycare.app.domain.RecentState;
import com.babycare.app.domain.ReminderEngine;
import com.babycare.app.domain.ReminderPlanner;
import com.babycare.app.domain.ReminderRule;
import com.babycare.app.domain.ReminderStoreCodec;
import com.babycare.app.domain.TimeUtils;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Atomic internal file, distinct from SQLite care logs and exportable preferences. */
final class ReminderRepository {
    private static final String FILE = "local-reminders.v1.json";
    private static final String DELIVERY = "reminder_delivered_";
    private final Context context;

    ReminderRepository(Context context) { this.context = context.getApplicationContext(); }

    synchronized ReminderEngine load() {
        File file = new File(context.getFilesDir(), FILE);
        if (!file.exists()) return new ReminderEngine();
        try {
            String text = new String(read(file), StandardCharsets.UTF_8);
            ReminderEngine e = ReminderStoreCodec.decode(text);
            return e;
        } catch (IOException | JSONException | IllegalArgumentException e) {
            throw new IllegalStateException("提醒设置读取失败，请在提醒页重新保存。", e);
        }
    }

    synchronized void save(ReminderEngine e) throws IOException {
        try {
            write(new File(context.getFilesDir(), FILE), ReminderStoreCodec.encode(e).getBytes(StandardCharsets.UTF_8));
        } catch (JSONException error) { throw new IOException("Invalid reminder state", error); }
    }

    private static byte[] read(File file) throws IOException {
        FileInputStream in = new FileInputStream(file);
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[2048];
            int n;
            while ((n = in.read(buffer)) != -1) bytes.write(buffer, 0, n);
            return bytes.toByteArray();
        } finally { in.close(); }
    }

    private static void write(File file, byte[] bytes) throws IOException {
        File temp = new File(file.getParentFile(), file.getName() + ".tmp");
        FileOutputStream out = new FileOutputStream(temp);
        try { out.write(bytes); out.flush(); out.getFD().sync(); } finally { out.close(); }
        if (!temp.renameTo(file)) {
            temp.delete();
            throw new IOException("Cannot replace reminder file");
        }
    }
    synchronized boolean fileExists() { return new File(context.getFilesDir(), FILE).exists(); }

    synchronized ReminderEngine reloadAfterUnsent() {
        try { return load(); }
        catch (RuntimeException ignored) { return new ReminderEngine(); }
    }

}
