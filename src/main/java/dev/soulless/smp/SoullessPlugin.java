package dev.soulless.smp;

import dev.soulless.smp.command.GhostTeleportCommand;
import dev.soulless.smp.command.SoullessCommand;
import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.listener.AltarListener;
import dev.soulless.smp.listener.GhostListener;
import dev.soulless.smp.listener.ItemListener;
import dev.soulless.smp.listener.PlayerListener;
import dev.soulless.smp.listener.PvpGraceListener;
import dev.soulless.smp.listener.SecondChanceListener;
import dev.soulless.smp.manager.AnchorAltarManager;
import dev.soulless.smp.manager.AntiFarmManager;
import dev.soulless.smp.manager.GhostManager;
import dev.soulless.smp.manager.HeartManager;
import dev.soulless.smp.manager.KillManager;
import dev.soulless.smp.manager.LifeManager;
import dev.soulless.smp.manager.RecipeManager;
import dev.soulless.smp.manager.RevivalManager;
import dev.soulless.smp.manager.SecondChanceManager;
import dev.soulless.smp.manager.SeasonManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public final class SoullessPlugin extends JavaPlugin {

    private DataManager dataManager;
    private GhostManager ghostManager;
    private RecipeManager recipeManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Settings settings = new Settings(getConfig());

        dataManager = new DataManager(this, settings);
        dataManager.load();

        SeasonManager season = new SeasonManager(dataManager, settings);
        HeartManager hearts = new HeartManager(settings);
        LifeManager lives = new LifeManager(season);
        AntiFarmManager antiFarm = new AntiFarmManager(settings);
        ItemManager items = new ItemManager(this, settings);
        ghostManager = new GhostManager(this, dataManager, hearts, settings);
        KillManager kills = new KillManager(settings, dataManager, season, hearts, lives, antiFarm, items);
        RevivalManager revival = new RevivalManager(settings, dataManager, hearts, ghostManager, items);
        SecondChanceManager secondChance = new SecondChanceManager(settings, dataManager, season, items);
        AnchorAltarManager altars = new AnchorAltarManager(settings, dataManager, items);
        recipeManager = new RecipeManager(this, items);

        List<String> problems = recipeManager.reload();
        for (String problem : problems) {
            getLogger().warning("Recipe problem - " + problem);
        }

        PluginManager pm = Bukkit.getPluginManager();
        pm.registerEvents(new PlayerListener(this, dataManager, hearts, ghostManager, kills), this);
        pm.registerEvents(new PvpGraceListener(season), this);
        pm.registerEvents(new ItemListener(settings, dataManager, hearts, ghostManager, items, recipeManager, revival), this);
        pm.registerEvents(new GhostListener(ghostManager, settings), this);
        pm.registerEvents(new SecondChanceListener(secondChance), this);
        pm.registerEvents(new AltarListener(this, altars, ghostManager), this);

        PluginCommand admin = getCommand("soulless");
        if (admin != null) {
            SoullessCommand handler = new SoullessCommand(this, settings, dataManager, hearts, ghostManager, season,
                    items, recipeManager, altars);
            admin.setExecutor(handler);
            admin.setTabCompleter(handler);
        }
        PluginCommand ghostTp = getCommand("ghosttp");
        if (ghostTp != null) {
            GhostTeleportCommand handler = new GhostTeleportCommand(settings, ghostManager);
            ghostTp.setExecutor(handler);
            ghostTp.setTabCompleter(handler);
        }

        ghostManager.start();
        Bukkit.getScheduler().runTaskTimer(this, () -> dataManager.saveIfDirty(true), 20L * 30, 20L * 30);

        // Handle players already online (e.g. after /reload).
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerData d = dataManager.getOrCreate(p);
            hearts.apply(p, d);
            ghostManager.handleJoin(p);
        }
    }

    @Override
    public void onDisable() {
        if (ghostManager != null) {
            ghostManager.stop();
        }
        if (recipeManager != null) {
            recipeManager.unregister();
        }
        if (dataManager != null) {
            dataManager.save(false);
        }
    }
}
