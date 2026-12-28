package com.babycare.app.data;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Framework-only SQLite schema. No AndroidX or ORM dependency is needed. */
public final class CareDatabase extends SQLiteOpenHelper {
    public static final String NAME = "babycare.db";
    public static final int VERSION = 2;

    static final String TABLE_FEEDING = "feeding";
    static final String TABLE_DIAPER = "diaper";
    static final String TABLE_SLEEP = "sleep";

    static final String SCHEMA_FEEDING =
            "CREATE TABLE feeding ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "occurred_at INTEGER NOT NULL,"
                    + "method TEXT NOT NULL CHECK(method IN ('direct','bottle')),"
                    + "amount_ml INTEGER CHECK(amount_ml IS NULL OR (amount_ml >= 1 AND amount_ml <= 2000)),"
                    + "duration_min INTEGER CHECK(duration_min IS NULL OR (duration_min >= 1 AND duration_min <= 1440)),"
                    + "created_at INTEGER NOT NULL,"
                    + "updated_at INTEGER NOT NULL"
                    + ");";

    static final String SCHEMA_DIAPER =
            "CREATE TABLE diaper ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "occurred_at INTEGER NOT NULL,"
                    + "has_urine INTEGER NOT NULL CHECK(has_urine IN (0,1)),"
                    + "urine_level INTEGER CHECK(urine_level IS NULL OR urine_level IN (1,2,3)),"
                    + "has_stool INTEGER NOT NULL CHECK(has_stool IN (0,1)),"
                    + "stool_level INTEGER CHECK(stool_level IS NULL OR stool_level IN (1,2,3)),"
                    + "stool_color TEXT CHECK(stool_color IS NULL OR stool_color IN "
                    + "('yellow','green','brown','black','red','pale','other')),"
                    + "created_at INTEGER NOT NULL,"
                    + "updated_at INTEGER NOT NULL,"
                    + "CHECK(has_urine = 1 OR has_stool = 1),"
                    + "CHECK(has_urine = 1 OR urine_level IS NULL),"
                    + "CHECK(has_stool = 1 OR stool_level IS NULL),"
                    + "CHECK(has_stool = 1 OR stool_color IS NULL)"
                    + ");";

    static final String SCHEMA_SLEEP =
            "CREATE TABLE sleep ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "start_at INTEGER NOT NULL,"
                    + "end_at INTEGER CHECK(end_at IS NULL OR end_at > start_at),"
                    + "created_at INTEGER NOT NULL,"
                    + "updated_at INTEGER NOT NULL"
                    + ");";

    public CareDatabase(Context context) {
        super(context.getApplicationContext(), NAME, null, VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SCHEMA_FEEDING);
        db.execSQL(SCHEMA_DIAPER);
        db.execSQL(SCHEMA_SLEEP);
        db.execSQL("CREATE INDEX feeding_time_idx ON feeding(occurred_at);");
        db.execSQL("CREATE INDEX diaper_time_idx ON diaper(occurred_at);");
        db.execSQL("CREATE INDEX sleep_time_idx ON sleep(start_at, end_at);");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE diaper ADD COLUMN stool_color TEXT "
                    + "CHECK(stool_color IS NULL OR stool_color IN "
                    + "('yellow','green','brown','black','red','pale','other'))");
        }
    }
}
