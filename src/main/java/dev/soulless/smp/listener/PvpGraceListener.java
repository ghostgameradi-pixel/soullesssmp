package dev.soulless.smp.listener;

import dev.soulless.smp.manager.SeasonManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;

/** No player-vs-player damage during the PvP grace period at the start of the SMP. */
public final class PvpGraceListener implements Listener {

    private final SeasonManager season;

    public PvpGraceListener(SeasonManager season) {
        this.season = season;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPvp(EntityDamageByEntityEvent e) {
        if (!(e.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = null;
        if (e.getDamager() instanceof Player direct) {
            attacker = direct;
        } else if (e.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
        }
        if (attacker == null || attacker.equals(victim) || !season.isPvpGrace()) {
            return;
        }
        e.setCancelled(true);
        attacker.sendActionBar(Component.text("PvP grace: "
                + SeasonManager.format(season.graceRemainingMillis()) + " left", NamedTextColor.YELLOW));
    }
}
