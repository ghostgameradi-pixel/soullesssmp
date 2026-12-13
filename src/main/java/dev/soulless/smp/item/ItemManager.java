package dev.soulless.smp.item;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Creates, identifies and crafts the four custom items. Identity lives in the PersistentDataContainer. */
public final class ItemManager {

    public enum CustomType {
        SOUL_HEART,
        GOLDEN_HEART,
        PLAYER_SOUL,
        REVIVAL_TOTEM
    }

    private final Settings settings;
    private final NamespacedKey typeKey;
    private final NamespacedKey uuidKey;
    private final NamespacedKey nameKey;
    private final NamespacedKey soulHeartRecipeKey;
    private final NamespacedKey goldenHeartRecipeKey;
    private final NamespacedKey revivalRecipeKey;

    public ItemManager(JavaPlugin plugin, Settings settings) {
        this.settings = settings;
        this.typeKey = new NamespacedKey(plugin, "item_type");
        this.uuidKey = new NamespacedKey(plugin, "bound_uuid");
        this.nameKey = new NamespacedKey(plugin, "bound_name");
        this.soulHeartRecipeKey = new NamespacedKey(plugin, "soul_heart");
        this.goldenHeartRecipeKey = new NamespacedKey(plugin, "golden_heart");
        this.revivalRecipeKey = new NamespacedKey(plugin, "soul_revival_totem");
    }

    public NamespacedKey revivalRecipeKey() {
        return revivalRecipeKey;
    }

    // ------------------------------------------------------------------ item factories

    public ItemStack soulHeart(int amount) {
        ItemStack item = new ItemStack(Material.HEART_OF_THE_SEA, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.item("Soul Heart", NamedTextColor.RED));
        meta.lore(List.of(
                Text.item("Right-click to gain " + settings.soulHeartGain() + " hearts.", NamedTextColor.GRAY),
                Text.item("Cannot exceed " + settings.maxHearts() + " hearts.", NamedTextColor.DARK_GRAY)));
        meta.setEnchantmentGlintOverride(true);
        tag(meta, CustomType.SOUL_HEART, null, null);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack goldenHeart(int amount) {
        ItemStack item = new ItemStack(Material.GOLD_NUGGET, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.item("Golden Heart", NamedTextColor.GOLD));
        meta.lore(List.of(
                Text.item("Right-click to gain " + settings.goldenHeartGain() + " extra lives.", NamedTextColor.GRAY),
                Text.item("Golden lives cannot be stolen on PvP death.", NamedTextColor.DARK_GRAY)));
        meta.setEnchantmentGlintOverride(true);
        tag(meta, CustomType.GOLDEN_HEART, null, null);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack playerSoul(UUID id, String name) {
        ItemStack item = new ItemStack(Material.PHANTOM_MEMBRANE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.item(name + "'s Soul", NamedTextColor.AQUA));
        meta.lore(List.of(
                Text.item("The lingering soul of a fallen player.", NamedTextColor.GRAY),
                Text.item("Craft with a Totem of Undying to make a Soul Revival Totem.", NamedTextColor.DARK_GRAY)));
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        tag(meta, CustomType.PLAYER_SOUL, id, name);
        item.setItemMeta(meta);
        return item;
    }

    /** @param id bound player's UUID, or null for the unbound recipe placeholder */
    public ItemStack revivalTotem(UUID id, String name) {
        ItemStack item = new ItemStack(Material.ECHO_SHARD);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.item("Soul Revival Totem", NamedTextColor.LIGHT_PURPLE));
        Component bound = Text.item("Bound to: " + (name == null ? "a lost soul" : name), NamedTextColor.AQUA);
        meta.lore(List.of(bound, Text.item("Right-click to revive the bound player.", NamedTextColor.GRAY)));
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        tag(meta, CustomType.REVIVAL_TOTEM, id, name);
        item.setItemMeta(meta);
        return item;
    }

    private void tag(ItemMeta meta, CustomType type, UUID id, String name) {
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(typeKey, PersistentDataType.STRING, type.name());
        if (id != null) {
            pdc.set(uuidKey, PersistentDataType.STRING, id.toString());
        }
        if (name != null) {
            pdc.set(nameKey, PersistentDataType.STRING, name);
        }
    }

    // ------------------------------------------------------------------ identification

    public Optional<CustomType> typeOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return Optional.empty();
        }
        String raw = item.getItemMeta().getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
        if (raw == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(CustomType.valueOf(raw));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public UUID boundUuid(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        String raw = item.getItemMeta().getPersistentDataContainer().get(uuidKey, PersistentDataType.STRING);
        if (raw == null) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public String boundName(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(nameKey, PersistentDataType.STRING);
    }

    // ------------------------------------------------------------------ world drops

    /** Drops a bound Player Soul that never despawns and cannot be destroyed. */
    public void dropSoul(Location where, UUID id, String name) {
        World world = where.getWorld();
        if (world == null) {
            return;
        }
        Location loc = where.clone();
        if (loc.getY() < world.getMinHeight()) {
            loc = world.getSpawnLocation(); // died in the void: don't let the soul fall out of the world
        }
        world.dropItemNaturally(loc, playerSoul(id, name), item -> {
            item.setInvulnerable(true);
            item.setUnlimitedLifetime(true);
            item.setGlowing(true);
        });
    }

    // ------------------------------------------------------------------ recipes

    public void registerRecipes() {
        unregisterRecipes();

        ShapedRecipe soul = new ShapedRecipe(soulHeartRecipeKey, soulHeart(1));
        soul.shape("DRD", "RNR", "DRD");
        soul.setIngredient('D', Material.DIAMOND);
        soul.setIngredient('R', Material.REDSTONE_BLOCK);
        soul.setIngredient('N', Material.NETHER_STAR);
        Bukkit.addRecipe(soul);

        ShapedRecipe golden = new ShapedRecipe(goldenHeartRecipeKey, goldenHeart(1));
        golden.shape("GBG", "BNB", "GBG");
        golden.setIngredient('G', Material.GOLD_BLOCK);
        golden.setIngredient('B', Material.DIAMOND_BLOCK);
        golden.setIngredient('N', Material.NETHER_STAR);
        Bukkit.addRecipe(golden);

        // Result is replaced with the bound totem in PrepareItemCraftEvent (see ItemListener).
        ShapelessRecipe revival = new ShapelessRecipe(revivalRecipeKey, revivalTotem(null, null));
        revival.addIngredient(Material.PHANTOM_MEMBRANE);
        revival.addIngredient(Material.TOTEM_OF_UNDYING);
        Bukkit.addRecipe(revival);
    }

    public void unregisterRecipes() {
        Bukkit.removeRecipe(soulHeartRecipeKey);
        Bukkit.removeRecipe(goldenHeartRecipeKey);
        Bukkit.removeRecipe(revivalRecipeKey);
    }
}
