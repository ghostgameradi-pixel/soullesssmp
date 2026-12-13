package dev.soulless.smp.listener;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.manager.GhostManager;
import dev.soulless.smp.manager.HeartManager;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.CraftingInventory;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

import java.util.Optional;
import java.util.UUID;

/** Right-click behaviour of the custom items and the bound Soul Revival Totem crafting. */
public final class ItemListener implements Listener {

    private final Settings settings;
    private final DataManager data;
    private final HeartManager hearts;
    private final GhostManager ghosts;
    private final ItemManager items;

    public ItemListener(Settings settings, DataManager data, HeartManager hearts, GhostManager ghosts, ItemManager items) {
        this.settings = settings;
        this.data = data;
        this.hearts = hearts;
        this.ghosts = ghosts;
        this.items = items;
    }

    // ------------------------------------------------------------------ crafting

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        Recipe recipe = e.getRecipe();
        if (!(recipe instanceof Keyed keyed) || !keyed.getKey().equals(items.revivalRecipeKey())) {
            return;
        }
        CraftingInventory inv = e.getInventory();
        ItemStack soul = null;
        boolean hasTotem = false;
        for (ItemStack stack : inv.getMatrix()) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            if (stack.getType() == Material.PHANTOM_MEMBRANE) {
                Optional<ItemManager.CustomType> type = items.typeOf(stack);
                if (type.isPresent() && type.get() == ItemManager.CustomType.PLAYER_SOUL) {
                    soul = stack;
                }
            } else if (stack.getType() == Material.TOTEM_OF_UNDYING) {
                hasTotem = true;
            }
        }
        UUID bound = soul == null ? null : items.boundUuid(soul);
        if (bound == null || !hasTotem) {
            inv.setResult(null); // plain phantom membrane + totem must not craft anything
            return;
        }
        inv.setResult(items.revivalTotem(bound, items.boundName(soul)));
    }

    // ------------------------------------------------------------------ right click

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Action action = e.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        EquipmentSlot hand = e.getHand();
        Optional<ItemManager.CustomType> type = items.typeOf(e.getItem());
        if (hand == null || type.isEmpty()) {
            return;
        }
        Player p = e.getPlayer();
        if (ghosts.isGhost(p)) {
            return; // GhostListener cancels the interaction
        }
        e.setCancelled(true);

        switch (type.get()) {
            case SOUL_HEART -> useSoulHeart(p, hand);
            case GOLDEN_HEART -> useGoldenHeart(p, hand);
            case REVIVAL_TOTEM -> useRevivalTotem(p, hand, e.getItem());
            case PLAYER_SOUL -> p.sendMessage(Text.msg(
                    "Craft this soul together with a Totem of Undying to make a Soul Revival Totem.",
                    NamedTextColor.GRAY));
        }
    }

    private void useSoulHeart(Player p, EquipmentSlot hand) {
        PlayerData d = data.getOrCreate(p);
        if (d.getHearts() >= settings.maxHearts()) {
            p.sendMessage(Text.msg("You are already at the maximum of " + settings.maxHearts() + " hearts.",
                    NamedTextColor.RED));
            return;
        }
        int before = d.getHearts();
        hearts.setHearts(d, before + settings.soulHeartGain());
        int gained = d.getHearts() - before;
        hearts.apply(p, d);
        hearts.heal(p, gained * 2.0);
        consumeOne(p, hand);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        p.sendMessage(Text.msg("You gained " + gained + " heart(s). You now have " + d.getHearts() + ".",
                NamedTextColor.RED));
    }

    private void useGoldenHeart(Player p, EquipmentSlot hand) {
        PlayerData d = data.getOrCreate(p);
        d.setGoldenLives(d.getGoldenLives() + settings.goldenHeartGain());
        consumeOne(p, hand);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 0.8f);
        p.sendMessage(Text.msg("You gained " + settings.goldenHeartGain() + " golden lives. Total lives: "
                + d.totalLives() + ".", NamedTextColor.GOLD));
    }

    private void useRevivalTotem(Player p, EquipmentSlot hand, ItemStack used) {
        UUID target = items.boundUuid(used);
        PlayerData td = target == null ? null : data.get(target);
        if (td == null || !td.isGhost()) {
            p.sendMessage(Text.msg((td == null ? "This totem's soul" : td.getName())
                    + " is not a ghost, so the totem does nothing.", NamedTextColor.RED));
            return;
        }
        ghosts.revive(td, p.getLocation());
        consumeOne(p, hand);
        p.playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);
        Bukkit.broadcast(Text.msg(td.getName() + " has been revived by " + p.getName() + "!", NamedTextColor.LIGHT_PURPLE));
    }

    private void consumeOne(Player p, EquipmentSlot hand) {
        ItemStack stack = p.getInventory().getItem(hand);
        if (stack.getAmount() <= 1) {
            p.getInventory().setItem(hand, null);
        } else {
            stack.setAmount(stack.getAmount() - 1);
        }
    }
}
