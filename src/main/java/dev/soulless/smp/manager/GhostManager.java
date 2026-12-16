package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.UUID;

/**
 * Ghost state. Ghosts stay in Adventure mode with flight (never Spectator), so they
 * cannot phase through solid blocks.
 */
public final class GhostManager {

    private final JavaPlugin plugin;
    private final DataManager data;
    private final HeartManager hearts;
    private final Settings settings;
    private BukkitTask task;

    public GhostManager(JavaPlugin plugin, DataManager data, HeartManager hearts, Settings settings) {
        this.plugin = plugin;
        this.data = data;
        this.hearts = hearts;
        this.settings = settings;
    }

    public boolean isGhost(Player player) {
        return isGhost(player.getUniqueId());
    }

    public boolean isGhost(UUID id) {
        PlayerData d = data.get(id);
        return d != null && d.isGhost();
    }

    // ------------------------------------------------------------------ lifecycle

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, settings.particleInterval());
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void tick() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isDead() || !isGhost(p)) {
                continue;
            }
            if (p.getGameMode() == GameMode.SURVIVAL) {
                p.setGameMode(GameMode.ADVENTURE);
            }
            if (!p.getAllowFlight()) {
                p.setAllowFlight(true);
            }
            World world = p.getWorld();
            Location loc = p.getLocation().add(0.0, 1.0, 0.0);
            world.spawnParticle(Particle.SOUL, loc, 3, 0.3, 0.5, 0.3, 0.02);
            world.spawnParticle(Particle.SOUL_FIRE_FLAME, loc, 2, 0.3, 0.5, 0.3, 0.01);
        }
    }

    // ------------------------------------------------------------------ state changes

    /** Marks the player as a ghost; applies it immediately if they are online and alive. */
    public void makeGhost(PlayerData d) {
        d.setGhost(true);
        d.setRestorePending(false);
        Player p = Bukkit.getPlayer(d.getUuid());
        if (p != null && !p.isDead()) {
            apply(p);
        }
    }

    /** Applies all ghost restrictions to an online player (idempotent). */
    public void apply(Player p) {
        p.setGameMode(GameMode.ADVENTURE);
        p.setAllowFlight(true);
        p.setFlying(true);
        p.setInvulnerable(true);
        p.setCollidable(false);
        p.setInvisible(true);
        p.setFireTicks(0);
        p.setFoodLevel(20);
        hearts.fillHealth(p);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(p)) {
                other.hidePlayer(plugin, p);
            }
        }
    }

    /**
     * Revives a ghost with the given number of normal lives.
     *
     * @param at optional location to teleport an online player to
     * @return false if the player was not a ghost
     */
    public boolean revive(PlayerData d, int lives, Location at) {
        if (!d.isGhost()) {
            return false;
        }
        d.setGhost(false);
        d.setLives(lives);
        Player p = Bukkit.getPlayer(d.getUuid());
        if (p != null) {
            d.setRestorePending(false);
            restore(p);
            if (at != null) {
                p.teleport(at);
            }
        } else {
            d.setRestorePending(true); // finished on next join
        }
        return true;
    }

    public boolean revive(PlayerData d, Location at) {
        return revive(d, settings.reviveLives(), at);
    }

    /** Returns an online player to normal survival state and makes them visible again. */
    public void restore(Player p) {
        p.setInvulnerable(false);
        p.setCollidable(true);
        p.setInvisible(false);
        p.setFlying(false);
        p.setAllowFlight(false);
        p.setGameMode(GameMode.SURVIVAL);
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(p)) {
                other.showPlayer(plugin, p);
            }
        }
        PlayerData d = data.getOrCreate(p);
        hearts.apply(p, d);
        hearts.fillHealth(p);
        p.setFoodLevel(20);
    }

    /** Called when a player joins: hides existing ghosts from them and restores/applies their own state. */
    public void handleJoin(Player joiner) {
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(joiner) && isGhost(other)) {
                joiner.hidePlayer(plugin, other);
            }
        }
        PlayerData d = data.getOrCreate(joiner);
        if (d.isGhost()) {
            apply(joiner);
        } else if (d.isRestorePending()) {
            d.setRestorePending(false);
            restore(joiner);
        }
    }
}
