package dev.soulless.smp.command;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.manager.Day1Manager;
import dev.soulless.smp.manager.GhostManager;
import dev.soulless.smp.manager.HeartManager;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** /soulless stats | revive | give | setlives | sethearts | endday1 */
public final class SoullessCommand implements CommandExecutor, TabCompleter {

    private static final String PERMISSION = "soulless.admin";
    private static final List<String> SUBS = List.of("stats", "revive", "give", "setlives", "sethearts", "endday1");
    private static final List<String> GIVE_ITEMS = List.of("soulheart", "goldenheart", "soul", "totem");

    private final Settings settings;
    private final DataManager data;
    private final HeartManager hearts;
    private final GhostManager ghosts;
    private final Day1Manager day1;
    private final ItemManager items;

    public SoullessCommand(Settings settings, DataManager data, HeartManager hearts, GhostManager ghosts,
                           Day1Manager day1, ItemManager items) {
        this.settings = settings;
        this.data = data;
        this.hearts = hearts;
        this.ghosts = ghosts;
        this.day1 = day1;
        this.items = items;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            sender.sendMessage(Text.msg("You do not have permission to do that.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 0) {
            usage(sender, label);
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "stats" -> stats(sender, args);
            case "revive" -> revive(sender, args);
            case "give" -> give(sender, args);
            case "setlives" -> setLives(sender, args);
            case "sethearts" -> setHearts(sender, args);
            case "endday1" -> endDay1(sender);
            default -> usage(sender, label);
        }
        return true;
    }

    private void usage(CommandSender s, String label) {
        s.sendMessage(Text.msg("Usage:", NamedTextColor.GRAY));
        s.sendMessage(Text.msg("/" + label + " stats [player]", NamedTextColor.GRAY));
        s.sendMessage(Text.msg("/" + label + " revive <player>", NamedTextColor.GRAY));
        s.sendMessage(Text.msg("/" + label + " give <player> <soulheart|goldenheart> [amount]", NamedTextColor.GRAY));
        s.sendMessage(Text.msg("/" + label + " give <player> <soul|totem> <boundPlayer>", NamedTextColor.GRAY));
        s.sendMessage(Text.msg("/" + label + " setlives <player> <lives>", NamedTextColor.GRAY));
        s.sendMessage(Text.msg("/" + label + " sethearts <player> <hearts> [force]", NamedTextColor.GRAY));
        s.sendMessage(Text.msg("/" + label + " endday1", NamedTextColor.GRAY));
    }

    // ------------------------------------------------------------------ subcommands

    private void stats(CommandSender s, String[] args) {
        PlayerData d;
        if (args.length >= 2) {
            d = data.findByName(args[1]);
        } else if (s instanceof Player p) {
            d = data.getOrCreate(p);
        } else {
            s.sendMessage(Text.msg("Console must specify a player.", NamedTextColor.RED));
            return;
        }
        if (d == null) {
            unknown(s, args.length >= 2 ? args[1] : "?");
            return;
        }
        s.sendMessage(Text.msg("--- " + d.getName() + " ---", NamedTextColor.AQUA));
        s.sendMessage(Text.msg("Hearts: " + d.getHearts() + "/" + settings.maxHearts()
                + " (floor " + (d.isFloorUnlocked() ? "unlocked at " + settings.floorHearts() : "locked") + ")",
                NamedTextColor.GRAY));
        s.sendMessage(Text.msg("Lives: " + d.getLives() + " + " + d.getGoldenLives() + " golden = "
                + d.totalLives(), NamedTextColor.GRAY));
        s.sendMessage(Text.msg("Ghost: " + (d.isGhost() ? "yes" : "no"), NamedTextColor.GRAY));
        s.sendMessage(Text.msg("Day 1 protection: " + (day1.isActive()
                ? "active, " + formatDuration(day1.remainingMillis()) + " left" : "over"), NamedTextColor.GRAY));
    }

    private void revive(CommandSender s, String[] args) {
        if (args.length < 2) {
            s.sendMessage(Text.msg("Usage: /soulless revive <player>", NamedTextColor.RED));
            return;
        }
        PlayerData d = data.findByName(args[1]);
        if (d == null) {
            unknown(s, args[1]);
            return;
        }
        if (!ghosts.revive(d, null)) {
            s.sendMessage(Text.msg(d.getName() + " is not a ghost.", NamedTextColor.RED));
            return;
        }
        s.sendMessage(Text.msg("Revived " + d.getName() + " with " + settings.reviveLives() + " lives.",
                NamedTextColor.GREEN));
    }

    private void give(CommandSender s, String[] args) {
        if (args.length < 3) {
            s.sendMessage(Text.msg("Usage: /soulless give <player> <soulheart|goldenheart|soul|totem> ...",
                    NamedTextColor.RED));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            s.sendMessage(Text.msg("Player must be online: " + args[1], NamedTextColor.RED));
            return;
        }
        String kind = args[2].toLowerCase(Locale.ROOT);
        ItemStack stack;
        switch (kind) {
            case "soulheart", "goldenheart" -> {
                Integer amount = args.length >= 4 ? parseInt(args[3], 1, 64) : Integer.valueOf(1);
                if (amount == null) {
                    s.sendMessage(Text.msg("Amount must be 1-64.", NamedTextColor.RED));
                    return;
                }
                stack = kind.equals("soulheart") ? items.soulHeart(amount) : items.goldenHeart(amount);
            }
            case "soul", "totem" -> {
                if (args.length < 4) {
                    s.sendMessage(Text.msg("Specify the bound player: /soulless give <player> " + kind + " <boundPlayer>",
                            NamedTextColor.RED));
                    return;
                }
                PlayerData bound = data.findByName(args[3]);
                if (bound == null) {
                    unknown(s, args[3]);
                    return;
                }
                stack = kind.equals("soul")
                        ? items.playerSoul(bound.getUuid(), bound.getName())
                        : items.revivalTotem(bound.getUuid(), bound.getName());
            }
            default -> {
                s.sendMessage(Text.msg("Unknown item. Use: " + String.join(", ", GIVE_ITEMS), NamedTextColor.RED));
                return;
            }
        }
        Map<Integer, ItemStack> leftover = target.getInventory().addItem(stack);
        for (ItemStack extra : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), extra);
        }
        s.sendMessage(Text.msg("Gave " + kind + " to " + target.getName() + ".", NamedTextColor.GREEN));
    }

    private void setLives(CommandSender s, String[] args) {
        if (args.length < 3) {
            s.sendMessage(Text.msg("Usage: /soulless setlives <player> <lives>", NamedTextColor.RED));
            return;
        }
        PlayerData d = data.findByName(args[1]);
        Integer lives = parseInt(args[2], 0, 1000);
        if (d == null) {
            unknown(s, args[1]);
            return;
        }
        if (lives == null) {
            s.sendMessage(Text.msg("Lives must be a number from 0 to 1000.", NamedTextColor.RED));
            return;
        }
        d.setLives(lives);
        // Keep ghost state consistent with the new total.
        if (d.totalLives() <= 0 && !d.isGhost()) {
            ghosts.makeGhost(d);
        } else if (d.totalLives() > 0 && d.isGhost()) {
            ghosts.revive(d, d.getLives(), null);
        }
        s.sendMessage(Text.msg(d.getName() + " now has " + d.getLives() + " lives ("
                + d.getGoldenLives() + " golden, total " + d.totalLives() + ").", NamedTextColor.GREEN));
    }

    private void setHearts(CommandSender s, String[] args) {
        if (args.length < 3) {
            s.sendMessage(Text.msg("Usage: /soulless sethearts <player> <hearts> [force]", NamedTextColor.RED));
            return;
        }
        PlayerData d = data.findByName(args[1]);
        Integer value = parseInt(args[2], 1, settings.maxHearts());
        if (d == null) {
            unknown(s, args[1]);
            return;
        }
        if (value == null) {
            s.sendMessage(Text.msg("Hearts must be 1-" + settings.maxHearts() + ".", NamedTextColor.RED));
            return;
        }
        boolean force = args.length >= 4 && args[3].equalsIgnoreCase("force");
        if (force) {
            d.setFloorUnlocked(false); // admin override: lets you go below the floor and relocks it
        }
        int stored = hearts.setHearts(d, value);
        Player online = Bukkit.getPlayer(d.getUuid());
        if (online != null && !online.isDead()) {
            hearts.apply(online, d);
        }
        String note = stored != value ? " (raised to the 12-heart floor; add 'force' to override)" : "";
        s.sendMessage(Text.msg(d.getName() + " now has " + stored + " hearts" + note + ".", NamedTextColor.GREEN));
    }

    private void endDay1(CommandSender s) {
        if (day1.endNow()) {
            Bukkit.broadcast(Text.msg("Day 1 protection has ended. Ghosts are now possible!", NamedTextColor.DARK_RED));
        } else {
            s.sendMessage(Text.msg("Day 1 protection is already over.", NamedTextColor.YELLOW));
        }
    }

    // ------------------------------------------------------------------ helpers

    private void unknown(CommandSender s, String name) {
        s.sendMessage(Text.msg("No stored data for player: " + name, NamedTextColor.RED));
    }

    private static Integer parseInt(String raw, int min, int max) {
        try {
            int v = Integer.parseInt(raw);
            return v >= min && v <= max ? v : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static String formatDuration(long millis) {
        Duration d = Duration.ofMillis(millis);
        return d.toHours() + "h " + d.toMinutesPart() + "m";
    }

    // ------------------------------------------------------------------ tab completion

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(SUBS, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 2 && !sub.equals("endday1")) {
            return filter(playerNames(), args[1]);
        }
        if (args.length == 3 && sub.equals("give")) {
            return filter(GIVE_ITEMS, args[2]);
        }
        if (args.length == 4 && sub.equals("give")) {
            String kind = args[2].toLowerCase(Locale.ROOT);
            if (kind.equals("soul") || kind.equals("totem")) {
                return filter(data.allNames(), args[3]);
            }
        }
        if (args.length == 4 && sub.equals("sethearts")) {
            return filter(List.of("force"), args[3]);
        }
        return List.of();
    }

    private List<String> playerNames() {
        List<String> names = new ArrayList<>(data.allNames());
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!names.contains(p.getName())) {
                names.add(p.getName());
            }
        }
        return names;
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) {
            if (o.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(o);
            }
        }
        return out;
    }
}
