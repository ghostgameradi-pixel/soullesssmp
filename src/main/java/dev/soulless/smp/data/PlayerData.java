package dev.soulless.smp.data;

import java.util.UUID;

/** Mutable per-player state. Every change notifies the owning DataManager so it gets saved. */
public final class PlayerData {

    private final UUID uuid;
    private final Runnable onChange;
    private volatile String name;
    private volatile int hearts;
    private volatile int lives;
    private volatile int goldenLives;
    private volatile boolean ghost;
    private volatile boolean restorePending;

    public PlayerData(UUID uuid, String name, Runnable onChange) {
        this.uuid = uuid;
        this.name = name;
        this.onChange = onChange;
    }

    public UUID getUuid() { return uuid; }
    public String getName() { return name; }
    public int getHearts() { return hearts; }
    public int getLives() { return lives; }
    public int getGoldenLives() { return goldenLives; }
    public boolean isGhost() { return ghost; }
    public boolean isRestorePending() { return restorePending; }

    /** Normal lives plus golden lives. */
    public int totalLives() { return lives + goldenLives; }

    public void setName(String name) {
        if (!this.name.equals(name)) {
            this.name = name;
            onChange.run();
        }
    }

    public void setHearts(int hearts) {
        if (this.hearts != hearts) {
            this.hearts = hearts;
            onChange.run();
        }
    }

    public void setLives(int lives) {
        int v = Math.max(0, lives);
        if (this.lives != v) {
            this.lives = v;
            onChange.run();
        }
    }

    public void setGoldenLives(int goldenLives) {
        int v = Math.max(0, goldenLives);
        if (this.goldenLives != v) {
            this.goldenLives = v;
            onChange.run();
        }
    }

    public void setGhost(boolean ghost) {
        if (this.ghost != ghost) {
            this.ghost = ghost;
            onChange.run();
        }
    }

    /** True when the player was revived while offline and still needs their ghost state undone on join. */
    public void setRestorePending(boolean restorePending) {
        if (this.restorePending != restorePending) {
            this.restorePending = restorePending;
            onChange.run();
        }
    }
}
