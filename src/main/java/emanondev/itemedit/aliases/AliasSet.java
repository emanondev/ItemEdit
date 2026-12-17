package emanondev.itemedit.aliases;

import emanondev.itemedit.APlugin;
import emanondev.itemedit.YMLConfig;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * File-backed alias set stored in the owning plugin's {@code aliases.yml}.
 * <p>Reload normalizes aliases to lowercase and replaces spaces with underscores.
 * Duplicate labels receive a numeric suffix; generated or repaired values are
 * saved to disk. New subclasses should provide a stable {@code getPathName}
 * implementation and retain the legacy {@code getName} override required by this API.
 *
 * @param <T> type of values represented by the aliases
 */
@Slf4j
public abstract class AliasSet<T> implements IAliasSet<T> {
    @Getter
    private final String id;
    private final HashMap<String, T> map = new HashMap<>();
    @Getter
    private final APlugin plugin;
    private final YMLConfig config;

    /**
     * Creates an alias set without loading its mappings.
     *
     * @param id configuration section identifier, normalized to lowercase
     * @param plugin owner of the alias configuration
     * @see #reload()
     */
    public AliasSet(String id, @NotNull APlugin plugin) {
        this.id = id.toLowerCase(Locale.ENGLISH);
        this.plugin = plugin;
        this.config = plugin.getConfig("aliases.yml");
    }

    /**
     * Rebuilds the alias map from the current values and saves missing or repaired labels.
     * Previous mappings are discarded before reading the configuration.
     */
    public void reload() {
        map.clear();
        for (T value : getValues()) {
            String path = this.id + "." + getPathName(value);
            String val = config.getString(path, null);
            boolean ok = true;
            if (val == null || val.isEmpty()) {
                val = getDefaultName(value);
                ok = false;
            }
            if (val == null) {
                NullPointerException e = new NullPointerException(value == null ? "null value"
                        : value + " of " + value.getClass().getSimpleName() + " has null name");
                log.warn(e.getMessage(), e);
                continue;
            }
            if (val.contains(" ") || !val.equals(val.toLowerCase(Locale.ENGLISH))) {
                val = val.toLowerCase(Locale.ENGLISH).replace(" ", "_");
                ok = false;
            }
            if (map.containsKey(val)) {
                int index = 1;
                while (map.containsKey(val + index)) {
                    index++;
                }
                val = val + index;
                ok = false;
            }
            map.put(val, value);
            if (!ok) {
                config.set(path, val);
                config.save();
            }
        }
    }

    /**
     * Uses the configuration-path suffix as the default alias label.
     *
     * @param value value to name
     * @return default label
     * @see #getPathName(Object)
     */
    public String getDefaultName(T value) {
        return getPathName(value);
    }

    /**
     * Supplies the legacy name required by older subclasses.
     *
     * @param value value to name
     * @return legacy name
     * @deprecated Override {@link #getPathName(Object)} and, when needed,
     * {@link #getDefaultName(Object)}; retain this method as a compatibility bridge.
     */
    @Deprecated
    public abstract String getName(T value);

    /**
     * Delegates to the legacy name method unless a subclass supplies a stable key.
     *
     * @param value value whose key is requested
     * @return configuration-path suffix
     * @see #getDefaultName(Object)
     */
    public String getPathName(T value) {
        return getName(value);
    }

    public abstract Collection<T> getValues();

    /**
     * Returns a new list of configured aliases in unspecified order.
     *
     * @return alias labels; modifying the list does not change the mappings
     */
    public List<String> getAliases() {
        return new ArrayList<>(map.keySet());
    }

    /**
     * Resolves an alias using a lowercase lookup.
     *
     * @param alias non-null configured alias
     * @return associated value, or null if unknown
     */
    public @Nullable T convertAlias(String alias) {
        return map.get(alias.toLowerCase(Locale.ENGLISH));
    }

    /**
     * Finds the configured alias whose value is equal to the supplied value.
     *
     * @param value value to look up
     * @return configured alias, or null if the value has no mapping
     */
    public @Nullable String convertValue(T value) {
        for (Map.Entry<String, T> entry : map.entrySet()) {
            if (Objects.equals(entry.getValue(), value)) {
                return entry.getKey();
            }
        }
        return null;
    }

    /**
     * Assigns a normalized alias and saves it to the configuration file.
     * The requested alias must not already be present in the map.
     *
     * @param alias new non-empty alias; spaces are replaced with underscores
     * @param obj value to associate
     * @throws NullPointerException if alias or obj is null
     * @throws IllegalArgumentException if alias is empty or already mapped
     */
    protected void set(String alias, T obj) {
        if (obj == null || alias == null) {
            throw new NullPointerException();
        }
        if (alias.isEmpty()) {
            throw new IllegalArgumentException();
        }
        alias = alias.replace(" ", "_").toLowerCase(Locale.ENGLISH);

        String path = this.id + "." + getPathName(obj);
        if (alias.equals(config.get(path))) {
            return;
        }

        if (map.containsKey(alias)) {
            throw new IllegalArgumentException("Alias " + alias
                    + " is already used, check aliases.yml avoid using the same alias for different things");
        }

        map.remove(config.get(path)); //TODO to fix
        map.put(alias, obj);

        config.set(path, alias);
        config.save();
    }

}
