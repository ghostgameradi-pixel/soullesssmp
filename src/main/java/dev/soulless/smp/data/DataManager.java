package dev.soulless.smp.data;

import dev.soulless.smp.config.Settings;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

/** Loads and saves data.yml (player data keyed by UUID plus season/Day 1 state). */
public final class DataManager {

    private final JavaPlugin plugin;
    private final Settings settings;
    private final Path file;
    private final Map<UUID, PlayerData> players = new HashMap<>();
    private final Object ioLock = new Object();

    private long seasonStart;
    private boolean day1Ended;
    private boolean dirty;
    private boolean loading;
    private long saveSeq;     // main thread only
    private long writtenSeq;  // guarded by ioLock

    public DataManager(JavaPlugin plugin, Settings settings) {
        this.plugin = plugin;
        this.settings = settings;
        this.file = plugin.getDataFolder().toPath().resolve("data.yml");
    }

    // ------------------------------------------------------------------ load / save

    public void load() {
        loading = true;
        try {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
            seasonStart = yaml.getLong("season.start-millis", 0L);
            day1Ended = yaml.getBoolean("season.day1-ended", false);

            ConfigurationSection root = yaml.getConfigurationSection("players");
            if (root != null) {
                for (String key : root.getKeys(false)) {
                    UUID id;
                    try {
                        id = UUID.fromString(key);
                    } catch (IllegalArgumentException ex) {
                        plugin.getLogger().warning("Skipping invalid UUID in data.yml: " + key);
                        continue;
                    }
                    ConfigurationSection s = root.getConfigurationSection(key);
                    if (s == null) {
                        continue;
                    }
                    PlayerData d = new PlayerData(id, s.getString("name", "unknown"), this::markDirty);
                    d.setHearts(Math.clamp(s.getInt("hearts", settings.startHeartsMin()), 1, settings.maxHearts()));
                    d.setLives(s.getInt("lives", settings.startLives()));
                    d.setGoldenLives(s.getInt("golden-lives", 0));
                    d.setFloorUnlocked(s.getBoolean("floor-unlocked", false));
                    d.setGhost(s.getBoolean("ghost", false));
                    d.setRestorePending(s.getBoolean("restore-pending", false));
                    players.put(id, d);
                }
            }
        } finally {
            loading = false;
        }

        if (seasonStart <= 0L) {
            seasonStart = System.currentTimeMillis();
            dirty = true;
            save(false);
        }
    }

    public void saveIfDirty(boolean async) {
        if (dirty) {
            save(async);
        }
    }

    public void save(boolean async) {
        String content = serialize();
        long seq = ++saveSeq;
        dirty = false;
        if (async) {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> write(seq, content));
        } else {
            write(seq, content);
        }
    }

    private String serialize() {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("season.start-millis", seasonStart);
        yaml.set("season.day1-ended", day1Ended);
        for (PlayerData d : players.values()) {
            String base = "players." + d.getUuid() + ".";
            yaml.set(base + "name", d.getName());
            yaml.set(base + "hearts", d.getHearts());
            yaml.set(base + "lives", d.getLives());
            yaml.set(base + "golden-lives", d.getGoldenLives());
            yaml.set(base + "floor-unlocked", d.isFloorUnlocked());
            yaml.set(base + "ghost", d.isGhost());
            yaml.set(base + "restore-pending", d.isRestorePending());
        }
        return yaml.saveToString();
    }

    private void write(long seq, String content) {
        synchronized (ioLock) {
            if (seq < writtenSeq) {
                return; // a newer snapshot has already been written
            }
            try {
                Files.createDirectories(file.getParent());
                Path tmp = file.resolveSibling("data.yml.tmp");
                Files.writeString(tmp, content, StandardCharsets.UTF_8);
                try {
                    Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ex) {
                    Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                }
                writtenSeq = seq;
            } catch (IOException ex) {
                plugin.getLogger().log(Level.SEVERE, "Could not save data.yml", ex);
            }
        }
    }

    private void markDirty() {
        if (!loading) {
            dirty = true;
        }
    }

    // ------------------------------------------------------------------ players

    public PlayerData get(UUID id) {
        return players.get(id);
    }

    public boolean has(UUID id) {
        return players.containsKey(id);
    }

    /** Returns the player's data, creating it (random 10-15 hearts, 3 lives) on first sight. */
    public PlayerData getOrCreate(Player player) {
        PlayerData d = players.get(player.getUniqueId());
        if (d == null) {
            int hearts = ThreadLocalRandom.current().nextInt(settings.startHeartsMin(), settings.startHeartsMax() + 1);
            d = new PlayerData(player.getUniqueId(), player.getName(), this::markDirty);
            d.setHearts(hearts);
            d.setLives(settings.startLives());
            if (hearts >= settings.floorUnlockAt()) {
                d.setFloorUnlocked(true);
            }
            players.put(player.getUniqueId(), d);
            markDirty();
        } else {
            d.setName(player.getName());
        }
        return d;
    }

    public PlayerData findByName(String name) {
        for (PlayerData d : players.values()) {
            if (d.getName().equalsIgnoreCase(name)) {
                return d;
            }
        }
        return null;
    }

    public List<String> allNames() {
        List<String> names = new ArrayList<>(players.size());
        for (PlayerData d : players.values()) {
            names.add(d.getName());
        }
        return names;
    }

    // ------------------------------------------------------------------ season / day 1

    public long getSeasonStart() {
        return seasonStart;
    }

    public boolean isDay1Ended() {
        return day1Ended;
    }

    public void setDay1Ended(boolean ended) {
        if (this.day1Ended != ended) {
            this.day1Ended = ended;
            markDirty();
        }
    }
}
