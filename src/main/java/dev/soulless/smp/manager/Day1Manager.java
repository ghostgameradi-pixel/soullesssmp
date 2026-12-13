package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;

import java.time.Duration;

/** Day 1 protection: for the first N hours of the season nobody can be turned into a ghost. */
public final class Day1Manager {

    private final DataManager data;
    private final Settings settings;

    public Day1Manager(DataManager data, Settings settings) {
        this.data = data;
        this.settings = settings;
    }

    public long remainingMillis() {
        if (data.isDay1Ended()) {
            return 0L;
        }
        long end = data.getSeasonStart() + Duration.ofHours(settings.day1Hours()).toMillis();
        return Math.max(0L, end - System.currentTimeMillis());
    }

    public boolean isActive() {
        return remainingMillis() > 0L;
    }

    /** @return false if Day 1 protection was already over */
    public boolean endNow() {
        if (!isActive()) {
            return false;
        }
        data.setDay1Ended(true);
        return true;
    }
}
