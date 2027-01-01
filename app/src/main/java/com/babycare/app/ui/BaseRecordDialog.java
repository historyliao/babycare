package com.babycare.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.RadioGroup;
import android.widget.Toast;

import com.babycare.app.BabyCareApp;
import com.babycare.app.R;
import com.babycare.app.core.Async;
import com.babycare.app.data.CareRepository;
import com.babycare.app.data.DataException;
import com.babycare.app.domain.BackupException;

/** Shared bottom-sheet window setup, threaded save/delete plumbing and error dialogs. */
public abstract class BaseRecordDialog extends Dialog {
    public interface Listener {
        void onRecordsChanged();
    }

    protected final Activity activity;
    protected final CareRepository repo;
    protected final Listener listener;
    private boolean saveInProgress;

    protected BaseRecordDialog(Activity activity, Listener listener) {
        super(activity, ThemeManager.dialogTheme(activity));
        this.activity = activity;
        this.repo = ((BabyCareApp) activity.getApplication()).repository();
        this.listener = listener;
        setOwnerActivity(activity);
        setCanceledOnTouchOutside(true);
    }

    @Override
    public void show() {
        super.show();
        Window window = getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    protected int dp(float value) {
        return (int) (value * getContext().getResources().getDisplayMetrics().density + 0.5f);
    }

    protected void showMessage(String title, String message) {
        if (activity.isFinishing()) return;
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    protected void showError(Throwable error) {
        String message = error == null ? "请重试。" : error.getMessage();
        if (!(error instanceof DataException) && !(error instanceof BackupException)) {
            message = "请重试。";
        }
        if (message == null || message.trim().isEmpty()) message = "请重试。";
        showMessage(activity.getString(R.string.dialog_data_error), message);
    }

    protected void saved() {
        saveInProgress = false;
        onSavedDraft();
        Toast.makeText(activity, R.string.toast_saved, Toast.LENGTH_SHORT).show();
        dismiss();
        listener.onRecordsChanged();
    }

    /** Called once a save has committed, before the dialog is dismissed. */
    protected void onSavedDraft() {}

    /** Disable the submit button and ignore outside/back dismissals while the write is in flight. */
    protected void beginSave(View button) {
        saveInProgress = true;
        if (button != null) button.setEnabled(false);
    }

    protected void saveFailed(View button) {
        saveInProgress = false;
        if (button != null) button.setEnabled(true);
    }

    protected boolean recordDraftDirty() { return false; }

    @Override public void dismiss() {
        if (saveInProgress) return;
        if (recordDraftDirty() && activity != null && !activity.isFinishing()) {
            new AlertDialog.Builder(activity).setTitle(R.string.cancel).setMessage("放弃这次未保存的记录？")
                    .setNegativeButton(R.string.cancel, null).setPositiveButton("放弃", (d, which) -> super.dismiss()).show();
            return;
        }
        super.dismiss();
    }

    protected float dpF(float value) { return value * getContext().getResources().getDisplayMetrics().density; }

    protected void confirmDelete(final Async.Task<Void> deleteTask, final View deleteButton) {
        confirmDelete(deleteTask, deleteButton, R.string.delete_message);
    }

    protected void confirmDelete(final Async.Task<Void> deleteTask, final View deleteButton,
                                 int messageRes) {
        new AlertDialog.Builder(activity)
                .setTitle(R.string.delete_title)
                .setMessage(messageRes)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (saveInProgress) return;
                        if (deleteButton != null) deleteButton.setEnabled(false);
                        Async.run(deleteTask, new Async.Callback<Void>() {
                            @Override
                            public void onSuccess(Void value) {
                                onSavedDraft();
                                Toast.makeText(activity, "已删除", Toast.LENGTH_SHORT).show();
                                dismiss();
                                listener.onRecordsChanged();
                            }

                            @Override
                            public void onError(Throwable error) {
                                if (deleteButton != null) deleteButton.setEnabled(true);
                                showError(error);
                            }
                        });
                    }
                })
                .show();
    }

    /** Maps a checked level radio to null / 1 / 2 / 3. */
    protected static Integer selectedLevel(RadioGroup group, int smallId, int mediumId,
                                           int largeId, int noneId) {
        int id = group.getCheckedRadioButtonId();
        if (id == smallId) return 1;
        if (id == mediumId) return 2;
        if (id == largeId) return 3;
        return null;
    }

    protected static void setGroupEnabled(RadioGroup group, boolean enabled) {
        group.setEnabled(enabled);
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            child.setEnabled(enabled);
            child.setAlpha(enabled ? 1f : 0.42f);
        }
    }
}
