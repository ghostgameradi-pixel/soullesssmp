package dev.soulless.smp.listener;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.manager.GhostManager;
import dev.soulless.smp.manager.HeartManager;
import dev.soulless.smp.manager.LifeManager;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Join, PvP death (lifesteal / lives / ghosting) and respawn handling. */
public final class PlayerListener implements Listener {

    private final JavaPlugin plugin;
    private final Settings settings;
    private final DataManager data;
    private final HeartManager hearts;
    private final LifeManager lives;
    private final GhostManager ghosts;
    private final ItemManager items;

    public PlayerListener(JavaPlugin plugin, Settings settings, DataManager data, HeartManager hearts,
                          LifeManager lives, GhostManager ghosts, ItemManager items) {
        this.plugin = plugin;
        this.settings = settings;
        this.data = data;
        this.hearts = hearts;
        this.lives = lives;
        this.ghosts = ghosts;
        this.items = items;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        boolean first = !data.has(p.getUniqueId());
        PlayerData d = data.getOrCreate(p);
        hearts.apply(p, d);
        if (first) {
            hearts.fillHealth(p);
            p.sendMessage(Text.msg("You start with " + d.getHearts() + " hearts and " + d.getLives() + " lives.",
                    NamedTextColor.GRAY));
        }
        ghosts.handleJoin(p);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Player killer = victim.getKiller();
        if (killer == null || killer.equals(victim)) {
            return; // natural / self-inflicted death: hearts and lives stay unchanged
        }

        PlayerData vd = data.getOrCreate(victim);
        PlayerData kd = data.getOrCreate(killer);
        if (vd.isGhost()) {
            return;
        }

        // Lifesteal: victim loses hearts (respecting the floor), killer gains up to the cap.
        int victimBefore = vd.getHearts();
        hearts.setHearts(vd, victimBefore - settings.heartsPerKill());
        int killerBefore = kd.getHearts();
        hearts.setHearts(kd, killerBefore + settings.heartsPerKill());
        int gained = kd.getHearts() - killerBefore;
        hearts.apply(killer, kd);
        hearts.heal(killer, gained * 2.0);
        killer.sendMessage(Text.msg(gained > 0
                ? "You stole " + gained + " heart(s) from " + victim.getName() + "."
                : "You are already at the heart cap.", NamedTextColor.RED));

        // Lives
        LifeManager.DeathOutcome outcome = lives.onPvpDeath(vd);
        switch (outcome) {
            case LIFE_LOST -> victim.sendMessage(Text.msg("You lost a life. Lives left: " + vd.totalLives()
                    + " (" + vd.getGoldenLives() + " golden).", NamedTextColor.RED));
            case DAY1_PROTECTED -> victim.sendMessage(Text.msg(
                    "Day 1 protection kept you at 1 life. You cannot become a ghost yet.", NamedTextColor.YELLOW));
            case GHOSTED -> {
                vd.setGhost(true);
                items.dropSoul(victim.getLocation(), victim.getUniqueId(), victim.getName());
                victim.sendMessage(Text.msg("You have no lives left. You are now a ghost.", NamedTextColor.DARK_RED));
                Bukkit.broadcast(Text.msg(victim.getName() + " has become a ghost.", NamedTextColor.DARK_AQUA));
            }
        }
        // Max-health changes for the victim are applied on respawn.
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) {
                return;
            }
            PlayerData d = data.getOrCreate(p);
            hearts.apply(p, d);
            hearts.fillHealth(p);
            if (d.isGhost()) {
                ghosts.apply(p);
            }
        });
    }
}
