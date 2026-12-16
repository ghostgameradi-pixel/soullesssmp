package dev.soulless.smp.listener;

import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.manager.GhostManager;
import dev.soulless.smp.manager.HeartManager;
import dev.soulless.smp.manager.KillManager;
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

/** Join, PvP death and respawn handling. Deaths without a player killer change nothing. */
public final class PlayerListener implements Listener {

    private final JavaPlugin plugin;
    private final DataManager data;
    private final HeartManager hearts;
    private final GhostManager ghosts;
    private final KillManager kills;

    public PlayerListener(JavaPlugin plugin, DataManager data, HeartManager hearts, GhostManager ghosts,
                          KillManager kills) {
        this.plugin = plugin;
        this.data = data;
        this.hearts = hearts;
        this.ghosts = ghosts;
        this.kills = kills;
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
            return; // fall, lava, mobs, drowning, void...: hearts and lives stay unchanged
        }
        kills.handlePvpDeath(victim, killer);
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
