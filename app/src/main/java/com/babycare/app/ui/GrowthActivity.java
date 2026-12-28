package com.babycare.app.ui;

import android.os.Bundle;
import android.widget.ListView;

import com.babycare.app.BabyCareApp;
import com.babycare.app.R;
import com.babycare.app.core.Async;
import com.babycare.app.data.CareRepository;
import com.babycare.app.model.GrowthRecord;

import java.util.List;

/** Separate growth log: measurements are not fake care events in the daily timeline. */
public final class GrowthActivity extends BaseActivity implements BaseRecordDialog.Listener {
    private CareRepository repo;
    private GrowthAdapter adapter;
    private ListView list;
    private long loadToken;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_growth);
        repo = ((BabyCareApp) getApplication()).repository();
        list = (ListView) findViewById(R.id.growthList);
        adapter = new GrowthAdapter(this, this::edit);
        list.setAdapter(adapter);
        list.setEmptyView(findViewById(R.id.growthEmpty));
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnAddGrowth).setOnClickListener(v ->
                new GrowthDialog(this, null, System.currentTimeMillis(), this).show());
    }

    private void edit(GrowthRecord record) {
        new GrowthDialog(this, record, System.currentTimeMillis(), this).show();
    }

    private void refresh() {
        final long token = ++loadToken;
        Async.run(new Async.Task<List<GrowthRecord>>() {
            @Override
            public List<GrowthRecord> call() {
                return repo.loadGrowthRecords();
            }
        }, new Async.Callback<List<GrowthRecord>>() {
            @Override
            public void onSuccess(List<GrowthRecord> records) {
                if (!alive() || token != loadToken) return;
                adapter.setData(records);
            }

            @Override
            public void onError(Throwable error) {
                if (alive() && token == loadToken) toast("读取身高体重记录失败，请重试。");
            }
        });
    }

    @Override
    public void onRecordsChanged() {
        list.setSelection(0);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }
}
