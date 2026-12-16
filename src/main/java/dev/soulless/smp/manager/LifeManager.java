package dev.soulless.smp.manager;

import dev.soulless.smp.data.PlayerData;

/**
 * Life accounting. Normal lives are spent first; golden lives are protected and only
 * spent once no normal lives remain. Golden lives are never transferred to a killer.
 */
public final class LifeManager {

    public enum Outcome {
        LIFE_LOST,
        GHOSTED,
        DAY1_PROTECTED
    }

    public record LifeLoss(boolean regularTaken, Outcome outcome) {
    }

    private final SeasonManager season;

    public LifeManager(SeasonManager season) {
        this.season = season;
    }

    public LifeLoss loseLife(PlayerData d) {
        boolean regular = false;
        if (d.getLives() > 0) {
            d.setLives(d.getLives() - 1);
            regular = true;
        } else if (d.getGoldenLives() > 0) {
            d.setGoldenLives(d.getGoldenLives() - 1);
        }

        if (d.totalLives() <= 0) {
            if (season.isDay1Active()) {
                d.setLives(1); // Day 1 protection: always keep at least one life
                return new LifeLoss(regular, Outcome.DAY1_PROTECTED);
            }
            return new LifeLoss(regular, Outcome.GHOSTED);
        }
        return new LifeLoss(regular, Outcome.LIFE_LOST);
    }
}
