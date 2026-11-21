package dev.theroer.datacraft.common.catalog.blocks;

import dev.theroer.datacraft.common.spec.BlockEntry;

/**
 * Shared contract for any catalog entry that can produce a {@link BlockEntry}.
 */
public interface BlockDefinition {
    BlockEntry toEntry();

    String id();
}
