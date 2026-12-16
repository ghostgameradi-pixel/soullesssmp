package dev.soulless.smp.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

public final class Text {

    private static final Component PREFIX = Component.text("[Soulless] ", NamedTextColor.DARK_AQUA);

    private Text() {
    }

    /** Chat message with the plugin prefix. */
    public static Component msg(String text, NamedTextColor color) {
        return PREFIX.append(Component.text(text, color));
    }

    /** Non-italic text for item names and lore. */
    public static Component item(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
