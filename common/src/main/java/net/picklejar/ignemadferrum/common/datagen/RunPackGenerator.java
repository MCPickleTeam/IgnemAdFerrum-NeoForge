package net.picklejar.ignemadferrum.common.datagen;

import dev.theroer.datacraft.common.catalog.blocks.BlockRegistry;
import dev.theroer.datacraft.common.catalog.items.ItemRegistry;
import dev.theroer.datacraft.common.catalog.validator.CatalogValidator;
import dev.theroer.datacraft.common.datagen.PackGenerator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.picklejar.ignemadferrum.common.catalog.IgnemAdFerrumCatalogs;
import net.picklejar.ignemadferrum.common.catalog.OreSmelting;
import net.picklejar.ignemadferrum.common.catalog.RemovedVanillaGear;
import net.picklejar.ignemadferrum.common.catalog.items.MetalData;

public final class RunPackGenerator {
    private RunPackGenerator() {}

    static void vanillaChanges(Path resources) throws IOException {
        Path pack = resources.resolve("packs/iaf_vanilla_changes");
        if (Files.exists(pack)) {
            try (var walk = Files.walk(pack)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        Files.createDirectories(pack.resolve("data/minecraft/recipe"));
        Files.writeString(pack.resolve("pack.mcmeta"),
                "{ \"pack\": { \"description\": \"IAF: vanilla gear, ore smelting, planks straight from logs n the crafting table off\", \"min_format\": [101, 0], \"max_format\": 101 } }\n");
        List<String> recipes = new ArrayList<>(RemovedVanillaGear.allRecipes());
        recipes.addAll(OreSmelting.recipes());
        recipes.addAll(net.picklejar.ignemadferrum.common.catalog.blocks.WoodBlocks.replacedRecipes());
        for (String recipe : recipes) {
            Files.writeString(pack.resolve("data/minecraft/recipe/" + recipe.substring("minecraft:".length()) + ".json"),
                    "{ \"neoforge:conditions\": [ { \"type\": \"neoforge:never\" } ] }\n");
        }
        Files.createDirectories(pack.resolve("data/iaf/loot_modifiers"));
        Files.writeString(pack.resolve("data/iaf/loot_modifiers/remove_vanilla_gear.json"),
                "{ \"type\": \"iaf:remove_items\", \"conditions\": [], \"tag\": \"iaf:removed_vanilla_gear\" }\n");
    }

    public static void main(String[] args) throws Exception {
        IgnemAdFerrumCatalogs.bootstrap();
        CatalogValidator.validate(BlockRegistry.all(), ItemRegistry.all());
        PackGenerator.main(args);
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals("--output")) {
                MetalData.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.ShelfBlocks.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.FurnitureBlocks.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.WoolBlocks.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.ColumnBlocks.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.MasonryBlocks.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.WoodBlocks.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.Rocks.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.GlassBlocks.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.BannerFiles.generate(Path.of(args[i + 1]));
                net.picklejar.ignemadferrum.common.catalog.blocks.GroundBlocks.generate(Path.of(args[i + 1]));
                vanillaChanges(Path.of(args[i + 1]));
            }
        }
    }
}
