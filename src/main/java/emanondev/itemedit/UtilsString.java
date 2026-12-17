package emanondev.itemedit;

import emanondev.itemedit.compability.Hooks;
import emanondev.itemedit.utility.ItemUtils;
import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Placeholder substitution and MiniMessage parsing utilities.
 * <p>String substitution methods retain markup verbatim. The {@code fix} methods
 * replace holders and PlaceholderAPI values before parsing, so replacement values
 * may themselves introduce MiniMessage tags. Escape literal values before passing
 * them as holders when they should not contribute formatting.
 */
public final class UtilsString {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private static final Pattern LEGACY_CODE = Pattern.compile("(?i)([§&])([0-9a-fk-or])");

    private UtilsString() {
        throw new UnsupportedOperationException();
    }

    /**
     * Update the item with the description, covering both title and lore
     *
     * @param item    item to update
     * @param desc    raw text
     * @param p       player or null for placeHolderApi use
     * @param color   translate colors
     * @param holders additional Holders, must be even number with the format "to
     *                replace","replacer","to replace 2","replacer 2"....
     */
    public static void updateDescription(@Nullable ItemStack item, @Nullable List<String> desc, @Nullable Player p, boolean color,
                                         String... holders) {
        if (item == null) {
            return;
        }

        // prepare title and lore
        String title;
        ArrayList<String> lore;
        if (desc == null || desc.isEmpty()) {
            title = " ";
            lore = null;
        } else if (desc.size() == 1) {
            if (desc.getFirst() != null) {
                if (!desc.getFirst().startsWith(ChatColor.RESET + "")) {
                    title = ChatColor.RESET + desc.getFirst();
                } else {
                    title = desc.getFirst();
                }
            } else {
                title = null;
            }
            lore = null;
        } else {
            if (!desc.getFirst().startsWith(ChatColor.RESET + "")) {
                title = ChatColor.RESET + desc.getFirst();
            } else {
                title = desc.getFirst();
            }
            lore = new ArrayList<>();
            for (int i = 1; i < desc.size(); i++) {
                if (desc.get(i) != null) {
                    if (!desc.get(i).startsWith(ChatColor.RESET + "")) {
                        lore.add(ChatColor.RESET + desc.get(i));
                    } else {
                        lore.add(desc.get(i));
                    }
                } else {
                    lore.add("");
                }
            }
        }

        // apply title and lore to item
        ItemMeta meta = ItemUtils.getMeta(item);
        meta.displayName(fix(title, p, color, holders));
        if (lore == null) {
            meta.lore(null);
        } else {
            List<Component> componentLore = new ArrayList<>(lore.size());
            for (String line : lore) {
                componentLore.add(fix(line, p, color, holders));
            }
            meta.lore(componentLore);
        }
        item.setItemMeta(meta);

    }

    /**
     * Substitutes placeholders in each line without parsing markup.
     *
     * @param list source lines; may be null
     * @param player PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param color compatibility parameter; ignored by the string overload
     * @param holders alternating search strings and replacement values
     * @return a new list of substituted strings, or null for null input
     * @throws IllegalArgumentException if holders has an odd length
     */
    @Contract("!null, _, _, _ -> !null")
    public static @Nullable ArrayList<String> fixToString(@Nullable List<String> list, @Nullable Player player, boolean color, String... holders) {
        if (list == null) {
            return null;
        }
        ArrayList<String> newList = new ArrayList<>();
        for (String line : list) {
            newList.add(fixToString(line, player, color, holders));
        }
        return newList;
    }

    /**
     * Parses each source line independently after replacing placeholders.
     * Formatting in one line does not carry into the next line.
     *
     * @param list source markup lines; may be null
     * @param player PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param color whether ampersand legacy color codes are interpreted
     * @param holders alternating search strings and replacement values
     * @return a new list of components, or null for null input
     * @throws IllegalArgumentException if holders has an odd length
     */
    @Contract("!null, _, _, _ -> !null")
    public static @Nullable ArrayList<Component> fix(@Nullable List<String> list, @Nullable Player player, boolean color, String... holders) {
        if (list == null) {
            return null;
        }
        ArrayList<Component> newList = new ArrayList<>();
        for (String line : list) {
            newList.add(fix(line, player, color, holders));
        }
        return newList;
    }

    /**
     * Set the description on an item clone, covering both title and lore original
     * item is unmodified
     *
     * @param item        item to clone and update
     * @param description raw text
     * @param player      player or null for placeHolderApi use
     * @param color       translate colors
     * @param holders     additional placeholders, must be even number with the format
     *                    "to replace","replacer","to replace 2","replacer 2"....
     * @return new item with display name and lore used for desc
     */
    public static ItemStack setDescription(@Nullable ItemStack item, @Nullable List<String> description, @Nullable Player player, boolean color,
                                           String... holders) {
        if (ItemUtils.isAirOrNull(item)) {
            return null;
        }

        ItemStack itemCopy = new ItemStack(item);
        updateDescription(itemCopy, description, player, color, holders);
        return itemCopy;
    }

    /**
     * Replaces holders and optional PlaceholderAPI values without parsing markup.
     * This compatibility overload delegates to {@link #replacePlaceholders(String, Player, String...)}.
     *
     * @param text source text; may be null
     * @param player PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param color compatibility parameter; ignored by this string overload
     * @param holders alternating literal search strings and replacement values
     * @return substituted text, or null when text is null
     * @throws IllegalArgumentException if holders has an odd length
     */
    @Contract("!null, _, _, _ -> !null")
    public static String fixToString(@Nullable String text, @Nullable Player player, boolean color, String... holders) {
        return replacePlaceholders(text, player, holders);
    }

    /**
     * Applies literal holder replacements in order, then PlaceholderAPI if available.
     * No MiniMessage parsing or color conversion is performed.
     *
     * @param text source text; may be null
     * @param player PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param holders alternating search strings and replacement values; may be null
     * @return substituted text, or null when text is null
     * @throws IllegalArgumentException if non-null holders has an odd length
     */
    @Contract("!null, _, _ -> !null")
    public static @Nullable String replacePlaceholders(@Nullable String text, @Nullable Player player, String... holders) {
        if (text == null)
            return null;

        // holders

        if (holders != null && holders.length % 2 != 0)
            throw new IllegalArgumentException("holder without replacer");
        if (holders != null && holders.length > 0)
            for (int i = 0; i < holders.length; i += 2)
                text = text.replace(holders[i], holders[i + 1]);

        // papi
        if (player != null && Hooks.isPAPIEnabled()) {
            text = PlaceholderAPI.setPlaceholders(player, text);
        }

        return text;
    }

    /**
     * Substitutes placeholders and parses the result as MiniMessage.
     * Section-sign legacy colors are converted; ampersand legacy colors are converted
     * only when {@code color} is true. MiniMessage tags are parsed in either case.
     *
     * @param text source markup; may be null
     * @param player PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param color whether to interpret ampersand legacy color codes
     * @param holders alternating search strings and replacement values
     * @return parsed component, or null when text is null
     * @throws IllegalArgumentException if holders has an odd length
     */
    @Contract("!null, _, _, _ -> !null")
    public static @Nullable Component fix(@Nullable String text, @Nullable Player player, boolean color, String... holders) {
        String fixed = replacePlaceholders(text, player, holders);
        if (fixed == null) {
            return null;
        }
        return MINI_MESSAGE.deserialize(legacyToMiniMessage(fixed, color));
    }

    /**
     * Replaces placeholders in text nodes without reparsing their formatting.
     * Children are processed recursively. Existing styles and events are preserved;
     * event payloads and non-text component arguments are not traversed.
     *
     * @param component non-null component tree to process
     * @param player PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param holders alternating search strings and replacement values
     * @return component tree with substituted text content
     * @throws IllegalArgumentException if holders has an odd length
     */
    public static Component replacePlaceholders(Component component, Player player, String... holders) {
        Component replaced = component;
        if (replaced instanceof net.kyori.adventure.text.TextComponent text) {
            replaced = text.content(replacePlaceholders(text.content(), player, holders));
        }

        List<Component> children = replaced.children().stream()
                .map(child -> replacePlaceholders(child, player, holders))
                .toList();
        return replaced.children(children);
    }

    /**
     * Joins non-null components with newline separators.
     *
     * @param components lines to combine; may be null or contain null entries
     * @return combined component, or null if no non-null lines are supplied
     */
    public static Component toSingleComponent(@Nullable List<Component> components) {
        if (components == null || components.isEmpty()) {
            return null;
        }

        List<Component> lines = components.stream()
                .filter(Objects::nonNull)
                .toList();
        if (lines.isEmpty()) {
            return null;
        }

        return Component.join(JoinConfiguration.separator(Component.newline()), lines);
    }

    /**
     * Replaces section signs with ampersands without interpreting color codes.
     * MiniMessage markup is left unchanged.
     *
     * @param text source text; may be null
     * @return text with section signs replaced, or null for null input
     */
    @Contract("!null -> !null")
    public static @Nullable String revertColors(@Nullable String text) {
        if (text == null)
            return null;
        return text.replace("§", "&");
    }

    /**
     * Strips section-sign legacy color and decoration codes.
     * MiniMessage tags and ampersand codes are not removed.
     *
     * @param text source text; may be null
     * @return text without section-sign codes, or null for null input
     */
    @Contract("!null -> !null")
    public static @Nullable String clearColors(@Nullable String text) {
        if (text == null)
            return null;
        return ChatColor.stripColor(text);
    }

    /**
     * Formats a number with grouping disabled, using the JVM default number locale.
     *
     * @param value number to format
     * @param decimals maximum fractional digits, also the minimum when optional is false
     * @param optional whether trailing fractional zeros may be omitted
     * @return formatted number
     */
    public static @NotNull String formatNumber(double value, int decimals, boolean optional) {
        DecimalFormat df = new DecimalFormat("0");
        df.setMaximumFractionDigits(decimals);
        df.setMinimumFractionDigits(optional ? 0 : decimals);
        return df.format(value);
    }

    private static String legacyToMiniMessage(String text, boolean color) {
        Matcher matcher = LEGACY_CODE.matcher(text);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            char prefix = matcher.group(1).charAt(0);
            if (prefix == '&' && !color) {
                matcher.appendReplacement(result, Matcher.quoteReplacement(matcher.group()));
                continue;
            }

            String tag = switch (matcher.group(2).toLowerCase()) {
                case "0" -> "black";
                case "1" -> "dark_blue";
                case "2" -> "dark_green";
                case "3" -> "dark_aqua";
                case "4" -> "dark_red";
                case "5" -> "dark_purple";
                case "6" -> "gold";
                case "7" -> "gray";
                case "8" -> "dark_gray";
                case "9" -> "blue";
                case "a" -> "green";
                case "b" -> "aqua";
                case "c" -> "red";
                case "d" -> "light_purple";
                case "e" -> "yellow";
                case "f" -> "white";
                case "k" -> "obfuscated";
                case "l" -> "bold";
                case "m" -> "strikethrough";
                case "n" -> "underlined";
                case "o" -> "italic";
                case "r" -> "reset";
                default -> throw new IllegalStateException("Unexpected legacy formatting code");
            };
            matcher.appendReplacement(result, Matcher.quoteReplacement("<" + tag + ">"));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
