package dev.soulless.smp.config;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.List;
import java.util.Locale;

/** Live view over config.yml: every getter reads the current config, so /soulless reload takes effect. */
public final class Settings {

    private FileConfiguration cfg;

    public Settings(FileConfiguration cfg) {
        this.cfg = cfg;
    }

    public void reload(FileConfiguration fresh) {
        this.cfg = fresh;
    }

    public FileConfiguration config() {
        return cfg;
    }

    // ---- hearts
    public int maxHearts() { return Math.clamp(cfg.getInt("hearts.max", 25), 1, 100); }
    public int startHeartsMin() { return Math.clamp(cfg.getInt("hearts.start-min", 10), 1, maxHearts()); }
    public int startHeartsMax() { return Math.clamp(cfg.getInt("hearts.start-max", 15), startHeartsMin(), maxHearts()); }
    public int floorHearts() { return Math.clamp(cfg.getInt("hearts.floor", 12), 1, maxHearts()); }
    public int heartsPerKill() { return Math.clamp(cfg.getInt("hearts.per-kill", 2), 1, maxHearts()); }
    public int heartItemGain() { return Math.clamp(cfg.getInt("hearts.heart-item-gain", 2), 1, maxHearts()); }

    // ---- lives
    public int baseLives() { return Math.clamp(cfg.getInt("lives.base", 3), 1, 1000); }
    public int maxRegularLives() { return Math.clamp(cfg.getInt("lives.max-regular", 4), baseLives(), 1000); }
    public boolean stealLifeOnKill() { return cfg.getBoolean("lives.steal-on-kill", true); }
    public int goldenMax() { return Math.clamp(cfg.getInt("golden-hearts.max-per-player", 2), 0, 1000); }
    public int goldenGain() { return Math.clamp(cfg.getInt("golden-hearts.gain-per-use", 1), 1, 1000); }

    // ---- time gates
    public int pvpGraceMinutes() { return Math.clamp(cfg.getInt("time.pvp-grace-minutes", 10), 0, 100000); }
    public int day1Hours() { return Math.clamp(cfg.getInt("time.day1-hours", 24), 0, 100000); }
    public int activationHours() { return Math.clamp(cfg.getInt("time.activation-hours", 72), 0, 100000); }
    public boolean heartsBeforeActivation() { return cfg.getBoolean("time.hearts-active-before-activation", true); }

    // ---- overflow / anti-farm
    public boolean overflowRequireBoth() { return cfg.getBoolean("overflow.require-both-maxed", true); }
    public int pairCooldownMinutes() { return Math.clamp(cfg.getInt("anti-farm.pair-cooldown-minutes", 30), 0, 100000); }
    public boolean blockSameIp() { return cfg.getBoolean("anti-farm.block-same-ip", true); }
    public int maxKillsPerHour() { return Math.clamp(cfg.getInt("anti-farm.max-rewarded-kills-per-hour", 8), 0, 100000); }

    // ---- ghosts
    public int ghostTpRange() { return Math.clamp(cfg.getInt("ghost.teleport-range", 50), 1, 10000); }
    public int ghostTpCooldownSeconds() { return Math.clamp(cfg.getInt("ghost.teleport-cooldown-seconds", 10), 0, 100000); }
    public int particleInterval() { return Math.clamp(cfg.getInt("ghost.particle-interval-ticks", 10), 1, 200); }
    public boolean ghostHearLiving() { return cfg.getBoolean("ghost.hear-living-chat", false); }
    public List<String> blockedCommands() {
        return cfg.getStringList("ghost.blocked-commands").stream().map(s -> s.toLowerCase(Locale.ROOT)).toList();
    }

    // ---- revival
    public int revivalRequiredBlocks() { return Math.clamp(cfg.getInt("revival.required-gold-blocks", 10), 1, 2304); }
    public int revivalMaxOffering() { return Math.clamp(cfg.getInt("revival.max-offering-blocks", 30), revivalRequiredBlocks(), 2304); }
    public int revivalBaseHearts() { return Math.clamp(cfg.getInt("revival.base-hearts", 12), 1, maxHearts()); }
    public int revivalBlocksPerHeart() { return Math.clamp(cfg.getInt("revival.blocks-per-extra-heart", 3), 1, 2304); }
    public int revivalMaxHearts() { return Math.clamp(cfg.getInt("revival.max-hearts", 20), revivalBaseHearts(), maxHearts()); }
    public int reviveLives() { return Math.clamp(cfg.getInt("revival.lives", 3), 1, 1000); }

    // ---- 2nd Chance / altar
    public int scMaxDurability() { return Math.clamp(cfg.getInt("second-chance.max-durability", 4), 1, 1000); }
    public boolean scPvpOnly() { return cfg.getBoolean("second-chance.pvp-only", true); }
    public boolean altarEnabled() { return cfg.getBoolean("anchor-altar.enabled", true); }
    public double altarChance() { return Math.clamp(cfg.getDouble("anchor-altar.chance-per-new-chunk", 0.0008), 0.0, 1.0); }
    public double secondChanceChance() { return Math.clamp(cfg.getDouble("anchor-altar.second-chance-chance", 0.10), 0.0, 1.0); }
}
