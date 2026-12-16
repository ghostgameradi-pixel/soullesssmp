package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;

import java.time.Duration;

/** Time gates, all measured from the persisted SMP start: PvP grace, Day 1 ghost protection, full enforcement. */
public final class SeasonManager {

    private final DataManager data;
    private final Settings settings;

    public SeasonManager(DataManager data, Settings settings) {
        this.data = data;
        this.settings = settings;
    }

    private long remaining(Duration length) {
        long end = data.getSeasonStart() + length.toMillis();
        return Math.max(0L, end - System.currentTimeMillis());
    }

    public long graceRemainingMillis() {
        return data.isDay1Ended() ? 0L : remaining(Duration.ofMinutes(settings.pvpGraceMinutes()));
    }

    public long day1RemainingMillis() {
        return data.isDay1Ended() ? 0L : remaining(Duration.ofHours(settings.day1Hours()));
    }

    public long activationRemainingMillis() {
        return data.isEnforcementForced() ? 0L : remaining(Duration.ofHours(settings.activationHours()));
    }

    public boolean isPvpGrace() {
        return graceRemainingMillis() > 0L;
    }

    public boolean isDay1Active() {
        return day1RemainingMillis() > 0L;
    }

    /** True once lives, ghosting and overflow drops apply. */
    public boolean isEnforcementActive() {
        return activationRemainingMillis() == 0L;
    }

    /** Ends Day 1 protection and the PvP grace period. @return false if both were already over */
    public boolean endDay1() {
        if (!isDay1Active() && !isPvpGrace()) {
            return false;
        }
        data.setDay1Ended(true);
        return true;
    }

    /** Skips the 3-day wait. @return false if enforcement was already active */
    public boolean forceActivation() {
        if (isEnforcementActive()) {
            return false;
        }
        data.setEnforcementForced(true);
        return true;
    }

    public static String format(long millis) {
        Duration d = Duration.ofMillis(millis);
        long days = d.toDays();
        if (days > 0) {
            return days + "d " + d.toHoursPart() + "h";
        }
        return d.toHours() + "h " + d.toMinutesPart() + "m";
    }
}
