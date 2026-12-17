package emanondev.itemedit;

import emanondev.itemedit.command.AbstractCommand;
import lombok.extern.slf4j.Slf4j;
import net.kyori.adventure.text.*;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Text formatting, interaction events and common ItemEdit operations.
 * <p>String event helpers produce MiniMessage markup; component helpers attach
 * Adventure events without parsing text. Formatting methods enforce color and
 * decoration permissions, but do not filter click or hover events.
 */
@Slf4j
public final class Util {

    private static final Pattern LEGACY_HEX_COLOR = Pattern.compile("(?i)&#([0-9a-f]{6})");
    private static final Pattern LEGACY_REPEATED_HEX_COLOR = Pattern.compile("(?i)[&§]x(?:[&§][0-9a-f]){6}");
    private static final Pattern MINIMESSAGE_LONG_STYLE_TAG = Pattern.compile(
            "(?i)(?<!\\\\)<(/!?|!)?([a-z][a-z0-9_-]*)(?=[:/>])");
    private static final Pattern MINIMESSAGE_REDUNDANT_TAG_TRANSITION = Pattern.compile(
            "(?i)(?<!\\\\)</(b|i|u|st|obf|black|dark_blue|dark_green|dark_aqua|dark_red|dark_purple|gold|gray|dark_gray|blue|green|aqua|red|light_purple|yellow|white)><\\1>");

    private Util() {
        throw new UnsupportedOperationException();
    }

    /**
     * Parses a MiniMessage string and sends its renderable content.
     *
     * @param sender message recipient
     * @param message MiniMessage markup; null or empty input sends nothing
     * @deprecated Parse the text and use {@link #sendComponent(CommandSender, Component)}.
     */
    @Deprecated(forRemoval = true)
    public static void sendMessage(@NotNull CommandSender sender, String message) {
        if (message == null || message.isEmpty()) {
            return;
        }
        sendComponent(sender, MiniMessage.miniMessage().deserialize(message));
    }

    /**
     * Joins MiniMessage lines with newlines and sends the result.
     *
     * @param sender message recipient
     * @param message markup lines; null or empty input sends nothing
     * @deprecated Parse the lines and use {@link #sendComponent(CommandSender, List)}.
     */
    @Deprecated(forRemoval = true)
    public static void sendMessage(@NotNull CommandSender sender, List<String> message) {
        if (message == null || message.isEmpty()) {
            return;
        }
        sendMessage(sender, String.join("\n", message));
    }

    /**
     * Joins non-null components with newlines and sends the combined message.
     *
     * @param sender message recipient
     * @param message lines to send; null, empty or non-renderable input sends nothing
     */
    public static void sendComponent(@NotNull CommandSender sender, List<Component> message) {
        if (message == null || message.isEmpty()) {
            return;
        }

        List<Component> lines = message.stream()
                .filter(Objects::nonNull)
                .toList();
        if (lines.isEmpty()) {
            return;
        }

        Component combined = Component.join(JoinConfiguration.separator(Component.newline()), lines);
        sendComponent(sender, combined);
    }

    /**
     * Sends a component only when it contains renderable content.
     * No MiniMessage parsing or placeholder replacement is performed.
     *
     * @param sender message recipient
     * @param message component to send; null and blank content are ignored
     */
    public static void sendComponent(@NotNull CommandSender sender, Component message) {
        if (!hasRenderableContent(message)) {
            return;
        }
        sender.sendMessage(message);
    }

    /**
     * Checks a component and its children for non-blank text or a supported
     * translatable, keybind, score or selector component.
     *
     * @param component component to inspect, possibly null
     * @return true when renderable content is found; false for null or blank trees
     */
    public static boolean hasRenderableContent(Component component) {
        if (component == null) return false;

        if (component instanceof TextComponent text) {
            if (!text.content().isBlank()) {
                return true;
            }
        }

        if (component instanceof TranslatableComponent) return true;
        if (component instanceof KeybindComponent) return true;
        if (component instanceof ScoreComponent) return true;
        if (component instanceof SelectorComponent) return true;

        for (Component child : component.children()) {
            if (hasRenderableContent(child)) {
                return true;
            }
        }
        return false;
    }

    public static void logCommandError(AbstractCommand command, String[] args, CommandSender sender) {
        ItemStack item = sender instanceof Player p ? p.getInventory().getItem(EquipmentSlot.HAND) : null;
        sendMessage(Bukkit.getConsoleSender(), "<red>ERROR when executing /" + command.getName()
                + " " + String.join(" ", args) + " by " + sender.getName()
                + " (with " + (item == null ? "nothing" : item) + " in hand)");
    }

    public static void logToFile(Component msg) {
        logToFile(PlainTextComponentSerializer.plainText().serialize(msg));
    }

    public static void logToFile(String message) {
        try {
            File dataFolder = ItemEdit.get().getDataFolder();
            if (!dataFolder.exists()) {
                dataFolder.mkdir();
            }
            Date date = new Date();
            File saveTo = new File(ItemEdit.get().getDataFolder(),
                    "logs" + File.separatorChar
                            + new SimpleDateFormat(ItemEdit.get().getConfig().loadMessage("log.file-format", "yyyy.MM.dd", false)
                            , Locale.ENGLISH).format(date)
                            + ".log");
            if (!saveTo.getParentFile().exists()) { // Create parent folders if they don't exist
                saveTo.getParentFile().mkdirs();
            }
            if (!saveTo.exists()) {
                saveTo.createNewFile();
            }

            FileWriter fw = new FileWriter(saveTo, true);
            PrintWriter pw = new PrintWriter(fw);
            pw.println(new SimpleDateFormat(ItemEdit.get().getConfig().loadMessage("log.log-date-format", "[dd.MM.yyyy HH:mm:ss]", false)
                    , Locale.ENGLISH).format(date)
                    + message);
            pw.flush();
            pw.close();
        } catch (IOException e) {
            log.warn("Unable to append message to log file", e);
        }
    }

    public static boolean checkBannedWords(@NotNull Player user, String text) {
        if (user.hasPermission("itemedit.bypass.censure"))
            return false;
        String message = ChatColor.stripColor(ChatColor.translateAlternateColorCodes('&', text.toLowerCase(Locale.ENGLISH)));
        for (String regex : ItemEdit.get().getConfig().getStringList("blocked.regex"))
            if (Pattern.compile(regex).matcher(message).find()) {
                if (ItemEdit.get().getConfig().getBoolean("blocked.log.console", true))
                    Util.sendMessage(Bukkit.getConsoleSender(),
                            "user: <yellow>" + user.getName() + "<white> attempt to write '" + text
                                    + "'<reset> (stripped by colors and lowcased) was blocked by regex: <yellow>" + regex);
                if (ItemEdit.get().getConfig().getBoolean("blocked.log.file", true))
                    logToFile("user: '" + user.getName() + "' attempt to write '" + text
                            + "' (stripped by colors and lowcased to '" + message + "') was blocked by regex: '" + regex
                            + "'");
                ItemEdit.get().getTranslator().send(user, "blocked-by-censure",
                        "%prefix%", ItemEdit.get().getTranslator().translateOrEmptyRaw(user, "generic.help.prefix"));
                return true;
            }
        for (String bannedWord : ItemEdit.get().getConfig().getStringList("blocked.words"))
            if (message.contains(bannedWord.toLowerCase(Locale.ENGLISH))) {
                if (ItemEdit.get().getConfig().getBoolean("blocked.log.console", true))
                    sendMessage(Bukkit.getConsoleSender(),
                            "user: <yellow>" + user.getName() + "<reset> attempt to write '" + text
                                    + "'<reset> (stripped by colors and lowcased) was blocked by word: <yellow>"
                                    + bannedWord.toLowerCase(Locale.ENGLISH));
                if (ItemEdit.get().getConfig().getBoolean("blocked.log.file", true))
                    logToFile("user: '" + user.getName() + "' attempt to write '" + text
                            + "' (stripped by colors and lowcased to '" + message + "') was blocked by word: '"
                            + bannedWord.toLowerCase(Locale.ENGLISH) + "'");
                ItemEdit.get().getTranslator().send(user, "blocked-by-censure",
                        "%prefix%", ItemEdit.get().getTranslator().translateOrEmptyRaw(user, "generic.help.prefix"));
                return true;
            }
        return false;

    }

    /**
     * Parses text, filters its styles by permission and serializes it as MiniMessage.
     * PlaceholderAPI is not evaluated by this method.
     *
     * @param sender sender whose formatting permissions are checked
     * @param text MiniMessage or supported legacy text; may be null
     * @param basePermission permission prefix, or null to keep all styles
     * @return filtered MiniMessage markup, or null when text is null
     * @see #formatComponent(CommandSender, String, String)
     */
    public static @Nullable String formatText(CommandSender sender, @Nullable String text, String basePermission) {
        if (text == null) {
            return null;
        }
        Component formatted = formatComponent(sender, text, basePermission);
        return MiniMessage.miniMessage().serialize(formatted);
    }

    /**
     * Parses MiniMessage and supported legacy colors, then filters styles.
     * Legacy hexadecimal forms are normalized before parsing.
     *
     * @param sender sender whose formatting permissions are checked
     * @param text text to parse; null produces an empty component
     * @param basePermission permission prefix, or null to keep all styles
     * @return parsed component with permitted styles
     */
    public static Component formatComponent(CommandSender sender, @Nullable String text, String basePermission) {
        return formatText(sender, UtilsString.fix(legacyHexToMiniMessage(text), null, true), basePermission);
    }

    /**
     * Preserves eligible MiniMessage templates for evaluation when an item is given.
     * <p>Deferred templates are stored as literal text in a component when the sender
     * has the hexadecimal color permission (or the permission prefix is null).
     * Other text is parsed and filtered immediately.
     *
     * @param sender sender whose formatting permissions are checked
     * @param text item name or lore template; may be null
     * @param basePermission permission prefix, or null to bypass style checks
     * @return literal template or formatted component; empty when text is null
     * @see #isDeferredItemTemplate(String)
     * @see #serializeItemTemplate(Component)
     */
    public static Component formatItemTemplate(CommandSender sender, @Nullable String text, String basePermission) {
        if (text == null) {
            return Component.empty();
        }

        // These tags generate arbitrary RGB colors, so deferring them requires
        // the same hexa-color permission that the regular formatter enforces.
        if (isDeferredItemTemplate(text)
                && (basePermission == null || sender.hasPermission(basePermission + ".color.hexa"))) {
            return Component.text(text);
        }
        return formatComponent(sender, text, basePermission);
    }

    /**
     * Obtains plain text for validation, parsing eligible deferred templates first.
     *
     * @param sender sender whose formatting permissions are checked
     * @param component formatted text or literal item template
     * @param basePermission permission prefix, or null to bypass style checks
     * @return plain text without component styles or interaction events
     */
    public static String getPlainTextItemTemplate(CommandSender sender, Component component, String basePermission) {
        if (component instanceof TextComponent text
                && isDeferredItemTemplate(text.content())
                && (basePermission == null || sender.hasPermission(basePermission + ".color.hexa"))) {
            return getPlainText(formatComponent(sender, text.content(), basePermission));
        }
        return getPlainText(formatText(sender, component, basePermission));
    }

    /**
     * Serializes item text while preserving deferred MiniMessage markup.
     * Known long style tags are shortened and redundant style transitions removed.
     *
     * @param component formatted text or a literal deferred template
     * @return compact MiniMessage template suitable for storage
     */
    public static String serializeItemTemplate(Component component) {
        if (component instanceof TextComponent text && isDeferredItemTemplate(text.content())) {
            return compactMiniMessage(text.content());
        }
        return compactMiniMessage(MiniMessage.miniMessage().serialize(component));
    }

    /** Shortens known MiniMessage tags using equivalent aliases; unknown tags remain unchanged. */
    private static String compactMiniMessage(String text) {
        Matcher styleMatcher = MINIMESSAGE_LONG_STYLE_TAG.matcher(text);
        StringBuilder compact = new StringBuilder(text.length());
        while (styleMatcher.find()) {
            String alias = switch (styleMatcher.group(2).toLowerCase(Locale.ROOT)) {
                case "bold" -> "b";
                case "italic" -> "i";
                case "underlined" -> "u";
                case "strikethrough" -> "st";
                case "obfuscated" -> "obf";
                default -> null;
            };
            String replacement = alias == null
                    ? styleMatcher.group()
                    : "<" + (styleMatcher.group(1) == null ? "" : styleMatcher.group(1)) + alias;
            styleMatcher.appendReplacement(compact, Matcher.quoteReplacement(replacement));
        }
        styleMatcher.appendTail(compact);

        String result = compact.toString();
        String previous;
        do {
            previous = result;
            result = MINIMESSAGE_REDUNDANT_TAG_TRANSITION.matcher(result).replaceAll("");
        } while (!result.equals(previous));
        return result;
    }

    /**
     * Detects text that must retain dynamic MiniMessage color or head tags.
     * A transition tag always qualifies; rainbow, gradient, pride and head tags
     * qualify when the text contains at least two percent signs.
     *
     * @param text non-null template to inspect
     * @return true when the template matches the deferred-format heuristic
     */
    public static boolean isDeferredItemTemplate(String text) {
        String lowerCase = text.toLowerCase(Locale.ROOT);
        return lowerCase.contains("<transition")
                || (countCharacters(text, '%') >= 2
                && (lowerCase.contains("<rainbow")
                || lowerCase.contains("<gradient")
                || lowerCase.contains("<pride")
                || lowerCase.contains("<head")));
    }

    /**
     * Checks the root text content for a deferred item template.
     * Child components are not searched.
     *
     * @param component component to inspect; may be null
     * @return true only for a text component whose root content is a deferred template
     */
    public static boolean isDeferredItemTemplate(Component component) {
        return component instanceof TextComponent text && isDeferredItemTemplate(text.content());
    }

    /**
     * Recursively removes colors and enabled decorations the sender cannot use.
     * <p>Named colors use {@code .color.<name>}, RGB colors use {@code .color.hexa},
     * and decorations use {@code .format.<name>} below the supplied prefix.
     * Click and hover events are retained; this is not an event sanitizer.
     *
     * @param sender sender whose permissions are checked
     * @param text component to filter; may be null
     * @param basePermission permission prefix, or null to leave styles unchanged
     * @return filtered component, or an empty component when text is null
     */
    public static Component formatText(CommandSender sender, @Nullable Component text, String basePermission) {
        if (text == null || basePermission == null) {
            return text == null ? Component.empty() : text;
        }

        TextColor color = text.color();
        if (color != null) {
            String colorName = color instanceof NamedTextColor named ? NamedTextColor.NAMES.key(named) : null;
            String colorPermission = colorName == null ? "hexa" : colorName;
            if (!sender.hasPermission(basePermission + ".color." + colorPermission)) {
                text = text.color(null);
            }
        }

        for (TextDecoration decoration : TextDecoration.values()) {
            if (text.decoration(decoration) != TextDecoration.State.TRUE) {
                continue;
            }
            String permissionName = switch (decoration) {
                case OBFUSCATED -> "magic";
                case BOLD -> "bold";
                case STRIKETHROUGH -> "strikethrough";
                case UNDERLINED -> "underline";
                case ITALIC -> "italic";
            };
            if (!sender.hasPermission(basePermission + ".format." + permissionName)) {
                text = text.decoration(decoration, TextDecoration.State.NOT_SET);
            }
        }

        List<Component> children = text.children().stream()
                .map(child -> formatText(sender, child, basePermission))
                .toList();
        return text.children(children);
    }

    /**
     * Serializes a component as plain text, discarding formatting and events.
     *
     * @param component non-null component to serialize
     * @return plain text representation
     */
    public static String getPlainText(Component component) {
        return PlainTextComponentSerializer.plainText().serialize(component);
    }

    public static boolean isAllowedRenameItem(CommandSender sender, Material type) {
        if (sender.hasPermission("itemedit.bypass.rename_type_restriction")) {
            return true;
        }

        List<String> values = ItemEdit.get().getConfig().getStringList("blocked.type-blocked-rename");
        if (values.isEmpty()) {
            return true;
        }
        String id = type.name();
        for (String name : values)
            if (id.equalsIgnoreCase(name)) {
                ItemEdit.get().getTranslator().send(sender, "blocked-by-type-restriction",
                        "%prefix%", ItemEdit.get().getTranslator().translateOrEmptyRaw(sender, "generic.help.prefix"));
                return false;
            }
        return true;
    }

    /**
     * @param color color
     * @return An ItemStack of selected Dye
     */
    public static ItemStack getDyeItemFromColor(DyeColor color) {
        return new ItemStack(Material.valueOf(color.name() + "_DYE"));
    }

    /**
     * @param color color
     * @return An ItemStack of selected Dyed wool
     */
    public static Material getBannerItemFromColor(DyeColor color) {
        return Material.valueOf(color.name() + "_BANNER");
    }

    public static DyeColor getColorFromBanner(ItemStack banner) {
        String name = banner.getType().name();
        return DyeColor.valueOf(name.substring(0, name.length() - 7));
    }

    public static boolean isAllowedChangeLore(CommandSender sender, Material type) {
        if (sender.hasPermission("itemedit.bypass.lore_type_restriction")) {
            return true;
        }

        List<String> values = ItemEdit.get().getConfig().getStringList("blocked.type-blocked-lore");
        if (values.isEmpty())
            return true;
        String id = type.name();
        for (String name : values)
            if (id.equalsIgnoreCase(name)) {
                ItemEdit.get().getTranslator().send(sender, "blocked-by-type-restriction-lore",
                        "%prefix%", ItemEdit.get().getTranslator().translateOrEmptyRaw(sender, "generic.help.prefix"));
                return false;
            }
        return true;
    }

    /**
     * Wraps MiniMessage text in a click event that suggests a command in chat.
     * The visible text is treated as markup, not escaped literal content.
     *
     * @param text MiniMessage text to wrap
     * @param command event value; null or empty leaves the text unchanged
     * @return MiniMessage markup containing the event, or the original text
     */
    public static String asSuggestCommand(String text, @Nullable String command) {
        if (command == null || command.isEmpty()) {
            return text;
        }
        return "<click:suggest_command:'" + command.replace("'", "''") + "'>" + text + "</click>";
    }

    /**
     * Attaches a click event that suggests a command in chat, without parsing the component text.
     *
     * @param text component to decorate; null is treated as empty
     * @param command event value; null or empty does not attach an event
     * @return component with the event, or the unchanged component
     */
    public static Component asSuggestCommand(@Nullable Component text, @Nullable String command) {
        if (text == null) {
            return Component.empty();
        }
        if (command == null || command.isEmpty()) {
            return text;
        }
        return text.clickEvent(ClickEvent.suggestCommand(command));
    }

    /**
     * Wraps MiniMessage text in a click event that runs a command.
     * The visible text is treated as markup, not escaped literal content.
     *
     * @param text MiniMessage text to wrap
     * @param command event value; null or empty leaves the text unchanged
     * @return MiniMessage markup containing the event, or the original text
     */
    public static String asExecuteCommand(String text, @Nullable String command) {
        if (command == null || command.isEmpty()) {
            return text;
        }
        return "<click:run_command:'" + command.replace("'", "''") + "'>" + text + "</click>";
    }

    /**
     * Attaches a click event that runs a command, without parsing the component text.
     *
     * @param text component to decorate; null is treated as empty
     * @param command event value; null or empty does not attach an event
     * @return component with the event, or the unchanged component
     */
    public static Component asExecuteCommand(@Nullable Component text, @Nullable String command) {
        text = text == null ? Component.empty() : text;
        return command == null || command.isEmpty() ? text : text.clickEvent(ClickEvent.runCommand(command));
    }

    /**
     * Wraps MiniMessage text in a click event that copies text to the clipboard.
     * The visible text is treated as markup, not escaped literal content.
     *
     * @param text MiniMessage text to wrap
     * @param copied event value; null or empty leaves the text unchanged
     * @return MiniMessage markup containing the event, or the original text
     */
    public static String asCopyToClipboard(String text, @Nullable String copied) {
        if (copied == null || copied.isEmpty()) {
            return text;
        }
        return "<click:copy_to_clipboard:'" + copied.replace("'", "''") + "'>" + text + "</click>";
    }

    /**
     * Attaches a click event that copies text to the clipboard, without parsing the component text.
     *
     * @param text component to decorate; null is treated as empty
     * @param copied event value; null or empty does not attach an event
     * @return component with the event, or the unchanged component
     */
    public static Component asCopyToClipboard(@Nullable Component text, @Nullable String copied) {
        text = text == null ? Component.empty() : text;
        return copied == null || copied.isEmpty() ? text : text.clickEvent(ClickEvent.copyToClipboard(copied));
    }

    /**
     * Wraps MiniMessage text in a click event that opens a URL.
     * The visible text is treated as markup, not escaped literal content.
     *
     * @param text MiniMessage text to wrap
     * @param url event value; null or empty leaves the text unchanged
     * @return MiniMessage markup containing the event, or the original text
     */
    public static String asOpenUrl(String text, @Nullable String url) {
        if (url == null || url.isEmpty()) {
            return text;
        }
        return "<click:open_url:'" + url.replace("'", "''") + "'>" + text + "</click>";
    }

    /**
     * Attaches a click event that opens a URL, without parsing the component text.
     *
     * @param text component to decorate; null is treated as empty
     * @param url event value; null or empty does not attach an event
     * @return component with the event, or the unchanged component
     */
    public static Component asOpenUrl(@Nullable Component text, @Nullable String url) {
        text = text == null ? Component.empty() : text;
        return url == null || url.isEmpty() ? text : text.clickEvent(ClickEvent.openUrl(url));
    }

    /**
     * Adds a show-text hover event.
     *
     * @param text visible MiniMessage markup
     * @param hover MiniMessage hover text; null or empty leaves the visible text unchanged
     * @return MiniMessage markup carrying the hover event
     */
    public static String asHover(String text, @Nullable String hover) {
        if (hover == null || hover.isEmpty()) {
            return text;
        }
        return "<hover:show_text:'" + hover.replace("'", "''") + "'>" + text + "</hover>";
    }

    /**
     * Adds a show-text hover event.
     *
     * @param text visible MiniMessage markup
     * @param hover hover component; null leaves the visible text unchanged
     * @return MiniMessage markup carrying the hover event
     */
    public static String asHover(String text, @Nullable Component hover) {
        if (hover == null) {
            return text;
        }
        return asHover(text, MiniMessage.miniMessage().serialize(hover));
    }

    /**
     * Adds a show-text hover event.
     *
     * @param text visible component; null is treated as empty
     * @param hover hover component; null leaves the visible component unchanged
     * @return component carrying the hover event
     */
    public static Component asHover(@Nullable Component text, @Nullable Component hover) {
        text = text == null ? Component.empty() : text;
        return hover == null ? text : text.hoverEvent(HoverEvent.showText(hover));
    }

    /**
     * Adds a show-text hover event.
     *
     * @param text visible component; null is treated as empty
     * @param hover MiniMessage hover text; null or empty leaves the visible component unchanged
     * @return component carrying the hover event
     */
    public static Component asHover(@Nullable Component text, @Nullable String hover) {
        text = text == null ? Component.empty() : text;
        return hover == null || hover.isEmpty()
                ? text
                : asHover(text, MiniMessage.miniMessage().deserialize(hover));
    }

    /**
     * Adds a show-text hover event.
     *
     * @param text visible component; null is treated as empty
     * @param hover hover lines joined with newlines; null or empty leaves the visible component unchanged
     * @return component carrying the hover event
     */
    public static Component asHover(@Nullable Component text, @Nullable List<Component> hover) {
        text = text == null ? Component.empty() : text;
        return hover == null || hover.isEmpty()
                ? text
                : asHover(text, Component.join(JoinConfiguration.newlines(), hover));
    }

    /**
     * Adds a show-text hover event.
     *
     * @param text visible MiniMessage markup
     * @param hover MiniMessage hover lines joined with newlines; null or empty leaves the visible text unchanged
     * @return MiniMessage markup carrying the hover event
     */
    public static String asHover(String text, @Nullable List<String> hover) {
        if (hover == null || hover.isEmpty()) {
            return text;
        }
        return asHover(text, String.join("\n", hover));
    }

    private static int countCharacters(String text, char character) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == character) {
                count++;
            }
        }
        return count;
    }

    private static @Nullable String legacyHexToMiniMessage(@Nullable String text) {
        if (text == null) {
            return null;
        }
        String normalized = LEGACY_HEX_COLOR.matcher(text).replaceAll("<#$1>");
        Matcher matcher = LEGACY_REPEATED_HEX_COLOR.matcher(normalized);
        StringBuilder result = new StringBuilder();
        while (matcher.find()) {
            String hex = matcher.group().substring(2).replaceAll("[&§]", "");
            matcher.appendReplacement(result, Matcher.quoteReplacement("<#" + hex + ">"));
        }
        matcher.appendTail(result);
        return result.toString();
    }
}
