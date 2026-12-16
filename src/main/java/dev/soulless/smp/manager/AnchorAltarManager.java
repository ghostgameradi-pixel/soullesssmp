package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Chunk;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Anchor Altar: a rare overworld structure (Respawn Anchor on a blackstone platform ringed by
 * crying obsidian). Each altar works once and has a small chance to give the opener a bound 2nd Chance.
 */
public final class AnchorAltarManager {

    private final Settings settings;
    private final DataManager data;
    private final ItemManager items;

    public AnchorAltarManager(Settings settings, DataManager data, ItemManager items) {
        this.settings = settings;
        this.data = data;
        this.items = items;
    }

    private static String key(Block b) {
        return b.getWorld().getName() + ";" + b.getX() + ";" + b.getY() + ";" + b.getZ();
    }

    public boolean isAltar(Block b) {
        return b.getType() == Material.RESPAWN_ANCHOR && data.hasAltar(key(b));
    }

    public void forget(Block b) {
        data.removeAltar(key(b));
    }

    /** Called (a tick after) a brand-new chunk loads; rolls the dice and may build an altar. */
    public void maybeGenerate(Chunk chunk) {
        if (!settings.altarEnabled()) {
            return;
        }
        World world = chunk.getWorld();
        if (world.getEnvironment() != World.Environment.NORMAL) {
            return;
        }
        if (ThreadLocalRandom.current().nextDouble() >= settings.altarChance()) {
            return;
        }
        int x = chunk.getX() * 16 + 8;
        int z = chunk.getZ() * 16 + 8;
        int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (!world.getBlockAt(x, y, z).getType().isSolid()) {
            return; // water, lava or plants on top: skip this chunk
        }
        build(world, x, y, z);
    }

    /** Builds an altar near the player (admin testing). @return false if there was no room */
    public boolean spawnNear(Player p) {
        World world = p.getWorld();
        int x = p.getLocation().getBlockX() + 4;
        int z = p.getLocation().getBlockZ();
        int y = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        return build(world, x, y, z);
    }

    private boolean build(World w, int cx, int groundY, int cz) {
        if (groundY + 4 >= w.getMaxHeight() || groundY <= w.getMinHeight()) {
            return false;
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                w.getBlockAt(cx + dx, groundY, cz + dz).setType(Material.POLISHED_BLACKSTONE_BRICKS, false);
                for (int dy = 1; dy <= 3; dy++) {
                    w.getBlockAt(cx + dx, groundY + dy, cz + dz).setType(Material.AIR, false);
                }
            }
        }
        int[][] corners = {{-2, -2}, {-2, 2}, {2, -2}, {2, 2}};
        for (int[] c : corners) {
            w.getBlockAt(cx + c[0], groundY + 1, cz + c[1]).setType(Material.CRYING_OBSIDIAN, false);
            w.getBlockAt(cx + c[0], groundY + 2, cz + c[1]).setType(Material.CRYING_OBSIDIAN, false);
        }
        Block anchor = w.getBlockAt(cx, groundY + 1, cz);
        anchor.setType(Material.RESPAWN_ANCHOR, false);
        data.addAltar(key(anchor));
        return true;
    }

    /** The player prays at an altar: it is used up and may give a bound 2nd Chance. */
    public void activate(Player p, Block anchor) {
        data.removeAltar(key(anchor));
        Location loc = anchor.getLocation().add(0.5, 1.0, 0.5);
        anchor.getWorld().strikeLightningEffect(loc);
        anchor.setType(Material.CRYING_OBSIDIAN, false);

        if (ThreadLocalRandom.current().nextDouble() < settings.secondChanceChance()) {
            ItemStack reward = items.secondChance(p.getUniqueId(), p.getName());
            Map<Integer, ItemStack> leftover = p.getInventory().addItem(reward);
            for (ItemStack extra : leftover.values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), extra);
            }
            p.sendMessage(Text.msg("The altar answers you. You received a 2nd Chance, bound to you.",
                    NamedTextColor.GOLD));
        } else {
            p.sendMessage(Text.msg("The altar's power fades. Nothing answers you.", NamedTextColor.GRAY));
        }
    }
}
