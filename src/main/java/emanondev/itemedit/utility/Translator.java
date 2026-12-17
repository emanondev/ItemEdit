package emanondev.itemedit.utility;

import emanondev.itemedit.APlugin;
import emanondev.itemedit.Util;
import emanondev.itemedit.UtilsString;
import emanondev.itemedit.YMLConfig;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves localized messages and parses them as Adventure components.
 * <p>When multilingual support is enabled, player locales are tried in order:
 * full locale, language-only locale, then the configured default. Other senders
 * use the default locale. Files and fallback chains are cached until reload.
 * Holder substitutions occur before MiniMessage parsing.
 */
public class Translator {

    private final Map<String, List<YMLConfig>> fallbackList =
            VersionUtils.hasFoliaAPI() ? new ConcurrentHashMap<>() : new HashMap<>();
    private final Map<String, YMLConfig> configurations =
            VersionUtils.hasFoliaAPI() ? new ConcurrentHashMap<>() : new HashMap<>();
    @Getter
    private final APlugin plugin;
    @Getter
    private boolean useMultiLanguage;
    @Getter
    private String defaultLocale;
    @Getter
    private boolean logMissingMessages;

    /**
     * Creates a translator using the plugin's language settings.
     * Language files are loaded lazily when a message is requested.
     *
     * @param plugin owner of the settings and language resources
     */
    public Translator(APlugin plugin) {
        this.plugin = plugin;
        this.useMultiLanguage = plugin.getConfig().getBoolean("language.use_multilanguage", true);
        this.defaultLocale = plugin.getConfig().getString("language.default_language", "en");
        logMissingMessages = plugin.getConfig().getBoolean("language.log_missing_messages", true);
    }

    /**
     * Refreshes language settings and clears cached files and fallback chains.
     * Subsequent translations reload the required language files.
     */
    public void reload() {
        this.useMultiLanguage = plugin.getConfig().getBoolean("language.use_multilanguage", true);
        this.defaultLocale = plugin.getConfig().getString("language.default_language", "en");
        logMissingMessages = plugin.getConfig().getBoolean("language.log_missing_messages", true);
        fallbackList.clear();
        configurations.clear();
    }

    /**
     * Returns independently parsed lines, or an empty list if the path is missing.
     * A YAML string is accepted as well as a list of strings.
     *
     * @param target recipient used to select the locale and PlaceholderAPI context
     * @param path full language-file path
     * @param holders alternating literal search strings and replacement values
     * @return translated lines, never null
     * @throws IllegalArgumentException if holders has an odd length
     */
    public List<Component> translateList(CommandSender target, String path, String... holders) {
        return translateList(target, path, true, holders);
    }

    /**
     * Returns independently parsed lines, or an empty list if the path is missing.
     * A YAML string is accepted as well as a list of strings.
     *
     * @param target recipient used to select the locale and PlaceholderAPI context
     * @param path full language-file path
     * @param placeholderApi whether to evaluate PlaceholderAPI for player recipients
     * @param holders alternating literal search strings and replacement values
     * @return translated lines, never null
     * @throws IllegalArgumentException if holders has an odd length
     */
    @SuppressWarnings("unchecked")
    public List<Component> translateList(CommandSender target, String path, boolean placeholderApi, String... holders) {
        String locale = isUseMultiLanguage()
                && target instanceof Player ?
                ((Player) target).getLocale() : null;
        if (locale == null) {
            locale = getDefaultLocale();
        }
        List<YMLConfig> locales = getLocaleFiles(locale);
        List<String> message = null;
        for (YMLConfig file : locales) {
            Object obj = file.get(path, null);
            if (obj instanceof String) {
                message = List.of((String) obj);
                break;
            }
            try {
                if (obj instanceof List) {
                    message = (List<String>) obj;
                    break;
                }
            } catch (Exception ignored) {
            }
            if (logMissingMessages) {
                getPlugin().log("Missing language messages at: '" + path + "' for " + file.getFileName());
            }
        }
        if (message == null) {
            return List.of();
        }
        return UtilsString.fix(message, placeholderApi && target instanceof Player ? ((Player) target) : null, true, holders);
    }

    /**
     * Returns a parsed message, or null if the path is missing.
     * A YAML string is accepted as well as a list of strings. List entries are joined with newlines.
     *
     * @param target recipient used to select the locale and PlaceholderAPI context
     * @param path full language-file path
     * @param holders alternating literal search strings and replacement values
     * @return translated component, or null when no fallback supplies the path
     * @throws IllegalArgumentException if holders has an odd length
     */
    public Component translate(CommandSender target, String path, String... holders) {
        return translate(target, path, true, holders);
    }

    /**
     * Returns a parsed message, or null if the path is missing.
     * A YAML string is accepted as well as a list of strings. List entries are joined with newlines.
     *
     * @param target recipient used to select the locale and PlaceholderAPI context
     * @param path full language-file path
     * @param placeholderApi whether to evaluate PlaceholderAPI for player recipients
     * @param holders alternating literal search strings and replacement values
     * @return translated component, or null when no fallback supplies the path
     * @throws IllegalArgumentException if holders has an odd length
     */
    public Component translate(CommandSender target, String path, boolean placeholderApi, String... holders) {
        String locale = isUseMultiLanguage()
                && target instanceof Player player ?
                (player.locale().toString()).toLowerCase(Locale.ENGLISH) : null;
        if (locale == null) {
            locale = getDefaultLocale();
        }
        List<YMLConfig> locales = getLocaleFiles(locale);
        String message = null;
        for (YMLConfig file : locales) {
            Object obj = file.get(path, null);
            if (obj instanceof String) {
                message = (String) obj;
                break;
            }
            try {
                if (obj instanceof List) {
                    @SuppressWarnings("unchecked")
                    List<String> values = (List<String>) obj;
                    message = String.join("\n", values);
                    break;
                }
            } catch (Exception ignored) {
            }
            if (logMissingMessages) {
                getPlugin().log("Missing language messages at: '" + path + "' for " + file.getFileName());
            }
        }
        if (message == null) {
            return null;
        }
        return UtilsString.fix(message, placeholderApi && target instanceof Player ? ((Player) target) : null, true, holders);
    }

    /**
     * Reads localized markup and replaces holders without parsing MiniMessage.
     * Despite the method name, a missing path returns null. PlaceholderAPI is not
     * processed; the recipient is used only to choose the locale.
     *
     * @param target recipient used to select the locale
     * @param path full language-file path
     * @param holders alternating literal search strings and replacement values
     * @return substituted markup, or null if no fallback supplies the path
     * @throws IllegalArgumentException if holders has an odd length
     */
    public String translateOrEmptyRaw(CommandSender target, String path, String... holders) {
        String locale = isUseMultiLanguage()
                && target instanceof Player player ?
                (player.locale().toString()).toLowerCase(Locale.ENGLISH) : null;
        if (locale == null) {
            locale = getDefaultLocale();
        }
        List<YMLConfig> locales = getLocaleFiles(locale);
        String message = null;
        for (YMLConfig file : locales) {
            Object obj = file.get(path, null);
            if (obj instanceof String) {
                message = (String) obj;
                break;
            }
            try {
                if (obj instanceof List) {
                    @SuppressWarnings("unchecked")
                    List<String> values = (List<String>) obj;
                    message = String.join("\n", values);
                    break;
                }
            } catch (Exception ignored) {
            }
            if (logMissingMessages) {
                getPlugin().log("Missing language messages at: '" + path + "' for " + file.getFileName());
            }
        }
        if (message == null) {
            return null;
        }
        return UtilsString.fixToString(message, null, false, holders);
    }

    /**
     * Returns a parsed message, or an empty component if the path is missing.
     * A YAML string is accepted as well as a list of strings. List entries are joined with newlines.
     *
     * @param target recipient used to select the locale and PlaceholderAPI context
     * @param path full language-file path
     * @param holders alternating literal search strings and replacement values
     * @return translated component, never null
     * @throws IllegalArgumentException if holders has an odd length
     */
    public Component translateOrEmpty(CommandSender target, String path, String... holders) {
        return translateOrEmpty(target, path, true, holders);
    }

    /**
     * Returns a parsed message, or an empty component if the path is missing.
     * A YAML string is accepted as well as a list of strings. List entries are joined with newlines.
     *
     * @param target recipient used to select the locale and PlaceholderAPI context
     * @param path full language-file path
     * @param placeholderApi whether to evaluate PlaceholderAPI for player recipients
     * @param holders alternating literal search strings and replacement values
     * @return translated component, never null
     * @throws IllegalArgumentException if holders has an odd length
     */
    public Component translateOrEmpty(CommandSender target, String path, boolean placeholderApi, String... holders) {
        Component result = translate(target, path, placeholderApi, holders);
        if (result == null) {
            return Component.empty();
        }
        return result;
    }

    /**
     * Translates and sends a message, ignoring missing or non-renderable content.
     *
     * @param target recipient and locale/PlaceholderAPI context
     * @param path full language-file path
     * @param holders alternating literal search strings and replacement values
     */
    public void send(CommandSender target, String path, String... holders) {
        Util.sendComponent(target, translate(target, path, holders));
    }

    private List<YMLConfig> getLocaleFiles(String fullLocale) {
        fullLocale = fullLocale.toLowerCase();
        if (fallbackList.containsKey(fullLocale)) {
            return fallbackList.get(fullLocale);
        }
        List<YMLConfig> configs = new ArrayList<>();
        List<String> locales = loadLocales(fullLocale);
        for (int i = 0; i < locales.size(); i++) {
            YMLConfig conf = loadFile(locales.get(i), i == locales.size() - 1);
            if (conf != null) {
                configs.add(conf);
            }
        }
        fallbackList.put(fullLocale, configs);
        return configs;
    }

    private List<String> loadLocales(String fullLocale) {
        List<String> locales = new ArrayList<>();
        if (fullLocale.matches("^[A-Za-z0-9_]+$")) {
            locales.add(fullLocale);

            if (fullLocale.contains("_")) {
                locales.add(fullLocale.split("_")[0]);
            }
        }
        if (!locales.contains(getDefaultLocale())) {
            locales.add(getDefaultLocale());
        }
        return locales;
    }

    private YMLConfig loadFile(String locale, boolean forced) {
        locale = locale.toLowerCase(Locale.ENGLISH);
        if (configurations.containsKey(locale)) {
            return configurations.get(locale);
        }
        String fileName = "languages" + File.separator + locale + ".yml";
        if (forced
                || new File(plugin.getDataFolder(), fileName).exists()
                || plugin.getResource("languages/" + locale + ".yml") != null) {
            YMLConfig conf = new YMLConfig(plugin, fileName);
            configurations.put(locale, conf);
            return conf;
        }
        return null;
    }
}
