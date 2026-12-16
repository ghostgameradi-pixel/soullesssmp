package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.PlayerData;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;

/** Heart rules (cap, floor) and syncing hearts to the max-health attribute. */
public final class HeartManager {

    private final Settings settings;

    public HeartManager(Settings settings) {
        this.settings = settings;
    }

    /** Sets hearts directly, clamped to 1..cap (admin/revival use; the floor only limits losses). */
    public int setHearts(PlayerData d, int hearts) {
        int clamped = Math.clamp(hearts, 1, settings.maxHearts());
        d.setHearts(clamped);
        return clamped;
    }

    /** @return hearts actually gained (never above the cap) */
    public int gain(PlayerData d, int amount) {
        int before = d.getHearts();
        d.setHearts(Math.min(settings.maxHearts(), before + amount));
        return d.getHearts() - before;
    }

    /**
     * Removes hearts but never below the floor. Players at or below the floor lose nothing.
     *
     * @return hearts actually lost
     */
    public int lose(PlayerData d, int amount) {
        int above = Math.max(0, d.getHearts() - settings.floorHearts());
        int lost = Math.min(amount, above);
        d.setHearts(d.getHearts() - lost);
        return lost;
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
