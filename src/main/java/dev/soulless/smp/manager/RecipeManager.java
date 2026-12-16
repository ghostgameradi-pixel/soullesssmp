package dev.soulless.smp.manager;

import dev.soulless.smp.item.ItemManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds the Heart and Golden Heart recipes from config.yml (reloadable). */
public final class RecipeManager {

    private static final String HEART_ITEM = "HEART_ITEM";

    private final JavaPlugin plugin;
    private final ItemManager items;
    private final NamespacedKey heartKey;
    private final NamespacedKey goldenKey;

    public RecipeManager(JavaPlugin plugin, ItemManager items) {
        this.plugin = plugin;
        this.items = items;
        this.heartKey = new NamespacedKey(plugin, "heart");
        this.goldenKey = new NamespacedKey(plugin, "golden_heart");
    }

    public boolean isGoldenKey(NamespacedKey key) {
        return goldenKey.equals(key);
    }

    /** (Re)registers both recipes from the current config. @return human-readable problems, empty if all fine */
    public List<String> reload() {
        unregister();
        List<String> problems = new ArrayList<>();
        register("heart", heartKey, items.heart(1), problems);
        register("golden-heart", goldenKey, items.goldenHeart(1), problems);
        return problems;
    }

    public void unregister() {
        Bukkit.removeRecipe(heartKey);
        Bukkit.removeRecipe(goldenKey);
    }

    /** Every Heart of the Sea used in the Golden Heart recipe must be a real custom Heart. */
    public boolean goldenInputsValid(ItemStack[] matrix) {
        for (ItemStack stack : matrix) {
            if (stack == null || stack.getType() != ItemManager.HEART_MATERIAL) {
                continue;
            }
            if (items.typeOf(stack).orElse(null) != ItemManager.CustomType.SOUL_HEART) {
                return false;
            }
        }
        return true;
    }

    private void register(String id, NamespacedKey key, ItemStack result, List<String> problems) {
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("recipes." + id);
        if (sec == null || !sec.getBoolean("enabled", true)) {
            return;
        }

        List<String> rows = sec.getStringList("shape");
        ConfigurationSection ing = sec.getConfigurationSection("ingredients");
        if (rows.size() != 3 || ing == null) {
            problems.add(id + ": needs a 'shape' with 3 rows and an 'ingredients' section");
            return;
        }

        Map<String, String> defs = new HashMap<>();
        for (String code : ing.getKeys(false)) {
            String value = ing.getString(code);
            if (value != null) {
                defs.put(code.toUpperCase(Locale.ROOT), value.trim());
            }
        }

        Map<String, Character> chars = new LinkedHashMap<>();
        char next = 'A';
        String[] shape = new String[3];
        for (int r = 0; r < 3; r++) {
            String[] cells = rows.get(r).trim().split("[\\s,]+");
            if (cells.length != 3) {
                problems.add(id + ": row " + (r + 1) + " must have exactly 3 cells");
                return;
            }
            StringBuilder sb = new StringBuilder();
            for (String cell : cells) {
                String code = cell.toUpperCase(Locale.ROOT);
                if (code.equals("AIR") || code.equals("-") || code.equals("--")) {
                    sb.append(' ');
                    continue;
                }
                if (!defs.containsKey(code)) {
                    problems.add(id + ": cell '" + cell + "' has no entry under ingredients");
                    return;
                }
                Character c = chars.get(code);
                if (c == null) {
                    c = next++;
                    chars.put(code, c);
                }
                sb.append(c.charValue());
            }
            shape[r] = sb.toString();
        }
        if (chars.isEmpty()) {
            problems.add(id + ": recipe has no ingredients");
            return;
        }

        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape(shape);
        for (Map.Entry<String, Character> e : chars.entrySet()) {
            String value = defs.get(e.getKey());
            RecipeChoice choice;
            if (value.equalsIgnoreCase(HEART_ITEM)) {
                choice = new RecipeChoice.MaterialChoice(ItemManager.HEART_MATERIAL);
            } else {
                Material m = Material.matchMaterial(value);
                if (m == null || !m.isItem() || m.isAir()) {
                    problems.add(id + ": unknown material '" + value + "' for " + e.getKey());
                    return;
                }
                choice = new RecipeChoice.MaterialChoice(m);
            }
            recipe.setIngredient(e.getValue(), choice);
        }
        if (!Bukkit.addRecipe(recipe)) {
            problems.add(id + ": the server refused the recipe");
        }
    }
}
