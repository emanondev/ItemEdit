package emanondev.itemedit;

import emanondev.itemedit.utility.VersionUtils;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * YAML configuration backed by a file in a plugin's data folder.
 * <p>Typed {@code load} methods may write missing or repaired values and save the
 * file immediately. Typed {@code get} methods return fallbacks without persisting
 * missing values. Message helpers return substituted strings, not parsed components;
 * their legacy {@code color} argument currently has no effect.
 * <p>Call {@link #reload()} to discard unsaved edits and {@link #save()} to persist
 * in-memory edits. Loading and saving perform synchronous file I/O.
 */
@Getter
@Slf4j
public class YMLConfig extends YamlConfiguration {

    /**
     * The plugin associated with this Config.
     */
    private final JavaPlugin plugin;
    private final File file;
    /**
     * The file path of this config. Starting from owner {@link #getPlugin() plugin} data folder.
     */
    private final String fileName;
    @Setter
    private boolean multiThreadSupport = false;

    /**
     * Constructs a new Configuration File.<br>
     * Used file is located at plugin.{@link JavaPlugin#getDataFolder()
     * getDataFolder()}/{@link YMLConfig#fixName(String) YMLConfig.fixName(name)}.<br>
     * If the plugin jar has a file on name path, that file is used to generate the
     * config file.
     *
     * @param plugin   associated plugin to grab the folder
     * @param fileName raw name of the file sub path
     * @throws NullPointerException     if name is null
     * @throws IllegalArgumentException if name is empty
     */
    public YMLConfig(@NotNull JavaPlugin plugin, @NotNull String fileName) {
        this.plugin = plugin;
        fileName = fixName(fileName);
        this.fileName = fileName;
        this.file = new File(plugin.getDataFolder(), fileName);
        reload();
        if (VersionUtils.hasFoliaAPI()) {
            multiThreadSupport = true;
        }
    }

    /**
     * Fix the given name for a yaml file name
     *
     * @param name the raw name of the file with or without .yml
     * @return fixed name
     * @throws NullPointerException     if name is null
     * @throws IllegalArgumentException if name is empty
     */
    public static String fixName(@NotNull String name) {
        if (name.isEmpty())
            throw new IllegalArgumentException("YAML file must have a name!");
        if (!name.endsWith(".yml"))
            name += ".yml";
        return name;
    }

    /**
     * Reload config object in RAM to that of the file.<br>
     * Lose any unsaved changes.<br>
     *
     * @return true if file existed
     */
    public boolean reload() {
        boolean existed = file.exists();
        if (!file.exists()) {
            if (!file.getParentFile().exists())  // Create parent folders if they don't exist
                if (!file.getParentFile().mkdirs()) {
                    log.warn("unable to create parent folder", new Exception());
                }

            if (plugin.getResource(fileName.replace('\\', '/')) != null) {
                plugin.saveResource(fileName, true); // Save the one from the JAR if possible
            } else
                try {
                    if (!file.createNewFile())
                        log.warn("unable to create file", new Exception());
                } // Create a blank file if there's not one to copy from the JAR
                catch (IOException e) {
                    log.warn(e.getMessage(), e);
                }
        }
        try {
            this.load(file);
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
        }
        InputStream resource = plugin.getResource(fileName.replace('\\', '/'));
        if (resource != null)
            // Set up defaults in case their config is broken.
            this.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(resource, StandardCharsets.UTF_8)));

        return existed;
    }

    /**
     * Save the config object in RAM to the file.<br>
     * Overwrites any changes that the configurator has made to the file unless
     * {@link #reload()} has been called since.
     */
    public void save() {
        try {
            this.save(file);
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
        }
    }

    /**
     * Gets a set of sub keys at path.
     *
     * @param path yaml path on file
     * @return sub-keys at selected path
     */
    public @NotNull Set<String> getKeys(@NotNull String path) {
        ConfigurationSection section = this.getConfigurationSection(path);
        if (section == null)
            return new LinkedHashSet<>();
        else
            return section.getKeys(false);
    }

    /**
     * Reads a typed value and persists a fallback when the value is missing or invalid.
     * For a missing value, a compatible bundled-resource default is preferred to
     * {@code def}. Wrongly typed values are replaced with {@code def}.
     *
     * @param <T> requested value type
     * @param path configuration path
     * @param def fallback; a null fallback may return null or remove an invalid entry
     * @param clazz runtime type used to validate the value
     * @return compatible value or fallback
     * @see #get(String, Object, Class)
     */
    @SuppressWarnings("unchecked")
    @Contract("_, !null, _ -> !null")
    public <T> T load(String path, T def, Class<T> clazz) {
        Object value = get(path, null);
        if (value == null) {
            value = this.getDefaults() == null ? null : this.getDefaults().get(path);
            if (value == null) {
                if (def == null)
                    return null;
                else {
                    set(path, def);
                    save();
                    return def;
                }
            }
            if (!clazz.isInstance(value)) {
                set(path, def);
                save();
                return def;
            }
            set(path, value);
            save();
            return (T) value;
        }
        if (!clazz.isInstance(value)) {
            set(path, def);
            save();
            return def;
        }
        return (T) value;
    }

    /**
     * Reads a typed value without persisting a fallback.
     *
     * @param <T> requested value type
     * @param path configuration path
     * @param def fallback for a missing or wrongly typed value; may be null
     * @param clazz runtime type used to validate the value
     * @return compatible value or fallback
     * @see #load(String, Object, Class)
     */
    @SuppressWarnings("unchecked")
    @Contract("_, !null, _ -> !null")
    public <T> T get(String path, T def, Class<T> clazz) {
        Object value = get(path);
        if (value == null) {
            return def;
        }
        if (!clazz.isInstance(value)) {
            return def;
        }
        return (T) value;
    }

    /**
     * Loads a number converted to double precision, persisting a default when necessary.
     *
     *
     * @param path configuration path
     * @param def fallback value; may be null
     * @return loaded value or fallback; may be null
     * @see #load(String, Object, Class)
     */
    @Contract("_, !null -> !null")
    public @Nullable Double loadDouble(@NotNull String path, @Nullable Double def) {
        Number val = load(path, def, Number.class);
        return val == null ? null : val.doubleValue();
    }

    /**
     * Loads a boolean, persisting a default when necessary.
     *
     *
     * @param path configuration path
     * @param def fallback value; may be null
     * @return loaded value or fallback; may be null
     * @see #load(String, Object, Class)
     */
    @Contract("_, !null -> !null")
    public @Nullable Boolean loadBoolean(@NotNull String path, @Nullable Boolean def) {
        return load(path, def, Boolean.class);
    }

    /**
     * Loads an integer with the legacy zero-for-null behavior.
     *
     * @param path configuration path
     * @param def fallback value; may be null
     * @return loaded integer, or zero when no value is available
     * @deprecated Use {@link #loadInteger(String, Integer)} to retain nullable results.
     */
    @Deprecated
    public int loadInt(@NotNull String path, @Nullable Integer def) {
        Number val = load(path, def, Number.class);
        return val == null ? 0 : val.intValue();
    }

    /**
     * Loads a number converted to an integer, persisting a default when necessary.
     *
     *
     * @param path configuration path
     * @param def fallback value; may be null
     * @return loaded value or fallback; may be null
     * @see #load(String, Object, Class)
     */
    @Contract("_, !null -> !null")
    public @Nullable Integer loadInteger(@NotNull String path, @Nullable Integer def) {
        Number val = load(path, def, Number.class);
        return val == null ? null : val.intValue();
    }

    /**
     * Loads a number converted to an integer, persisting a default when necessary.
     * Despite its name, this method delegates to load and may save the file.
     *
     * @param path configuration path
     * @param def fallback value; may be null
     * @return loaded value or fallback; may be null
     * @see #load(String, Object, Class)
     */
    @Contract("_, !null -> !null")
    public @Nullable Integer getInteger(@NotNull String path, @Nullable Integer def) {
        Number val = load(path, def, Number.class);
        return val == null ? null : val.intValue();
    }

    /**
     * Loads a number converted to a long integer, persisting a default when necessary.
     *
     *
     * @param path configuration path
     * @param def fallback value; may be null
     * @return loaded value or fallback; may be null
     * @see #load(String, Object, Class)
     */
    @Contract("_, !null -> !null")
    public @Nullable Long loadLong(@NotNull String path, @Nullable Long def) {
        Number val = load(path, def, Number.class);
        return val == null ? null : val.longValue();
    }

    /**
     * Reads a message and substitutes holders without parsing MiniMessage.
     * Missing or invalid values may be persisted through load.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback text; may be null
     * @param color compatibility parameter; ignored by string substitution
     * @param args alternating search strings and replacement values
     * @return substituted text, or null if no value or fallback is available
     */
    @Contract("_, !null, _, _ -> !null")
    public @Nullable String loadMessage(@NotNull String path, @Nullable String def, boolean color, String... args) {
        return loadMessage(path, def, null, color, args);
    }

    /**
     * Reads a message and substitutes holders without parsing MiniMessage.
     * Missing or invalid values may be persisted through load.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback text; may be null
     * @param args alternating search strings and replacement values
     * @return substituted text, or null if no value or fallback is available
     */
    @Contract("_, !null, _ -> !null")
    public @Nullable String loadMessage(@NotNull String path, @Nullable String def, String... args) {
        return loadMessage(path, def, null, true, args);
    }

    /**
     * Reads a message and substitutes holders without parsing MiniMessage.
     * Missing or invalid values may be persisted through load.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback text; may be null
     * @param target PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param color compatibility parameter; ignored by string substitution
     * @param args alternating search strings and replacement values
     * @return substituted text, or null if no value or fallback is available
     */
    @Contract("_, !null, _, _, _ -> !null")
    public @Nullable String loadMessage(@NotNull String path, @Nullable String def, @Nullable Player target,
                                        boolean color, String... args) {
        setComments(path, args);
        return UtilsString.fixToString(load(path, def, String.class), target, color, args);
    }

    /**
     * Reads a message and substitutes holders without parsing MiniMessage.
     * Fallback values are not persisted.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback text; may be null
     * @param target PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param color compatibility parameter; ignored by string substitution
     * @param args alternating search strings and replacement values
     * @return substituted text, or null if no value or fallback is available
     */
    @Contract("_, !null, _, _, _ -> !null")
    public @Nullable String getMessage(@NotNull String path, @Nullable String def, @Nullable Player target,
                                       boolean color, String... args) {
        setComments(path, args);
        return UtilsString.fixToString(get(path, def, String.class), target, color, args);
    }

    /**
     * Reads a message and substitutes holders without parsing MiniMessage.
     * Fallback values are not persisted.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback text; may be null
     * @param target PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param args alternating search strings and replacement values
     * @return substituted text, or null if no value or fallback is available
     */
    @Contract("_, !null, _, _, _ -> !null")
    public @Nullable String getMessage(@NotNull String path, @Nullable String def, @Nullable Player target,
                                       String... args) {
        setComments(path, args);
        return UtilsString.fixToString(get(path, def, String.class), target, true, args);
    }

    /**
     * Reads a message and substitutes holders without parsing MiniMessage.
     * Fallback values are not persisted.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback text; may be null
     * @param color compatibility parameter; ignored by string substitution
     * @param args alternating search strings and replacement values
     * @return substituted text, or null if no value or fallback is available
     */
    @Contract("_, !null, _, _ -> !null")
    public @Nullable String getMessage(@NotNull String path, @Nullable String def, boolean color, String... args) {
        return this.getMessage(path, def, null, color, args);
    }

    /**
     * Reads a message and substitutes holders without parsing MiniMessage.
     * Fallback values are not persisted.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback text; may be null
     * @param args alternating search strings and replacement values
     * @return substituted text, or null if no value or fallback is available
     */
    @Contract("_, !null, _ -> !null")
    public @Nullable String getMessage(@NotNull String path, @Nullable String def, String... args) {
        return this.getMessage(path, def, null, true, args);
    }

    /**
     * Reads message lines and substitutes holders without parsing MiniMessage.
     * Missing or invalid values may be persisted through load.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback lines; may be null
     * @param holders alternating search strings and replacement values
     * @return substituted lines, or null if no value or fallback is available
     */
    @Contract("_, !null, _ -> !null")
    public @Nullable List<String> loadMultiMessage(@NotNull String path, @Nullable List<String> def, String... holders) {
        return loadMultiMessage(path, def, null, true, holders);
    }

    /**
     * Reads message lines and substitutes holders without parsing MiniMessage.
     * Missing or invalid values may be persisted through load.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback lines; may be null
     * @param color compatibility parameter; ignored by string substitution
     * @param holders alternating search strings and replacement values
     * @return substituted lines, or null if no value or fallback is available
     */
    @Contract("_, !null, _, _ -> !null")
    public @Nullable List<String> loadMultiMessage(@NotNull String path, @Nullable List<String> def, boolean color, String... holders) {
        return loadMultiMessage(path, def, null, color, holders);
    }

    /**
     * Reads message lines and substitutes holders without parsing MiniMessage.
     * Missing or invalid values may be persisted through load.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback lines; may be null
     * @param target PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param color compatibility parameter; ignored by string substitution
     * @param holders alternating search strings and replacement values
     * @return substituted lines, or null if no value or fallback is available
     */
    @SuppressWarnings("unchecked")
    @Contract("_, !null, _, _, _ -> !null")
    public @Nullable List<String> loadMultiMessage(@NotNull String path, @Nullable List<String> def,
                                                   @Nullable Player target, boolean color, String... holders) {
        if (holders.length > 0) {
            if (getComments(path).isEmpty()) {
                StringBuilder build = new StringBuilder();
                for (int i = 0; i < holders.length; i += 2)
                    build.append(holders[i]).append(" ");
                this.setComments(path, Collections.singletonList(build.substring(0, build.length() - 1)));
            }
        }
        try {
            return UtilsString.fixToString(load(path, def, List.class), target, color, holders);
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
            return UtilsString.fixToString(def, target, color, holders);
        }
    }

    /**
     * Reads message lines and substitutes holders without parsing MiniMessage.
     * Fallback values are not persisted.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback lines; may be null
     * @param holders alternating search strings and replacement values
     * @return substituted lines, or null if no value or fallback is available
     */
    @Contract("_, !null, _ -> !null")
    public @Nullable List<String> getMultiMessage(@NotNull String path, @Nullable List<String> def, String... holders) {
        return getMultiMessage(path, def, null, true, holders);
    }

    /**
     * Reads message lines and substitutes holders without parsing MiniMessage.
     * Fallback values are not persisted.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback lines; may be null
     * @param color compatibility parameter; ignored by string substitution
     * @param holders alternating search strings and replacement values
     * @return substituted lines, or null if no value or fallback is available
     */
    @Contract("_, !null, _, _ -> !null")
    public @Nullable List<String> getMultiMessage(@NotNull String path, @Nullable List<String> def, boolean color, String... holders) {
        return getMultiMessage(path, def, null, color, holders);
    }

    /**
     * Reads message lines and substitutes holders without parsing MiniMessage.
     * Fallback values are not persisted.
     * Available holder names may be added to in-memory YAML comments.
     *
     * @param path configuration path
     * @param def fallback lines; may be null
     * @param target PlaceholderAPI context, or null to skip PlaceholderAPI
     * @param color compatibility parameter; ignored by string substitution
     * @param holders alternating search strings and replacement values
     * @return substituted lines, or null if no value or fallback is available
     */
    @SuppressWarnings("unchecked")
    @Contract("_, !null, _, _, _ -> !null")
    public @Nullable List<String> getMultiMessage(@NotNull String path, @Nullable List<String> def,
                                                  @Nullable Player target, boolean color, String... holders) {
        if (holders.length > 0) {
            if (getComments(path).isEmpty()) {
                StringBuilder build = new StringBuilder();
                for (int i = 0; i < holders.length; i += 2)
                    build.append(holders[i]).append(" ");
                this.setComments(path, Collections.singletonList(build.substring(0, build.length() - 1)));
            }
        }
        try {
            return UtilsString.fixToString(get(path, def, List.class), target, color, holders);
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
            return UtilsString.fixToString(def, target, color, holders);
        }
    }

    /**
     * Loads an item stack, persisting a default when necessary.
     *
     *
     * @param path configuration path
     * @param def fallback value; may be null
     * @return loaded value or fallback; may be null
     * @see #load(String, Object, Class)
     */
    @Contract("_, !null -> !null")
    public @Nullable ItemStack loadItemStack(@NotNull String path, @Nullable ItemStack def) {
        return load(path, def, ItemStack.class);
    }

    /**
     * assumes that enum constants are all uppercase
     *
     * @param <T>   class of enum
     * @param path  yaml path on file
     * @param clazz class of enum
     * @param def   default value
     * @return if path lead to a string attempts return the matching Enum value, if
     * the string is empty return def
     */
    @Contract("_, !null, _ -> !null")
    public @Nullable <T extends Enum<T>> T loadEnum(@NotNull String path, @Nullable T def, @NotNull Class<T> clazz) {
        return stringToEnum(loadMessage(path, def == null ? null : def.name(), false), def, clazz, path);
    }

    @Contract("_, !null, _ -> !null")
    public @Nullable <T extends Enum<T>> T getEnum(@NotNull String path, @Nullable T def, @NotNull Class<T> clazz) {
        return stringToEnum(getString(path, def == null ? null : def.name()), def, clazz, path);
    }

    /**
     * assumes that enum constants are all uppercase null enum values contained in
     * def might be lost
     *
     * @param <T>   class of enum
     * @param path  yaml path on file
     * @param clazz class of enum
     * @param def   default value
     * @return the value found or default if none
     */
    public @NotNull <T extends Enum<T>> List<T> loadEnumList(@NotNull String path, @Nullable Collection<T> def,
                                                             @NotNull Class<T> clazz) {
        return stringListToEnumCollection(new ArrayList<>(),
                loadMultiMessage(path, enumCollectionToStringList(def), false), clazz, path);
    }

    public @NotNull <T extends Enum<T>> EnumSet<T> loadEnumSet(@NotNull String path, @Nullable Collection<T> def,
                                                               @NotNull Class<T> clazz) {
        return stringListToEnumCollection(EnumSet.noneOf(clazz),
                loadMultiMessage(path, enumCollectionToStringList(def), false), clazz, path);
    }

    @SuppressWarnings("unchecked")
    @Contract("_, !null -> !null")
    public @Nullable <T> Map<String, T> loadMap(@NotNull String path, @Nullable Map<String, T> def) {
        try {
            if (!this.contains(path)) {
                this.set(path, def);
                save();
                return def;
            }

            Map<String, Object> subMap = ((ConfigurationSection) this.get(path)).getValues(true);
            try {
                return (Map<String, T>) subMap;
            } catch (Exception ignored) {
            }

            Map<String, T> result = new LinkedHashMap<>();
            for (String key : subMap.keySet()) {
                try {
                    result.put(key, (T) subMap.get(key));
                } catch (Exception e) {
                    log.warn(e.getMessage(), e);
                }
            }
            return result;
        } catch (Exception e) {
            log.warn(e.getMessage(), e);
            return def;
        }
    }

    @Contract("_, !null -> !null")
    public @Nullable Material loadMaterial(@NotNull String path, @Nullable Material def) {
        return loadEnum(path, def, Material.class);
    }

    public @NotNull List<Material> loadMaterialList(@NotNull String path, @Nullable Collection<Material> def) {
        return loadEnumList(path, def, Material.class);
    }

    public @NotNull EnumSet<Material> loadMaterialSet(@NotNull String path, @Nullable Collection<Material> def) {
        return loadEnumSet(path, def, Material.class);
    }

    public @NotNull ItemFlag[] loadItemFlags(@NotNull String path, ItemFlag[] def) {
        return loadEnumSet(path, def == null ? null : Arrays.asList(def), ItemFlag.class).toArray(new ItemFlag[0]);
    }


    @Contract("_, !null -> !null")
    @Nullable
    public Object get(@NotNull String path, @Nullable Object def) {
        if (multiThreadSupport) {
            synchronized (this) {
                return super.get(path, def);
            }
        }
        return super.get(path, def);
    }

    public void set(@NotNull String path, @Nullable Object value) {
        if (multiThreadSupport) {
            synchronized (this) {
                super.set(path, value);
                return;
            }
        }
        super.set(path, value);
    }

    @NotNull
    public ConfigurationSection createSection(@NotNull String path) {
        if (multiThreadSupport) {
            synchronized (this) {
                return super.createSection(path);
            }
        }
        return super.createSection(path);
    }

    @NotNull
    public List<String> getComments(@NotNull String path) {
        if (multiThreadSupport) {
            synchronized (this) {
                return super.getComments(path);
            }
        }
        return super.getComments(path);
    }

    @NotNull
    public List<String> getInlineComments(@NotNull String path) {
        if (multiThreadSupport) {
            synchronized (this) {
                return super.getInlineComments(path);
            }
        }
        return super.getInlineComments(path);
    }

    public void setComments(@NotNull String path, @Nullable List<String> comments) {
        if (multiThreadSupport) {
            synchronized (this) {
                super.setComments(path, comments);
                return;
            }
        }
        super.setComments(path, comments);
    }

    public void setInlineComments(@NotNull String path, @Nullable List<String> comments) {
        if (multiThreadSupport) {
            synchronized (this) {
                super.setInlineComments(path, comments);
                return;
            }
        }
        super.setInlineComments(path, comments);
    }

    protected void mapChildrenKeys(@NotNull Set<String> output, @NotNull ConfigurationSection section, boolean deep) {
        if (multiThreadSupport) {
            synchronized (this) {
                super.mapChildrenKeys(output, section, deep);
                return;
            }
        }
        super.mapChildrenKeys(output, section, deep);
    }

    protected void mapChildrenValues(@NotNull Map<String, Object> output, @NotNull ConfigurationSection section, boolean deep) {
        if (multiThreadSupport) {
            synchronized (this) {
                super.mapChildrenValues(output, section, deep);
                return;
            }
        }
        super.mapChildrenValues(output, section, deep);
    }

    private void setComments(@NotNull String path, String[] args) {
        if (args.length > 0) {
            if (getComments(path).isEmpty()) {
                StringBuilder build = new StringBuilder();
                for (int i = 0; i < args.length; i += 2)
                    build.append(args[i]).append(" ");
                this.setComments(path, Collections.singletonList(build.substring(0, build.length() - 1)));
            }
        }
    }

    @Contract("_, !null, _, _ -> !null")
    private @Nullable <T extends Enum<T>> T stringToEnum(@Nullable String value, @Nullable T def,
                                                         @NotNull Class<T> clazz, @NotNull String errorPath) {
        try {
            if (value == null || value.isEmpty())
                return def;
            return Enum.valueOf(clazz, value);
        } catch (IllegalArgumentException e) {
            try {
                return Enum.valueOf(clazz, value.toUpperCase());
            } catch (IllegalArgumentException e2) {
                log.warn("{}; can't find value for '{}' from enum '{}', using default",
                        getError(errorPath), value, clazz.getName(), e2);
            }
        }
        return def;
    }

    @Contract("!null -> !null; null -> null")
    private <T extends Enum<T>> ArrayList<String> enumCollectionToStringList(@Nullable Collection<T> enums) {
        if (enums == null)
            return null;
        ArrayList<String> list = new ArrayList<>();
        for (T enumValue : enums)
            list.add(enumValue.name());
        return list;
    }

    private <T extends Enum<T>, K extends Collection<T>> K stringListToEnumCollection(K destination,
                                                                                      Collection<String> from, Class<T> clazz, String errPath) {
        if (from == null || from.isEmpty())
            return destination;
        for (String value : from) {
            T val = stringToEnum(value, null, clazz, errPath);
            if (val != null)
                destination.add(val);
        }
        return destination;
    }

    private @NotNull String getError(String path) {
        return "Value has wrong type or wrong value at '" + path + ":' on file " + file.getName();
    }
}
