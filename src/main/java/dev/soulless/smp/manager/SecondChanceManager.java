package dev.soulless.smp.manager;

import dev.soulless.smp.config.Settings;
import dev.soulless.smp.data.DataManager;
import dev.soulless.smp.data.PlayerData;
import dev.soulless.smp.item.ItemManager;
import dev.soulless.smp.util.Text;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.concurrent.ThreadLocalRandom;

/** "2nd Chance": cheats death once on the owner's final life, then loses durability. */
public final class SecondChanceManager {

    private final Settings settings;
    private final DataManager data;
    private final SeasonManager season;
    private final ItemManager items;

    public SecondChanceManager(Settings settings, DataManager data, SeasonManager season, ItemManager items) {
        this.settings = settings;
        this.data = data;
        this.season = season;
        this.items = items;
    }

    /** Which hand (main first, like vanilla totems) holds a 2nd Chance, bound to anyone. */
    public boolean isSecondChanceUsedByVanilla(Player p) {
        ItemStack main = p.getInventory().getItemInMainHand();
        ItemStack off = p.getInventory().getItemInOffHand();
        ItemStack used = main.getType() == org.bukkit.Material.TOTEM_OF_UNDYING ? main : off;
        return items.typeOf(used).orElse(null) == ItemManager.CustomType.SECOND_CHANCE;
    }

    /** @return true if the lethal hit was cancelled and the player saved */
    public boolean tryActivate(Player p, EntityDamageEvent event) {
        PlayerData d = data.get(p.getUniqueId());
        if (d == null || d.isGhost()) {
            return false;
        }
        if (!season.isEnforcementActive() || d.totalLives() > 1) {
            return false;
        }
        EquipmentSlot slot = findHeld(p);
        if (slot == null) {
            return false;
        }
        if (settings.scPvpOnly() && !isPlayerDamage(p, event)) {
            return false;
        }

        // Wear: Unbreaking III gives the usual 1-in-4 chance to take durability.
        ItemStack stack = p.getInventory().getItem(slot);
        boolean broke = false;
        ItemMeta meta = stack.getItemMeta();
        if (meta instanceof Damageable damageable) {
            int level = stack.getEnchantmentLevel(Enchantment.UNBREAKING);
            if (ThreadLocalRandom.current().nextInt(level + 1) == 0) {
                int max = damageable.hasMaxDamage() ? damageable.getMaxDamage() : settings.scMaxDurability();
                int damage = damageable.getDamage() + 1;
                if (damage >= max) {
                    p.getInventory().setItem(slot, null);
                    broke = true;
                } else {
                    damageable.setDamage(damage);
                    stack.setItemMeta(damageable);
                    p.getInventory().setItem(slot, stack);
                }
            }
        }

        // Same effects as a vanilla Totem of Undying.
        for (PotionEffect effect : new ArrayList<>(p.getActivePotionEffects())) {
            p.removePotionEffect(effect.getType());
        }
        p.setHealth(1.0);
        p.setFireTicks(0);
        p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 900, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 100, 1));
        p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 800, 0));
        p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0.0, 1.0, 0.0), 40, 0.4, 0.6, 0.4, 0.3);
        p.getWorld().playSound(p.getLocation(), Sound.ITEM_TOTEM_USE, 1.0f, 1.0f);
        p.sendMessage(Text.msg(broke
                ? "Your 2nd Chance saved you and crumbled to dust."
                : "Your 2nd Chance saved you from death.", NamedTextColor.GOLD));
        return true;
    }

    private EquipmentSlot findHeld(Player p) {
        for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HAND, EquipmentSlot.OFF_HAND}) {
            ItemStack it = p.getInventory().getItem(s);
            if (items.typeOf(it).orElse(null) == ItemManager.CustomType.SECOND_CHANCE
                    && p.getUniqueId().equals(items.boundUuid(it))) {
                return s;
            }
        }
        return null;
    }

    private boolean isPlayerDamage(Player victim, EntityDamageEvent event) {
        if (!(event instanceof EntityDamageByEntityEvent byEntity)) {
            return false;
        }
        Entity damager = byEntity.getDamager();
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player shooter) {
            return !shooter.equals(victim);
        }
        return damager instanceof Player other && !other.equals(victim);
    }
}
