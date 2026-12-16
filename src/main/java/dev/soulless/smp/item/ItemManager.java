package dev.soulless.smp.item;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Creates and identifies the custom items. Identity lives in the PersistentDataContainer. */
public final class ItemManager {

    public enum CustomType {
        SOUL_HEART,    // the "Heart" item (name kept for compatibility with earlier builds)
        GOLDEN_HEART,
        LIFE,
        PLAYER_SOUL,
        SECOND_CHANCE
    }

    public static final Material HEART_MATERIAL = Material.HEART_OF_THE_SEA;

    private final Settings settings;
    private final NamespacedKey typeKey;
    private final NamespacedKey uuidKey;
    private final NamespacedKey nameKey;

    public ItemManager(JavaPlugin plugin, Settings settings) {
        this.settings = settings;
        this.typeKey = new NamespacedKey(plugin, "item_type");
        this.uuidKey = new NamespacedKey(plugin, "bound_uuid");
        this.nameKey = new NamespacedKey(plugin, "bound_name");
    }

    // ------------------------------------------------------------------ factories

    public ItemStack heart(int amount) {
        ItemStack item = new ItemStack(HEART_MATERIAL, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.item("Heart", NamedTextColor.RED));
        meta.lore(List.of(
                Text.item("Right-click to gain " + settings.heartItemGain() + " hearts.", NamedTextColor.GRAY),
                Text.item("Cannot exceed " + settings.maxHearts() + " hearts. Tradable.", NamedTextColor.DARK_GRAY)));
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
                Text.item("Right-click to gain " + settings.goldenGain() + " golden life.", NamedTextColor.GRAY),
                Text.item("Golden lives cannot be stolen. Max " + settings.goldenMax() + ".", NamedTextColor.DARK_GRAY)));
        meta.setEnchantmentGlintOverride(true);
        tag(meta, CustomType.GOLDEN_HEART, null, null);
        item.setItemMeta(meta);
        return item;
    }

    /** A life dropped by a victim when the killer is already at the cap. */
    public ItemStack life(int amount) {
        ItemStack item = new ItemStack(Material.GHAST_TEAR, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.item("Life", NamedTextColor.LIGHT_PURPLE));
        meta.lore(List.of(
                Text.item("Right-click to gain 1 life.", NamedTextColor.GRAY),
                Text.item("Cannot exceed " + settings.maxRegularLives() + " lives. Tradable.", NamedTextColor.DARK_GRAY)));
        meta.setEnchantmentGlintOverride(true);
        tag(meta, CustomType.LIFE, null, null);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack playerSoul(UUID id, String name) {
        ItemStack item = new ItemStack(Material.PHANTOM_MEMBRANE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.item(name + "'s Soul", NamedTextColor.AQUA));
        meta.lore(List.of(
                Text.item("The lingering soul of a fallen player.", NamedTextColor.GRAY),
                Text.item("Hold it with a Totem of Undying and "
                        + settings.revivalRequiredBlocks() + " Gold Blocks,", NamedTextColor.DARK_GRAY),
                Text.item("then sneak + right-click to revive them.", NamedTextColor.DARK_GRAY)));
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        tag(meta, CustomType.PLAYER_SOUL, id, name);
        item.setItemMeta(meta);
        return item;
    }

    /** The "2nd Chance": a Totem of Undying with Curse of Binding, Unbreaking III and a durability bar. */
    public ItemStack secondChance(UUID owner, String ownerName) {
        ItemStack item = new ItemStack(Material.TOTEM_OF_UNDYING);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Text.item("2nd Chance", NamedTextColor.GOLD));
        meta.lore(List.of(
                Text.item("Bound to: " + ownerName, NamedTextColor.AQUA),
                Text.item("Hold it on your final life to cheat death once.", NamedTextColor.GRAY)));
        meta.addEnchant(Enchantment.BINDING_CURSE, 1, true);
        meta.addEnchant(Enchantment.UNBREAKING, 3, true);
        if (meta instanceof Damageable damageable) {
            damageable.setMaxDamage(settings.scMaxDurability());
            damageable.setDamage(0);
        }
        tag(meta, CustomType.SECOND_CHANCE, owner, ownerName);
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
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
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
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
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
        Location loc = where.getY() < world.getMinHeight() ? world.getSpawnLocation() : where;
        world.dropItemNaturally(loc, playerSoul(id, name), item -> {
            item.setInvulnerable(true);
            item.setUnlimitedLifetime(true);
            item.setGlowing(true);
        });
    }

    /** Drops a tradable item that survives lava and explosions. */
    public void dropTradable(Location where, ItemStack stack) {
        World world = where.getWorld();
        if (world == null) {
            return;
        }
        Location loc = where.getY() < world.getMinHeight() ? world.getSpawnLocation() : where;
        world.dropItemNaturally(loc, stack, item -> item.setInvulnerable(true));
    }
}
