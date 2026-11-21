package dev.theroer.datacraft.common.datagen.block;

import java.util.ArrayList;
import java.util.List;

import dev.theroer.datacraft.common.data.OverlayHostSpec;
import dev.theroer.datacraft.common.spec.BlockEntry;

public final class BlockVariantFactory {
    private BlockVariantFactory() {
    }

    public static List<GeneratedBlock> expand(BlockEntry entry) {
        List<GeneratedBlock> variants = new ArrayList<>();
        List<OverlayHostSpec> hosts = entry.hosts();
        if (hosts.isEmpty()) {
            variants.add(new GeneratedBlock(entry, entry.id(), entry.texture(), null));
        } else {
            for (OverlayHostSpec host : hosts) {
                String name = host.applyToName(entry.id());
                variants.add(new GeneratedBlock(entry, name, entry.texture(), host));
            }
        }
        return variants;
    }
}
