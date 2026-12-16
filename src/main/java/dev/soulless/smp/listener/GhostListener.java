package dev.soulless.smp.listener;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.manager.GhostManager;
import dev.soulless.smp.util.Text;
import io.papermc.paper.chat.ChatRenderer;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAttemptPickupItemEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

import java.util.Locale;

/** Enforces every ghost restriction that cannot be expressed through player flags alone. */
public final class GhostListener implements Listener {

    private final GhostManager ghosts;
    private final Settings settings;

    public GhostListener(GhostManager ghosts, Settings settings) {
        this.ghosts = ghosts;
        this.settings = settings;
    }

    private boolean ghost(Player p) {
        return ghosts.isGhost(p);
    }

    // ---- chat: ghosts only talk with ghosts

    @EventHandler(priority = EventPriority.HIGH)
    public void onChat(AsyncChatEvent e) {
        Player sender = e.getPlayer();
        boolean senderGhost = ghost(sender);
        boolean hearLiving = settings.ghostHearLiving();
        e.viewers().removeIf(audience -> {
            if (!(audience instanceof Player viewer) || viewer.equals(sender)) {
                return false;
            }
            boolean viewerGhost = ghost(viewer);
            if (senderGhost) {
                return !viewerGhost;
            }
            return viewerGhost && !hearLiving;
        });
        if (senderGhost) {
            e.renderer(ChatRenderer.viewerUnaware((source, name, message) ->
                    Component.text("[Ghost] ", NamedTextColor.GRAY)
                            .append(name)
                            .append(Component.text(": ", NamedTextColor.GRAY))
                            .append(message.color(NamedTextColor.GRAY))));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (!ghost(e.getPlayer())) {
            return;
        }
        String message = e.getMessage();
        if (message.length() < 2) {
            return;
        }
        String cmd = message.substring(1).split(" ", 2)[0].toLowerCase(Locale.ROOT);
        int colon = cmd.indexOf(':');
        if (colon >= 0) {
            cmd = cmd.substring(colon + 1);
        }
        if (settings.blockedCommands().contains(cmd)) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(Text.msg("Ghosts can only chat with other ghosts. Use normal chat.",
                    NamedTextColor.GRAY));
        }
    }

    // ---- world interaction

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true); // also covers PHYSICAL (pressure plates, tripwire, farmland)
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    // ---- items / inventories

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttemptPickup(PlayerAttemptPickupItemEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && ghost(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwapHands(PlayerSwapHandItemsEvent e) {
        if (ghost(e.getPlayer())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventoryClick(InventoryClickEvent e) {
        if (e.getWhoClicked() instanceof Player p && ghost(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventoryDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p && ghost(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInventoryOpen(InventoryOpenEvent e) {
        if (e.getPlayer() instanceof Player p && ghost(p)) {
            e.setCancelled(true);
        }
    }

    // ---- combat / survival

    @EventHandler(priority = EventPriority.LOWEST)
    public void onAttack(EntityDamageByEntityEvent e) {
        Player source = null;
        if (e.getDamager() instanceof Player direct) {
            source = direct;
        } else if (e.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            source = shooter;
        }
        if (source != null && ghost(source)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !ghost(p)) {
            return;
        }
        e.setCancelled(true);
        if (e.getCause() == EntityDamageEvent.DamageCause.VOID) {
            p.teleport(p.getWorld().getSpawnLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onTarget(EntityTargetEvent e) {
        if (e.getTarget() instanceof Player p && ghost(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onHunger(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && ghost(p)) {
            e.setCancelled(true);
        }
    }
}
