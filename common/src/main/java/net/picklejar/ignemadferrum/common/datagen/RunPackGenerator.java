package net.picklejar.ignemadferrum.common.datagen;

import net.picklejar.ignemadferrum.common.catalog.IgnemAdFerrumCatalogs;
import dev.theroer.datacraft.common.catalog.validator.CatalogValidator;
import dev.theroer.datacraft.common.catalog.blocks.BlockRegistry;
import dev.theroer.datacraft.common.catalog.items.ItemRegistry;
import dev.theroer.datacraft.common.datagen.PackGenerator;

public final class RunPackGenerator {
    private RunPackGenerator() {}

    public static void main(String[] args) throws Exception {
        IgnemAdFerrumCatalogs.bootstrap();
        CatalogValidator.validate(BlockRegistry.all(), ItemRegistry.all());
        PackGenerator.main(args);
        // the metals' parts: anvil work, tool modules, the list the texture scripts colour by
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals("--output")) {
                net.picklejar.ignemadferrum.common.catalog.items.MetalData.generate(java.nio.file.Path.of(args[i + 1]));
            }
        }
    }
}
