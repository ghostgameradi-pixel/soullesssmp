package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import org.bukkit.entity.Player;

import java.net.InetSocketAddress;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Blocks kills that look like heart/life farming: same-IP alts, repeat pairs and kill spam. */
public final class AntiFarmManager {

    private final Settings settings;
    private final Map<UUID, Map<UUID, Long>> pairs = new HashMap<>();
    private final Map<UUID, Deque<Long>> kills = new HashMap<>();

    public AntiFarmManager(Settings settings) {
        this.settings = settings;
    }

    /** @return a reason the kill must not be rewarded, or null if it is fine */
    public String check(Player killer, Player victim) {
        long now = System.currentTimeMillis();

        if (settings.blockSameIp()) {
            String a = ip(killer);
            String b = ip(victim);
            if (a != null && a.equals(b)) {
                return "Kills between players on the same IP don't count.";
            }
        }

        long cooldown = settings.pairCooldownMinutes() * 60_000L;
        if (cooldown > 0L) {
            Map<UUID, Long> mine = pairs.get(killer.getUniqueId());
            Long last = mine == null ? null : mine.get(victim.getUniqueId());
            if (last != null && now - last < cooldown) {
                return "You already got a reward for killing " + victim.getName() + " recently.";
            }
        }

        int max = settings.maxKillsPerHour();
        if (max > 0) {
            Deque<Long> times = kills.get(killer.getUniqueId());
            if (times != null) {
                while (!times.isEmpty() && now - times.peekFirst() > 3_600_000L) {
                    times.pollFirst();
                }
                if (times.size() >= max) {
                    return "You've hit the hourly limit of rewarded kills.";
                }
            }
        }
        return null;
    }

    public void record(Player killer, Player victim) {
        long now = System.currentTimeMillis();
        pairs.computeIfAbsent(killer.getUniqueId(), k -> new HashMap<>()).put(victim.getUniqueId(), now);
        kills.computeIfAbsent(killer.getUniqueId(), k -> new ArrayDeque<>()).addLast(now);
    }

    private static String ip(Player p) {
        InetSocketAddress addr = p.getAddress();
        if (addr == null || addr.getAddress() == null) {
            return null;
        }
        return addr.getAddress().getHostAddress();
    }
}
