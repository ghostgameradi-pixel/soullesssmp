package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.UUID;

/**
 * Normal Soul Revival ritual: hold a Player Soul with a Totem of Undying and gold blocks in your
 * inventory. A plain right-click previews the offering; sneak + right-click performs it.
 * More gold blocks (up to a cap) means more hearts for the revived player.
 */
public final class RevivalManager {

    private final Settings settings;
    private final DataManager data;
    private final HeartManager hearts;
    private final GhostManager ghosts;
    private final ItemManager items;

    public RevivalManager(Settings settings, DataManager data, HeartManager hearts, GhostManager ghosts,
                          ItemManager items) {
        this.settings = settings;
        this.data = data;
        this.hearts = hearts;
        this.ghosts = ghosts;
        this.items = items;
    }

    public void attempt(Player p, EquipmentSlot hand, ItemStack soul) {
        UUID target = items.boundUuid(soul);
        PlayerData td = target == null ? null : data.get(target);
        if (td == null || !td.isGhost()) {
            p.sendMessage(Text.msg((td == null ? "This soul" : td.getName())
                    + " isn't a ghost, so the ritual does nothing.", NamedTextColor.RED));
            return;
        }

        PlayerInventory inv = p.getInventory();
        int required = settings.revivalRequiredBlocks();
        int blocks = count(inv, Material.GOLD_BLOCK);
        boolean hasTotem = count(inv, Material.TOTEM_OF_UNDYING) > 0;
        if (!hasTotem || blocks < required) {
            p.sendMessage(Text.msg("To revive " + td.getName() + " you need this soul, a Totem of Undying and at least "
                    + required + " Gold Blocks in your inventory (you have " + blocks + ").", NamedTextColor.RED));
            return;
        }

        int offering = Math.min(blocks, settings.revivalMaxOffering());
        int extra = (offering - required) / settings.revivalBlocksPerHeart();
        int reviveHearts = Math.clamp(settings.revivalBaseHearts() + extra,
                settings.revivalBaseHearts(), settings.revivalMaxHearts());

        if (!p.isSneaking()) {
            p.sendMessage(Text.msg("Offering " + offering + " Gold Blocks and a Totem would bring " + td.getName()
                    + " back with " + reviveHearts + " hearts. Sneak + right-click to perform the ritual.",
                    NamedTextColor.AQUA));
            return;
        }

        take(inv, Material.TOTEM_OF_UNDYING, 1);
        take(inv, Material.GOLD_BLOCK, offering);
        ItemStack inHand = inv.getItem(hand);
        if (inHand.getAmount() <= 1) {
            inv.setItem(hand, null);
        } else {
            inHand.setAmount(inHand.getAmount() - 1);
        }

        hearts.setHearts(td, reviveHearts);
        ghosts.revive(td, settings.reviveLives(), p.getLocation());
        p.playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);
        Bukkit.broadcast(Text.msg(td.getName() + " has been revived by " + p.getName() + " with " + reviveHearts
                + " hearts!", NamedTextColor.LIGHT_PURPLE));
    }

    /** Counts plain (non-custom) items of a material across the whole inventory. */
    private int count(PlayerInventory inv, Material mat) {
        int n = 0;
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s != null && s.getType() == mat && items.typeOf(s).isEmpty()) {
                n += s.getAmount();
            }
        }
        return n;
    }

    private void take(PlayerInventory inv, Material mat, int amount) {
        int left = amount;
        for (int i = 0; i < inv.getSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (s == null || s.getType() != mat || items.typeOf(s).isPresent()) {
                continue;
            }
            int t = Math.min(left, s.getAmount());
            if (t >= s.getAmount()) {
                inv.setItem(i, null);
            } else {
                s.setAmount(s.getAmount() - t);
            }
            left -= t;
        }
    }
}
