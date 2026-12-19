package emanondev.itemedit.storage;

import emanondev.itemedit.utility.ItemUtils;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Set;

/**
 * Stores shared item definitions addressed by case-insensitive identifiers.
 * Use {@link #getItem(String, Player)} to evaluate an item's recipient-dependent
 * template; {@link #getItem(String)} retrieves the stored definition.
 */
public interface ServerStorage {

    /**
     * Get ItemStack associated with given id.
     *
     * @param id unique identifier of the item, case insensitive
     * @return item associated with id
     */
    @Nullable
    ItemStack getItem(@NotNull String id);

    /**
     * Returns the display label associated with a stored item.
     * If no explicit nickname exists, implementations fall back to the item title
     * serialized as MiniMessage and then its material name.
     *
     * @param id case-insensitive item identifier
     * @return display label, or null when no item is associated with the identifier
     */
    @Nullable
    String getNick(@NotNull String id);

    /**
     * Set association for id and item for player.
     *
     * @param id   unique identifier of the item, case insensitive
     * @param item item to associate to id
     */
    void setItem(@NotNull String id,
                 @NotNull ItemStack item);

    /**
     * Sets nick value for id.
     *
     * @param id   unique identifier of the item, case insensitive
     * @param nick nick of the item,
     */
    void setNick(@NotNull String id,
                 @Nullable String nick);

    /**
     * Remove associations with id.
     *
     * @param id unique identifier of the item, case insensitive
     */
    void remove(@NotNull String id);

    /**
     * Remove all ids.
     */
    void clear();

    /**
     * Get a set of all used ids.
     *
     * @return a set of all ids saved
     */
    @NotNull
    Set<String> getIds();

    /**
     * Rejects identifiers that are null, empty, or contain spaces or periods.
     *
     * @param id identifier to validate
     * @throws IllegalArgumentException if the identifier is invalid
     */
    default void validateID(@Nullable String id) {
        if (id == null || id.contains(" ") || id.contains(".") || id.isEmpty()) {
            throw new IllegalArgumentException();
        }
    }

    /**
     * Retrieves an item and evaluates its template for a recipient.
     *
     * @param id case-insensitive item identifier
     * @param player recipient used for placeholder replacement; may be null
     * @return generated item, or null when the identifier is not stored
     */
    @Nullable
    default ItemStack getItem(@NotNull String id,
                              @Nullable Player player) {
        ItemStack item = getItem(id);
        ItemUtils.updateTemplate(item, player);
        return item;
    }

    /**
     * Returns true if the storage contains a similar item
     *
     * @param item item to check
     * @return true if the storage contains a similar item
     */
    default boolean contains(@Nullable ItemStack item) {
        return getId(item) != null;
    }

    /**
     * Returns the id of the item or null if not contained
     *
     * @param item item to check
     * @return the id of the item or null if not contained
     */
    @Nullable
    String getId(@Nullable ItemStack item);

    /**
     * Handle plugin reloads
     */
    void reload();
}
