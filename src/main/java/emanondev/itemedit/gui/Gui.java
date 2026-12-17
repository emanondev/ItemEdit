package emanondev.itemedit.gui;

import emanondev.itemedit.APlugin;
import emanondev.itemedit.YMLConfig;
import emanondev.itemedit.utility.ItemBuilder;
import emanondev.itemedit.utility.SchedulerUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * Inventory GUI contract with localized title, item and event helpers.
 * Implementations supply the inventory, its target player and the owning plugin.
 * Use {@link #openGuiNextTick(Supplier)} when changing inventories from a click handler.
 */
public interface Gui extends InventoryHolder {

    /**
     * Handles a close event routed to this GUI.
     *
     * @param event inventory close event
     */
    void onClose(InventoryCloseEvent event);

    /**
     * Handles a click event routed to this GUI.
     *
     * @param event inventory click event
     */
    void onClick(InventoryClickEvent event);

    /**
     * This event is called when the player drags an item in their cursor across the
     * inventory. The ItemStack is distributed across the slots the HumanEntity
     * dragged over. The method of distribution is described by the DragType
     * returned by <a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/event/inventory/InventoryDragEvent.html#getType--"><code>getType()</code></a>.
     * <p>
     * Canceling this event will result in none of the changes described in <a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/event/inventory/InventoryDragEvent.html#getNewItems--"><code>getNewItems()</code></a>
     * being applied to the Inventory.
     * <p>
     * Because InventoryDragEvent occurs within a modification of the Inventory, not
     * all Inventory related methods are safe to use.
     * <p>
     * The following should never be invoked by an EventHandler for
     * InventoryDragEvent using the HumanEntity or InventoryView associated with
     * this event.
     * <ul>
     * <li><a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/entity/HumanEntity.html#closeInventory--"><code>HumanEntity.closeInventory()</code></a>
     * <li><a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/entity/HumanEntity.html#openInventory-org.bukkit.inventory.Inventory-"><code>HumanEntity.openInventory(Inventory)</code></a>
     * <li><a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/entity/HumanEntity.html#openWorkbench-org.bukkit.Location-boolean-"><code>HumanEntity.openWorkbench(Location, boolean)</code></a>
     * <li><a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/entity/HumanEntity.html#openEnchanting-org.bukkit.Location-boolean-"><code>HumanEntity.openEnchanting(Location, boolean)</code></a>
     * <li><a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/inventory/InventoryView.html#close--"><code>InventoryView.close()</code></a>
     * </ul>
     * To invoke one of these methods, schedule a task using <a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/scheduler/BukkitScheduler.html#runTask-org.bukkit.plugin.Plugin-java.lang.Runnable-"><code>BukkitScheduler.runTask(Plugin, Runnable)</code></a>,
     * which will run the task on the next tick. Also be aware that this is not an
     * exhaustive list, and other methods could potentially create issues as well.
     * <p>
     * Assuming the EntityHuman associated with this event is an instance of a
     * Player, manipulating the MaxStackSize or contents of an Inventory will
     * require an Invocation of <a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/entity/Player.html#updateInventory--"><code>Player.updateInventory()</code></a>.
     * <p>
     * Any modifications to slots that are modified by the results of this
     * InventoryDragEvent will be overwritten. To change these slots, this event
     * should be canceled and the changes applied. Alternatively, scheduling a task
     * using <a href=
     * "https://hub.spigotmc.org/javadocs/spigot/org/bukkit/scheduler/BukkitScheduler.html#runTask-org.bukkit.plugin.Plugin-java.lang.Runnable-"><code>BukkitScheduler.runTask(Plugin, Runnable)</code></a>,
     * which would execute the task on the next tick, would work as well.
     *
     * @param event - the event
     */
    void onDrag(InventoryDragEvent event);

    /**
     * Handles an open event routed to this GUI.
     *
     * @param event inventory open event
     */
    void onOpen(InventoryOpenEvent event);

    /**
     * Returns the inventory displayed by this GUI.
     *
     * @return GUI inventory
     */
    @NotNull
    Inventory getInventory();

    /**
     * Schedules GUI creation and opening after the current inventory event.
     * Uses the target player's scheduler through {@link SchedulerUtils}.
     *
     * @param guiSupplier factory invoked by the scheduled task, not immediately
     */
    default void openGuiNextTick(@NotNull Supplier<? extends Gui> guiSupplier) {
        SchedulerUtils.run(getPlugin(), getTargetPlayer(), () ->
                getTargetPlayer().openInventory(guiSupplier.get().getInventory()));
    }

    /**
     * Returns the player used for GUI messages and scheduled inventory operations.
     *
     * @return target player
     */
    Player getTargetPlayer();

    /**
     * Returns the owner of this GUI's configuration and translations.
     *
     * @return owning plugin
     */
    @NotNull
    APlugin getPlugin();

    /**
     * Serializes a localized GUI component as MiniMessage.
     *
     * @param fullPath full language-file path
     * @param holders alternating search strings and replacement values
     * @return serialized localized component
     * @deprecated Use {@link #getLanguageComponent(String, String...)} to retain components.
     */
    @Deprecated(forRemoval = true)
    default String getLanguageMessage(@NotNull String fullPath,
                                      String... holders) {
        return MiniMessage.miniMessage().serialize(getLanguageComponent(fullPath, holders));
    }

    /**
     * Translates a message using the target player's locale and placeholders.
     *
     * @param fullPath full language-file path
     * @param holders alternating search strings and replacement values
     * @return translated component, or an empty component for a missing path
     */
    default Component getLanguageComponent(@NotNull String fullPath,
                                           String... holders) {
        return getPlugin().getTranslator().translateOrEmpty(getTargetPlayer(), fullPath, holders);
    }

    /**
     * Updates an item in place using the first translated line as its name and later lines as lore.
     * A missing description sets a single-space name. Existing lore is retained
     * when the description contains fewer than two lines.
     *
     * @param item item to modify; may be null
     * @param fullPath full language-file path of the description
     * @param holders alternating search strings and replacement values
     * @return the same item, or null when input is null
     */
    @Contract("null,_,_->null;!null,_,_->!null")
    default ItemStack loadLanguageDescription(@Nullable ItemStack item,
                                              @NotNull String fullPath,
                                              String... holders) {
        if (item == null) {
            return null;
        }
        ItemMeta meta = item.getItemMeta();
        loadLanguageDescription(meta, fullPath, holders);
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Updates metadata in place using the first translated line as its name and later lines as lore.
     * A missing description sets a single-space name. Existing lore is retained
     * when the description contains fewer than two lines.
     *
     * @param meta metadata to modify; may be null
     * @param fullPath full language-file path of the description
     * @param holders alternating search strings and replacement values
     * @return the same meta, or null when input is null
     */
    @Contract("null,_,_->null;!null,_,_->!null")
    default ItemMeta loadLanguageDescription(@Nullable ItemMeta meta,
                                             @NotNull String fullPath,
                                             String... holders) {
        if (meta == null) {
            return null;
        }
        List<Component> list = getPlugin().getTranslator().translateList(getTargetPlayer(), fullPath, holders);
        meta.displayName(list == null || list.isEmpty() ? Component.text(" ") : list.getFirst());
        if (list != null && list.size() > 1) {
            meta.lore(list.subList(1, list.size()));
        }
        return meta;
    }

    /**
     * Creates a GUI item from its configured material and glow flag.
     * Item flags are hidden; this method does not apply a localized description.
     *
     * @param path item section in {@code gui.yml}
     * @param defMaterial fallback material, persisted when missing
     * @return newly created GUI item
     */
    @NotNull
    default ItemStack getGuiItem(@NotNull String path,
                                 @NotNull Material defMaterial) {
        return getGuiItem(path, defMaterial, 0);
    }

    /**
     * Creates a GUI item from its configured material and glow flag.
     * Item flags are hidden; this method does not apply a localized description.
     *
     * @param path item section in {@code gui.yml}
     * @param defMaterial fallback material, persisted when missing
     * @param defDurability compatibility parameter; currently ignored
     * @return newly created GUI item
     */
    @NotNull
    default ItemStack getGuiItem(@NotNull String path,
                                 @NotNull Material defMaterial,
                                 int defDurability) {
        YMLConfig config = getPlugin().getConfig("gui.yml");
        return new ItemBuilder(config.loadMaterial(path + ".material", defMaterial))
                .setItemFlags(ItemFlag.values(), true)
                .setEnchantmentGlintOverride(config.getBoolean(path + ".glow", false))
                .build();
    }

    /**
     * Creates the configured back button and applies its localized description.
     *
     * @return back-button item
     */
    @NotNull
    default ItemStack getBackItem() {
        return this.loadLanguageDescription(getGuiItem("buttons.back", Material.BARRIER),
                "gui.back.description");
    }
}
