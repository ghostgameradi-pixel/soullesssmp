package dev.soulless.smp.data;

import java.util.UUID;

/** Mutable per-player state. Every change notifies the owning DataManager so it gets saved. */
public final class PlayerData {

    private final UUID uuid;
    private final Runnable onChange;
    private String name;
    private int hearts;
    private int lives;
    private int goldenLives;
    private boolean floorUnlocked;
    private boolean ghost;
    private boolean restorePending;

    public PlayerData(UUID uuid, String name, Runnable onChange) {
        this.uuid = uuid;
        this.name = name;
        this.onChange = onChange;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (!this.name.equals(name)) {
            this.name = name;
            onChange.run();
        }
    }

    public int getHearts() {
        return hearts;
    }

    public void setHearts(int hearts) {
        if (this.hearts != hearts) {
            this.hearts = hearts;
            onChange.run();
        }
    }

    public int getLives() {
        return lives;
    }

    public void setLives(int lives) {
        int v = Math.max(0, lives);
        if (this.lives != v) {
            this.lives = v;
            onChange.run();
        }
    }

    public int getGoldenLives() {
        return goldenLives;
    }

    public void setGoldenLives(int goldenLives) {
        int v = Math.max(0, goldenLives);
        if (this.goldenLives != v) {
            this.goldenLives = v;
            onChange.run();
        }
    }

    public int totalLives() {
        return lives + goldenLives;
    }

    public boolean isFloorUnlocked() {
        return floorUnlocked;
    }

    public void setFloorUnlocked(boolean floorUnlocked) {
        if (this.floorUnlocked != floorUnlocked) {
            this.floorUnlocked = floorUnlocked;
            onChange.run();
        }
    }

    public boolean isGhost() {
        return ghost;
    }

    public void setGhost(boolean ghost) {
        if (this.ghost != ghost) {
            this.ghost = ghost;
            onChange.run();
        }
    }

    /** True when the player was revived while offline and still needs their ghost state undone on join. */
    public boolean isRestorePending() {
        return restorePending;
    }

    public void setRestorePending(boolean restorePending) {
        if (this.restorePending != restorePending) {
            this.restorePending = restorePending;
            onChange.run();
        }
    }
}
