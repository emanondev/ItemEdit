package emanondev.itemedit.aliases;

import emanondev.itemedit.APlugin;

import java.util.Collection;
import java.util.List;

/**
 * Maps configurable, case-insensitive text aliases to typed values.
 * <p>The configuration path identifies a value independently of its default label.
 * Neither the path nor the default label necessarily equals its configured alias.
 *
 * @param <T> type of value represented by an alias
 */
public interface IAliasSet<T> {

    /**
     * Returns the identifier used to group this set in the alias configuration.
     *
     * @return alias-set identifier
     */
    String getId();

    /**
     * Reloads the configured mappings for the currently available values.
     */
    void reload();

    /**
     * Returns the label used when generating a missing alias.
     * This does not look up a user's configured alias.
     *
     * @param value value whose default label is requested
     * @return default alias label
     */
    String getDefaultName(T value);

    /**
     * Provides the legacy value name used by older alias implementations.
     *
     * @param value value to name
     * @return legacy name
     * @deprecated Use {@link #getDefaultName(Object)} for a default label or
     * {@link #getPathName(Object)} for a configuration key.
     */
    @Deprecated
    String getName(T value);

    /**
     * Returns the configuration key for a value, excluding the alias-set prefix.
     *
     * @param value value whose key is requested
     * @return stable configuration-path suffix
     */
    String getPathName(T value);

    /**
     * Returns the values for which aliases can be configured.
     *
     * @return supported values
     */
    Collection<T> getValues();

    /**
     * Lists the configured aliases currently available for lookup or completion.
     *
     * @return available alias strings
     */
    List<String> getAliases();

    /**
     * Looks up a configured alias without regard to case.
     *
     * @param alias non-null alias to resolve
     * @return associated value, or null if the alias is unknown
     */
    T convertAlias(String alias);

    /**
     * Returns the plugin that owns the alias configuration.
     *
     * @return owning plugin
     */
    APlugin getPlugin();

}
