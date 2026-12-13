package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.PlayerData;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

/** Heart rules (cap, floor, floor unlock) and syncing hearts to the max-health attribute. */
public final class HeartManager {

    private final Settings settings;

    public HeartManager(Settings settings) {
        this.settings = settings;
    }

    public int floorFor(PlayerData d) {
        return d.isFloorUnlocked() ? settings.floorHearts() : settings.absoluteMinHearts();
    }

    /**
     * Sets hearts, clamped to [floor, cap]. Reaching the unlock threshold at any point
     * permanently unlocks the floor.
     *
     * @return the hearts value actually stored
     */
    public int setHearts(PlayerData d, int target) {
        int clamped = Math.clamp(target, floorFor(d), settings.maxHearts());
        d.setHearts(clamped);
        if (clamped >= settings.floorUnlockAt()) {
            d.setFloorUnlocked(true);
        }
        return clamped;
    }

    /** Writes the stored hearts into the player's max health attribute. */
    public void apply(Player player, PlayerData d) {
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        if (max == null) {
            return;
        }
        max.setBaseValue(d.getHearts() * 2.0);
        double limit = max.getValue();
        if (player.getHealth() > limit) {
            player.setHealth(limit);
        }
    }

    public void fillHealth(Player player) {
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        if (max != null) {
            player.setHealth(max.getValue());
        }
    }

    public void heal(Player player, double amount) {
        AttributeInstance max = player.getAttribute(Attribute.MAX_HEALTH);
        if (max != null && amount > 0.0) {
            player.setHealth(Math.min(max.getValue(), player.getHealth() + amount));
        }
    }
}
