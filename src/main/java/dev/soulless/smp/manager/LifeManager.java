package dev.soulless.smp.manager;

import dev.soulless.smp.data.PlayerData;

/**
 * Life accounting. Regular lives are spent first; golden lives are protected and only
 * spent once no regular lives remain. Golden lives are never transferred to a killer.
 */
public final class LifeManager {

    public enum DeathOutcome {
        LIFE_LOST,
        GHOSTED,
        DAY1_PROTECTED
    }

    private final Day1Manager day1;

    public LifeManager(Day1Manager day1) {
        this.day1 = day1;
    }

    public DeathOutcome onPvpDeath(PlayerData d) {
        if (d.getLives() > 0) {
            d.setLives(d.getLives() - 1);
        } else if (d.getGoldenLives() > 0) {
            d.setGoldenLives(d.getGoldenLives() - 1);
        }

        if (d.totalLives() <= 0) {
            if (day1.isActive()) {
                d.setLives(1); // Day 1 protection: always keep at least one life
                return DeathOutcome.DAY1_PROTECTED;
            }
            return DeathOutcome.GHOSTED;
        }
        return DeathOutcome.LIFE_LOST;
    }
}
