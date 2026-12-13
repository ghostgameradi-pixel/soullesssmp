package dev.soulless.smp.config;

import org.bukkit.configuration.file.FileConfiguration;

public record Settings(
        int startHeartsMin,
        int startHeartsMax,
        int maxHearts,
        int floorHearts,
        int floorUnlockAt,
        int absoluteMinHearts,
        int heartsPerKill,
        int soulHeartGain,
        int startLives,
        int goldenHeartGain,
        int reviveLives,
        int day1Hours,
        int particleInterval
) {
    public static Settings load(FileConfiguration c) {
        int maxHearts = Math.clamp(c.getInt("hearts.max", 25), 1, 100);
        int startMin = Math.clamp(c.getInt("hearts.start-min", 10), 1, maxHearts);
        int startMax = Math.clamp(c.getInt("hearts.start-max", 15), startMin, maxHearts);
        int floor = Math.clamp(c.getInt("hearts.floor", 12), 1, maxHearts);
        int unlockAt = Math.clamp(c.getInt("hearts.floor-unlock-at", 15), floor, maxHearts);
        int absMin = Math.clamp(c.getInt("hearts.absolute-min", 1), 1, floor);
        int perKill = Math.clamp(c.getInt("hearts.per-kill", 2), 1, maxHearts);
        int soulGain = Math.clamp(c.getInt("hearts.soul-heart-gain", 2), 1, maxHearts);
        int startLives = Math.clamp(c.getInt("lives.start", 3), 1, 1000);
        int goldenGain = Math.clamp(c.getInt("lives.golden-heart-gain", 3), 1, 1000);
        int reviveLives = Math.clamp(c.getInt("lives.revive-lives", 3), 1, 1000);
        int day1Hours = Math.clamp(c.getInt("day1.duration-hours", 24), 0, 24 * 365);
        int interval = Math.clamp(c.getInt("ghost.particle-interval-ticks", 10), 1, 200);
        return new Settings(startMin, startMax, maxHearts, floor, unlockAt, absMin, perKill, soulGain,
                startLives, goldenGain, reviveLives, day1Hours, interval);
    }
}
