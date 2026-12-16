package dev.soulless.smp.listener;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.manager.GhostManager;
import dev.soulless.smp.manager.HeartManager;
import dev.soulless.smp.manager.RecipeManager;
import dev.soulless.smp.manager.RevivalManager;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Keyed;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

import java.util.Optional;

/** Right-click behaviour of the custom items, plus crafting validation for the Golden Heart. */
public final class ItemListener implements Listener {

    private final Settings settings;
    private final DataManager data;
    private final HeartManager hearts;
    private final GhostManager ghosts;
    private final ItemManager items;
    private final RecipeManager recipes;
    private final RevivalManager revival;

    public ItemListener(Settings settings, DataManager data, HeartManager hearts, GhostManager ghosts,
                        ItemManager items, RecipeManager recipes, RevivalManager revival) {
        this.settings = settings;
        this.data = data;
        this.hearts = hearts;
        this.ghosts = ghosts;
        this.items = items;
        this.recipes = recipes;
        this.revival = revival;
    }

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        Recipe recipe = e.getRecipe();
        if (recipe instanceof Keyed keyed && recipes.isGoldenKey(keyed.getKey())
                && !recipes.goldenInputsValid(e.getInventory().getMatrix())) {
            e.getInventory().setResult(null); // a vanilla Heart of the Sea is not a Heart item
        }
    }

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
            case SOUL_HEART -> useHeart(p, hand);
            case GOLDEN_HEART -> useGoldenHeart(p, hand);
            case LIFE -> useLife(p, hand);
            case PLAYER_SOUL -> revival.attempt(p, hand, e.getItem());
            case SECOND_CHANCE -> p.sendMessage(Text.msg(
                    "Keep it in your hand. It saves you once on your final life.", NamedTextColor.GRAY));
        }
    }

    private void useHeart(Player p, EquipmentSlot hand) {
        PlayerData d = data.getOrCreate(p);
        if (d.getHearts() >= settings.maxHearts()) {
            p.sendMessage(Text.msg("You are already at the maximum of " + settings.maxHearts() + " hearts.",
                    NamedTextColor.RED));
            return;
        }
        int gained = hearts.gain(d, settings.heartItemGain());
        hearts.apply(p, d);
        hearts.heal(p, gained * 2.0);
        consumeOne(p, hand);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        p.sendMessage(Text.msg("You gained " + gained + " heart(s). You now have " + d.getHearts() + ".",
                NamedTextColor.RED));
    }

    private void useGoldenHeart(Player p, EquipmentSlot hand) {
        PlayerData d = data.getOrCreate(p);
        if (d.getGoldenLives() >= settings.goldenMax()) {
            p.sendMessage(Text.msg("You already hold the maximum of " + settings.goldenMax() + " golden lives.",
                    NamedTextColor.RED));
            return;
        }
        int gain = Math.min(settings.goldenGain(), settings.goldenMax() - d.getGoldenLives());
        d.setGoldenLives(d.getGoldenLives() + gain);
        consumeOne(p, hand);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 0.8f);
        p.sendMessage(Text.msg("You gained " + gain + " golden life. Total lives: " + d.totalLives() + ".",
                NamedTextColor.GOLD));
    }

    private void useLife(Player p, EquipmentSlot hand) {
        PlayerData d = data.getOrCreate(p);
        if (d.getLives() >= settings.maxRegularLives()) {
            p.sendMessage(Text.msg("You are already at the maximum of " + settings.maxRegularLives() + " lives.",
                    NamedTextColor.RED));
            return;
        }
        d.setLives(d.getLives() + 1);
        consumeOne(p, hand);
        p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
        p.sendMessage(Text.msg("You gained a life. Total lives: " + d.totalLives() + ".", NamedTextColor.LIGHT_PURPLE));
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
