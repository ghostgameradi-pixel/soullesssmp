package dev.soulless.smp.listener;

import dev.soulless.smp.manager.SecondChanceManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityResurrectEvent;

public final class SecondChanceListener implements Listener {

    private final SecondChanceManager secondChance;

    public SecondChanceListener(SecondChanceManager secondChance) {
        this.secondChance = secondChance;
    }

    /** A lethal hit on the owner's final life is cancelled and the item takes wear. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) {
            return;
        }
        if (p.getHealth() - e.getFinalDamage() > 0.0) {
            return;
        }
        if (secondChance.tryActivate(p, e)) {
            e.setCancelled(true);
        }
    }

    /**
     * The 2nd Chance is a real Totem of Undying, so vanilla would burn it on any lethal hit.
     * If we did not handle the hit above, stop vanilla from consuming it.
     */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent e) {
        if (e.getEntity() instanceof Player p && secondChance.isSecondChanceUsedByVanilla(p)) {
            e.setCancelled(true);
        }
    }
}
