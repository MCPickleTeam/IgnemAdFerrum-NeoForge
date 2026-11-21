package dev.theroer.datacraft.common.spec;

import java.util.Optional;

/**
 * Describes how a block/item is presented in creative tabs.
 * <p>
 * There are two kinds of tabs:
 * <ul>
 *   <li><b>Vanilla tabs</b> — existing Minecraft tabs like "minecraft:building_blocks".
 *   Items are simply added to these tabs at runtime. No JSON generation needed.</li>
 *   <li><b>Custom tabs</b> — new tabs defined by the mod (isCustom() == true).
 *   These are registered at runtime by the platform adapter (e.g., NeoForgeCatalogAdapter)
 *   using the first item marked as the tab icon. PackGenerator does not create them;
 *   the platform adapter does at mod construction time.</li>
 * </ul>
 * <p>
 * Addon mods can define their own tabs simply by creating CreativeTabEntry constants
 * with isCustom=true and referencing them from their catalog definitions.
 * No packGen or manual registration code is required.
 */
public record CreativeTabEntry(String tabId, Optional<String> displayGroup, boolean isCustom) {
    /**
     * Reference to an existing vanilla tab. Items placed here are added to the
     * vanilla tab at runtime.
     */
    public CreativeTabEntry(String tabId) {
        this(tabId, Optional.empty(), false);
    }

    /**
     * Define a new custom creative tab. The platform adapter will register this
     * tab at runtime and use the first item with this tab as its icon.
     *
     * @param tabId   full namespaced id, e.g. "iaf:iaf_blocks_tab"
     * @param icon    ignored for backward compat; the first item registered with
     *                this tab becomes the icon automatically
     */
    @Deprecated(since = "1.2", forRemoval = false)
    public CreativeTabEntry(String tabId, boolean icon) {
        this(tabId, Optional.empty(), true);
    }

    public CreativeTabEntry(String tabId, String displayGroup, boolean isCustom) {
        this(tabId, Optional.ofNullable(displayGroup), isCustom);
    }

    /**
     * @return true if this is a custom tab that must be registered at runtime
     */
    public boolean isCustom() {
        return isCustom;
    }

    /**
     * @return true if this is a vanilla tab (no registration needed)
     */
    public boolean isVanilla() {
        return !isCustom;
    }

    public CreativeTabEntry withGroup(String group) {
        return new CreativeTabEntry(tabId, Optional.ofNullable(group), isCustom);
    }

    /**
     * Extract the namespace from the tab id (e.g., "iaf" from "iaf:iaf_blocks_tab").
     */
    public String namespace() {
        int colon = tabId.indexOf(':');
        return colon > 0 ? tabId.substring(0, colon) : "";
    }

    /**
     * Extract the path from the tab id (e.g., "iaf_blocks_tab" from "iaf:iaf_blocks_tab").
     */
    public String path() {
        int colon = tabId.indexOf(':');
        return colon > 0 ? tabId.substring(colon + 1) : tabId;
    }
}
