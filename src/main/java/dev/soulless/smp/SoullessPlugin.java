package dev.soulless.smp;

import dev.soulless.smp.command.SoullessCommand;
import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.listener.GhostListener;
import dev.soulless.smp.listener.ItemListener;
import dev.soulless.smp.listener.PlayerListener;
import dev.soulless.smp.manager.Day1Manager;
import dev.soulless.smp.manager.GhostManager;
import dev.soulless.smp.manager.HeartManager;
import dev.soulless.smp.manager.LifeManager;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class SoullessPlugin extends JavaPlugin {

    private DataManager dataManager;
    private GhostManager ghostManager;
    private ItemManager itemManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Settings settings = Settings.load(getConfig());

        dataManager = new DataManager(this, settings);
        dataManager.load();

        Day1Manager day1 = new Day1Manager(dataManager, settings);
        HeartManager hearts = new HeartManager(settings);
        LifeManager lives = new LifeManager(day1);
        ghostManager = new GhostManager(this, dataManager, hearts, settings);
        itemManager = new ItemManager(this, settings);
        itemManager.registerRecipes();

        Bukkit.getPluginManager().registerEvents(
                new PlayerListener(this, settings, dataManager, hearts, lives, ghostManager, itemManager), this);
        Bukkit.getPluginManager().registerEvents(
                new ItemListener(settings, dataManager, hearts, ghostManager, itemManager), this);
        Bukkit.getPluginManager().registerEvents(new GhostListener(ghostManager), this);

        PluginCommand command = getCommand("soulless");
        if (command != null) {
            SoullessCommand handler = new SoullessCommand(settings, dataManager, hearts, ghostManager, day1, itemManager);
            command.setExecutor(handler);
            command.setTabCompleter(handler);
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
        if (itemManager != null) {
            itemManager.unregisterRecipes();
        }
        if (dataManager != null) {
            dataManager.save(false);
        }
    }
}
