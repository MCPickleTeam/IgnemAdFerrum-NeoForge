package dev.theroer.datacraft.common.catalog.validator;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;

/**
 * Lightweight validation for catalog entries to catch common mistakes early.
 */
public final class CatalogValidator {
    private CatalogValidator() {
    }

    public static void validate(List<BlockEntry> blocks, List<ItemEntry> items) {
        checkDuplicateIds(blocks, items);
        blocks.forEach(CatalogValidator::checkBlock);
        items.forEach(CatalogValidator::checkItem);
    }

    private static void checkDuplicateIds(List<BlockEntry> blocks, List<ItemEntry> items) {
        Set<String> ids = new HashSet<>();
        for (BlockEntry block : blocks) {
            if (!ids.add(block.id())) {
                throw new IllegalStateException("Duplicate id in catalog: " + block.id());
            }
        }
        for (ItemEntry item : items) {
            if (!ids.add(item.id())) {
                throw new IllegalStateException("Duplicate id in catalog (block/item clash): " + item.id());
            }
        }
    }

    private static void checkBlock(BlockEntry block) {
        if (isBlank(block.id())) {
            throw new IllegalStateException("Block id must not be blank");
        }
        if (isBlank(block.texture())) {
            throw new IllegalStateException("Block texture must not be blank: " + block.id());
        }
        // If worldgen is set, ore hosts should also exist to expand variants.
        if (block.worldgen() != null && block.hosts().isEmpty()) {
            throw new IllegalStateException("Block has worldgen but no overlay hosts: " + block.id());
        }
    }

    private static void checkItem(ItemEntry item) {
        if (isBlank(item.id())) {
            throw new IllegalStateException("Item id must not be blank");
        }
        if (isBlank(item.texture())) {
            throw new IllegalStateException("Item texture must not be blank: " + item.id());
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
