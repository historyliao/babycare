package com.babycare.app.ui;

import android.os.Bundle;
import android.widget.TextView;

import com.babycare.app.R;

/** Secondary read-only pages for rules and about text, kept out of the settings front page. */
public final class InfoActivity extends BaseActivity {
    public static final String EXTRA_INFO = "info";
    public static final int INFO_RULES = 1;
    public static final int INFO_ABOUT = 2;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_info);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        TextView title = (TextView) findViewById(R.id.infoTitle);
        TextView body = (TextView) findViewById(R.id.infoBody);
        int info = getIntent() == null ? INFO_RULES : getIntent().getIntExtra(EXTRA_INFO, INFO_RULES);
        if (info == INFO_ABOUT) {
            title.setText(R.string.about_title);
            body.setText(getString(R.string.offline_badge) + "\n\n"
                    + getString(R.string.version_line, versionName()) + "\n"
                    + getString(R.string.compatibility) + "\n\n"
                    + getString(R.string.privacy_line));
        } else {
            title.setText(R.string.rules_title);
            body.setText(join(getResources().getStringArray(R.array.rules), "\n\n"));
        }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0.6.0";
        }
    }

    private static String join(String[] parts, String delimiter) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) b.append(delimiter);
            b.append(parts[i]);
        }
        return b.toString();
    }
}
