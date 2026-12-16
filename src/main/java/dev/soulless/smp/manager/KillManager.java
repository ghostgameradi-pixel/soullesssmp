package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** Resolves a player-vs-player kill: hearts, lives, overflow drops, anti-farm and ghosting. */
public final class KillManager {

    private final Settings settings;
    private final DataManager data;
    private final SeasonManager season;
    private final HeartManager hearts;
    private final LifeManager lives;
    private final AntiFarmManager antiFarm;
    private final ItemManager items;

    public KillManager(Settings settings, DataManager data, SeasonManager season, HeartManager hearts,
                       LifeManager lives, AntiFarmManager antiFarm, ItemManager items) {
        this.settings = settings;
        this.data = data;
        this.season = season;
        this.hearts = hearts;
        this.lives = lives;
        this.antiFarm = antiFarm;
        this.items = items;
    }

    public void handlePvpDeath(Player victim, Player killer) {
        PlayerData vd = data.getOrCreate(victim);
        PlayerData kd = data.getOrCreate(killer);
        if (vd.isGhost() || kd.isGhost()) {
            return;
        }

        boolean enforce = season.isEnforcementActive();
        boolean heartsActive = enforce || settings.heartsBeforeActivation();
        if (!heartsActive) {
            killer.sendMessage(Text.msg("Kills don't count yet. Full enforcement starts in "
                    + SeasonManager.format(season.activationRemainingMillis()) + ".", NamedTextColor.GRAY));
            return;
        }

        String blocked = antiFarm.check(killer, victim);
        if (blocked != null) {
            killer.sendMessage(Text.msg(blocked + " Nothing was transferred.", NamedTextColor.YELLOW));
            victim.sendMessage(Text.msg("That kill didn't count, so you lost nothing.", NamedTextColor.YELLOW));
            return;
        }

        // Hearts: victim loses down to the floor; anyone at or below the floor loses (and drops) nothing.
        int lost = hearts.lose(vd, settings.heartsPerKill());

        // Lives: only once full enforcement is active.
        boolean regularTaken = false;
        LifeManager.Outcome outcome = null;
        if (enforce) {
            LifeManager.LifeLoss loss = lives.loseLife(vd);
            regularTaken = loss.regularTaken();
            outcome = loss.outcome();
        }
        boolean stealLife = enforce && regularTaken && outcome != LifeManager.Outcome.DAY1_PROTECTED
                && settings.stealLifeOnKill();

        // Overflow: can the killer absorb the loot?
        boolean heartFull = kd.getHearts() >= settings.maxHearts();
        boolean lifeFull = kd.getLives() >= settings.maxRegularLives();
        boolean dropHearts = false;
        boolean dropLife = false;
        if (enforce) {
            if (settings.overflowRequireBoth()) {
                dropHearts = heartFull && lifeFull;
                dropLife = dropHearts;
            } else {
                dropHearts = heartFull;
                dropLife = lifeFull;
            }
        }

        int heartsGained = 0;
        if (lost > 0 && !dropHearts) {
            heartsGained = hearts.gain(kd, settings.heartsPerKill());
        }
        boolean lifeGained = false;
        if (stealLife && !dropLife && kd.getLives() < settings.maxRegularLives()) {
            kd.setLives(kd.getLives() + 1);
            lifeGained = true;
        }

        Location where = victim.getLocation();
        int heartItems = dropHearts ? lost / settings.heartItemGain() : 0;
        if (heartItems > 0) {
            items.dropTradable(where, items.heart(heartItems));
        }
        boolean lifeItem = dropLife && stealLife;
        if (lifeItem) {
            items.dropTradable(where, items.life(1));
        }

        hearts.apply(killer, kd);
        hearts.heal(killer, heartsGained * 2.0);
        antiFarm.record(killer, victim);

        // Messages
        StringBuilder gain = new StringBuilder();
        if (heartsGained > 0) {
            gain.append("+").append(heartsGained).append(" hearts ");
        }
        if (lifeGained) {
            gain.append("+1 life ");
        }
        if (heartItems > 0 || lifeItem) {
            gain.append("(you're maxed out, so ").append(victim.getName()).append(" dropped it as items) ");
        }
        killer.sendMessage(Text.msg(gain.isEmpty()
                ? "You killed " + victim.getName() + "."
                : "You killed " + victim.getName() + ": " + gain.toString().trim(), NamedTextColor.RED));

        if (lost > 0) {
            victim.sendMessage(Text.msg("You lost " + lost + " heart(s).", NamedTextColor.RED));
        }
        if (outcome != null) {
            switch (outcome) {
                case LIFE_LOST -> victim.sendMessage(Text.msg("You lost a life. Lives left: " + vd.totalLives()
                        + " (" + vd.getGoldenLives() + " golden).", NamedTextColor.RED));
                case DAY1_PROTECTED -> victim.sendMessage(Text.msg(
                        "Day 1 protection kept you at 1 life. You can't become a ghost yet.", NamedTextColor.YELLOW));
                case GHOSTED -> {
                    vd.setGhost(true);
                    items.dropSoul(where, victim.getUniqueId(), victim.getName());
                    victim.sendMessage(Text.msg("You have no lives left. You are now a ghost.", NamedTextColor.DARK_RED));
                    Bukkit.broadcast(Text.msg(victim.getName() + " has become a ghost.", NamedTextColor.DARK_AQUA));
                }
            }
        }
        // The victim's max-health change is applied on respawn.
    }
}
