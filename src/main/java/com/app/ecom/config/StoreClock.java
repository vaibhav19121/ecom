package com.app.ecom.config;

import java.time.ZoneId;

/** The store's local time zone, used for date filters and daily reports. */
public final class StoreClock {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private StoreClock() {
    }
}
