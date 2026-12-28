package com.babycare.app;

import android.app.Application;

import com.babycare.app.data.CareRepository;

public final class BabyCareApp extends Application {
    private CareRepository repository;

    public CareRepository repository() {
        if (repository == null) repository = new CareRepository(this);
        return repository;
    }
}

