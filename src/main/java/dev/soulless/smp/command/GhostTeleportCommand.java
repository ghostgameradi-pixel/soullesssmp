package dev.soulless.smp.command;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.manager.GhostManager;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** /ghosttp [player] - ghosts can teleport to players within range (default 50 blocks). */
public final class GhostTeleportCommand implements CommandExecutor, TabCompleter {

    private final Settings settings;
    private final GhostManager ghosts;
    private final Map<UUID, Long> lastUse = new HashMap<>();

    public GhostTeleportCommand(Settings settings, GhostManager ghosts) {
        this.settings = settings;
        this.ghosts = ghosts;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(Text.msg("Only players can use this.", NamedTextColor.RED));
            return true;
        }
        if (!ghosts.isGhost(p)) {
            p.sendMessage(Text.msg("Only ghosts can use this.", NamedTextColor.RED));
            return true;
        }
        int range = settings.ghostTpRange();
        if (args.length == 0) {
            List<String> near = nearby(p);
            p.sendMessage(Text.msg(near.isEmpty()
                    ? "Nobody is within " + range + " blocks of you."
                    : "Within " + range + " blocks: " + String.join(", ", near)
                            + ". Use /" + label + " <player>.", NamedTextColor.GRAY));
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null || target.equals(p)) {
            p.sendMessage(Text.msg("That player isn't online.", NamedTextColor.RED));
            return true;
        }
        if (!target.getWorld().equals(p.getWorld())
                || target.getLocation().distance(p.getLocation()) > range) {
            p.sendMessage(Text.msg(target.getName() + " is further than " + range + " blocks away.",
                    NamedTextColor.RED));
            return true;
        }

        long now = System.currentTimeMillis();
        long cooldown = settings.ghostTpCooldownSeconds() * 1000L;
        Long last = lastUse.get(p.getUniqueId());
        if (last != null && now - last < cooldown) {
            long left = (cooldown - (now - last) + 999L) / 1000L;
            p.sendMessage(Text.msg("Wait " + left + "s before teleporting again.", NamedTextColor.YELLOW));
            return true;
        }

        lastUse.put(p.getUniqueId(), now);
        p.teleport(target.getLocation());
        p.sendMessage(Text.msg("You drift to " + target.getName() + ".", NamedTextColor.AQUA));
        return true;
    }

    private List<String> nearby(Player p) {
        int range = settings.ghostTpRange();
        List<String> names = new ArrayList<>();
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (!other.equals(p) && other.getWorld().equals(p.getWorld())
                    && other.getLocation().distance(p.getLocation()) <= range) {
                names.add(other.getName());
            }
        }
        return names;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!(sender instanceof Player p) || !ghosts.isGhost(p) || args.length != 1) {
            return List.of();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String name : nearby(p)) {
            if (name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                out.add(name);
            }
        }
        return out;
    }
}
