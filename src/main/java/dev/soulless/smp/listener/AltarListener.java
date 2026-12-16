package dev.soulless.smp.listener;

import dev.soulless.smp.manager.AnchorAltarManager;
import dev.soulless.smp.manager.GhostManager;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

public final class AltarListener implements Listener {

    private final JavaPlugin plugin;
    private final AnchorAltarManager altars;
    private final GhostManager ghosts;

    public AltarListener(JavaPlugin plugin, AnchorAltarManager altars, GhostManager ghosts) {
        this.plugin = plugin;
        this.altars = altars;
        this.ghosts = ghosts;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        if (!e.isNewChunk()) {
            return;
        }
        Chunk chunk = e.getChunk();
        // Build one tick later so we never edit blocks in the middle of chunk loading.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (chunk.isLoaded()) {
                altars.maybeGenerate(chunk);
            }
        });
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Block block = e.getClickedBlock();
        Player p = e.getPlayer();
        if (block == null || ghosts.isGhost(p) || !altars.isAltar(block)) {
            return;
        }
        e.setCancelled(true);
        altars.activate(p, block);
    }

    @EventHandler
    public void onBreak(BlockBreakEvent e) {
        if (altars.isAltar(e.getBlock())) {
            altars.forget(e.getBlock());
        }
    }
}
