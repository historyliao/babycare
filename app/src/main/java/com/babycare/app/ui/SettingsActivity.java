package com.babycare.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;

import com.babycare.app.BabyCareApp;
import com.babycare.app.R;
import com.babycare.app.core.AppPrefs;
import com.babycare.app.core.Async;
import com.babycare.app.data.CareRepository;
import com.babycare.app.domain.BackupCodec;
import com.babycare.app.domain.BackupData;
import com.babycare.app.domain.BackupException;
import com.babycare.app.domain.TimeUtils;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;

public final class SettingsActivity extends BaseActivity {
    private static final int REQ_EXPORT = 1001;
    private static final int REQ_IMPORT = 1002;
    private static final int MAX_BACKUP_BYTES = 20_000_000;

    private CareRepository repo;
    private Switch nightSwitch;
    private TextView localCounts;
    private TextView backupStatus;
    private TextView aboutSummary;
    private TextView remindersSummary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        repo = ((BabyCareApp) getApplication()).repository();
        nightSwitch = (Switch) findViewById(R.id.nightSwitch);
        localCounts = (TextView) findViewById(R.id.localCounts);
        backupStatus = (TextView) findViewById(R.id.backupStatus);
        aboutSummary = (TextView) findViewById(R.id.aboutSummary);
        remindersSummary = (TextView) findViewById(R.id.remindersSummary);
        View reminderRow = (View) remindersSummary.getParent().getParent();
        reminderRow.setOnClickListener(v -> startActivity(new Intent(this, RemindersActivity.class)));

        aboutSummary.setText(getString(R.string.about_row_summary, versionName()));
        findViewById(R.id.rowRules).setOnClickListener(v -> {
            Intent intent = new Intent(this, InfoActivity.class);
            intent.putExtra(InfoActivity.EXTRA_INFO, InfoActivity.INFO_RULES);
            startActivity(intent);
        });
        findViewById(R.id.rowAbout).setOnClickListener(v -> {
            Intent intent = new Intent(this, InfoActivity.class);
            intent.putExtra(InfoActivity.EXTRA_INFO, InfoActivity.INFO_ABOUT);
            startActivity(intent);
        });

        nightSwitch.setChecked(ThemeManager.isNight(this));
        nightSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            if (checked == ThemeManager.isNight(SettingsActivity.this)) return;
            AppPrefs.setNight(SettingsActivity.this, checked);
            recreate();
        });
        findViewById(R.id.btnExport).setOnClickListener(v -> beginExport());
        findViewById(R.id.btnImport).setOnClickListener(v -> beginImport());
        refreshBackupStatus();
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0.1.0";
        }
    }

    private void refreshCounts() {
        Async.run(new Async.Task<CareRepository.RecordCounts>() {
            @Override
            public CareRepository.RecordCounts call() {
                return repo.counts();
            }
        }, new Async.Callback<CareRepository.RecordCounts>() {
            @Override
            public void onSuccess(CareRepository.RecordCounts value) {
                if (!alive()) return;
                localCounts.setText(getString(R.string.local_counts_format,
                        value.feedings, value.diapers, value.sleeps, value.growth));
            }

            @Override
            public void onError(Throwable error) {
                if (alive()) localCounts.setText("暂时无法读取本机记录数量。");
            }
        });
    }

    private void refreshBackupStatus() {
        long last = AppPrefs.lastBackupAt(this);
        if (last <= 0) {
            backupStatus.setText(R.string.backup_status_never);
            return;
        }
        long now = System.currentTimeMillis();
        String when;
        if (TimeUtils.isSameDay(last, now)) {
            when = getString(R.string.backup_status_today, TimeUtils.time(last));
        } else {
            when = getString(R.string.backup_status_date, TimeUtils.monthDay(last), TimeUtils.time(last));
        }
        backupStatus.setText(getString(R.string.backup_status_last, when));
    }

    private void beginExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, getString(R.string.export_filename_prefix) + "-" + fileTimestamp() + ".json");
        try {
            startActivityForResult(intent, REQ_EXPORT);
        } catch (ActivityNotFoundException e) {
            toast(getString(R.string.picker_unavailable));
        }
    }

    private void beginImport() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_IMPORT);
        } catch (ActivityNotFoundException e) {
            toast(getString(R.string.picker_unavailable));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) exportTo(uri);
        else if (requestCode == REQ_IMPORT) readImport(uri);
    }

    private void exportTo(final Uri uri) {
        Async.run(new Async.Task<Void>() {
            @Override
            public Void call() throws Exception {
                BackupData backup = repo.exportAll(ThemeManager.isNight(SettingsActivity.this));
                String json = BackupCodec.encode(backup, System.currentTimeMillis());
                OutputStream out = getContentResolver().openOutputStream(uri, "wt");
                if (out == null) throw new IOException("Cannot open the selected document.");
                try {
                    out.write(json.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                } finally {
                    out.close();
                }
                AppPrefs.recordBackup(SettingsActivity.this, System.currentTimeMillis());
                return null;
            }
        }, new Async.Callback<Void>() {
            @Override
            public void onSuccess(Void value) {
                if (alive()) {
                    refreshBackupStatus();
                    toast(getString(R.string.toast_exported));
                }
            }

            @Override
            public void onError(Throwable error) {
                if (!alive()) return;
                toast(getString(R.string.toast_export_failed));
            }
        });
    }

    private void readImport(final Uri uri) {
        Async.run(new Async.Task<ImportPreview>() {
            @Override
            public ImportPreview call() throws Exception {
                byte[] bytes = readLimited(uri);
                String text = new String(bytes, StandardCharsets.UTF_8);
                ImportPreview preview = new ImportPreview();
                preview.data = BackupCodec.decode(text, System.currentTimeMillis());
                preview.current = repo.counts();
                return preview;
            }
        }, new Async.Callback<ImportPreview>() {
            @Override
            public void onSuccess(final ImportPreview preview) {
                if (!alive()) return;
                confirmRestore(preview);
            }

            @Override
            public void onError(Throwable error) {
                if (!alive()) return;
                String message = error instanceof BackupException
                        ? error.getMessage() : "无法读取这个文件，请确认它是一份完整的备份。";
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle("无法恢复备份")
                        .setMessage(message)
                        .setPositiveButton(R.string.ok, null)
                        .show();
            }
        });
    }

    private byte[] readLimited(Uri uri) throws Exception {
        InputStream in = getContentResolver().openInputStream(uri);
        if (in == null) throw new BackupException("无法打开这个文件。");
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int total = 0;
            int n;
            while ((n = in.read(buffer)) != -1) {
                total += n;
                if (total > MAX_BACKUP_BYTES) throw new BackupException("备份文件过大，无法安全导入。");
                out.write(buffer, 0, n);
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    private void confirmRestore(final ImportPreview preview) {
        BackupData b = preview.data;
        CareRepository.RecordCounts c = preview.current;
        String message = "备份包含：吃奶 " + b.feedings.size() + " 条、尿布 "
                + b.diapers.size() + " 条、睡眠 " + b.sleeps.size()
                + " 条、身高体重 " + b.growth.size() + " 条。\n\n"
                + "当前本机：吃奶 " + c.feedings + " 条、尿布 " + c.diapers
                + " 条、睡眠 " + c.sleeps + " 条、身高体重 " + c.growth + " 条。\n\n"
                + "恢复会清空本机现有记录并替换为备份内容。恢复前会自动把当前数据保存一份本机副本。";
        new AlertDialog.Builder(this)
                .setTitle(R.string.restore_title)
                .setMessage(message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.restore_confirm, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        restore(preview.data);
                    }
                })
                .show();
    }

    private void restore(final BackupData data) {
        final boolean nightBefore = ThemeManager.isNight(this);
        Async.run(new Async.Task<RestoreResult>() {
            @Override
            public RestoreResult call() throws Exception {
                String safetyPath = writeSafetyCopy();
                repo.replaceAll(data);
                AppPrefs.setNight(SettingsActivity.this, data.nightMode);
                RestoreResult result = new RestoreResult();
                result.safetyPath = safetyPath;
                result.counts = repo.counts();
                result.nightMode = data.nightMode;
                return result;
            }
        }, new Async.Callback<RestoreResult>() {
            @Override
            public void onSuccess(final RestoreResult result) {
                if (!alive()) return;
                refreshCounts();
                String message = "已恢复：吃奶 " + result.counts.feedings + " 条、尿布 "
                        + result.counts.diapers + " 条、睡眠 " + result.counts.sleeps
                        + " 条、身高体重 " + result.counts.growth + " 条。\n\n"
                        + "恢复前的数据副本已保存到：\n" + result.safetyPath;
                AlertDialog dialog = new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle("恢复完成")
                        .setMessage(message)
                        .setPositiveButton(R.string.ok, null)
                        .create();
                dialog.setOnDismissListener(d -> {
                    if (nightBefore != result.nightMode) recreate();
                });
                dialog.show();
            }

            @Override
            public void onError(Throwable error) {
                if (!alive()) return;
                String reason = error instanceof BackupException || error instanceof com.babycare.app.data.DataException
                        ? error.getMessage() : null;
                String message = getString(R.string.toast_restore_failed);
                if (reason != null && !reason.trim().isEmpty()) message += "\n" + reason;
                new AlertDialog.Builder(SettingsActivity.this)
                        .setTitle("无法恢复")
                        .setMessage(message)
                        .setPositiveButton(R.string.ok, null)
                        .show();
            }
        });
    }

    /** Returns a filesystem path the user can find in a file manager. */
    private String writeSafetyCopy() throws Exception {
        BackupData current = repo.exportAll(ThemeManager.isNight(this));
        String json = BackupCodec.encode(current, System.currentTimeMillis());
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        String name = "before-restore-" + preciseFileTimestamp() + ".json";
        File dir = getExternalFilesDir("backups");
        if (dir != null) {
            try {
                return writeFile(dir, name, bytes);
            } catch (IOException ignored) {
                // Fall back to internal app storage if external storage is unavailable.
            }
        }
        return writeFile(new File(getFilesDir(), "backups"), name, bytes);
    }

    private static String writeFile(File dir, String name, byte[] bytes) throws IOException {
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create backup directory.");
        File file = new File(dir, name);
        FileOutputStream out = new FileOutputStream(file);
        try {
            out.write(bytes);
            out.flush();
        } finally {
            out.close();
        }
        return file.getAbsolutePath();
    }

    private String fileTimestamp() {
        Calendar c = Calendar.getInstance();
        return String.format("%04d%02d%02d-%02d%02d", c.get(Calendar.YEAR),
                c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH),
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    private String preciseFileTimestamp() {
        Calendar c = Calendar.getInstance();
        return fileTimestamp() + String.format("%02d%03d", c.get(Calendar.SECOND),
                c.get(Calendar.MILLISECOND));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshCounts();
        refreshBackupStatus();
        refreshReminders();
    }

    private static final class ImportPreview {
        BackupData data;
        CareRepository.RecordCounts current;
    }

    private static final class RestoreResult {
        String safetyPath;
        CareRepository.RecordCounts counts;
        boolean nightMode;
    }
    private void refreshReminders() {
        com.babycare.app.reminder.ReminderService.Status status = com.babycare.app.reminder.ReminderService.reconcileNow(this);
        View row = findViewById(R.id.rowReminders);
        StringBuilder summary = new StringBuilder();
        for (com.babycare.app.domain.ReminderRule.Kind kind : com.babycare.app.domain.ReminderRule.Kind.values()) {
            com.babycare.app.domain.ReminderRule r = status.engine.get(kind);
            if (!r.enabled) continue;
            if (summary.length() > 0) summary.append("；");
            summary.append(com.babycare.app.reminder.ReminderText.name(this, r)).append(" ");
            com.babycare.app.domain.ReminderPlanner.Occurrence o = status.engine.preview(kind, status.facts, status.now);
            summary.append(o == null ? getString(R.string.reminder_wait_anchor)
                    : com.babycare.app.reminder.ReminderText.when(this, o.at, status.now));
        }
        if (status.failed) summary = new StringBuilder(status.error);
        else if (!status.notifications && summary.length() > 0) summary.append(" · ").append(getString(R.string.reminder_system_pending));
        String text = summary.length() == 0 ? getString(R.string.reminder_empty) : summary.toString();
        remindersSummary.setText(text);
        remindersSummary.setTag(R.id.rowReminders, text);

    }

}
