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

    // the optional datapack with everything IAF changes in vanilla: its ore smelting, tool / weapon / armour recipes
    // and the crafting table switched off, vanilla gear taken out of loot. the mod adds it (always on) unless
    // gameplay.yml says vanilla_changes: false - so a modpack can keep vanilla's stuff
    static void vanillaChanges(Path resources) throws IOException {
        Path pack = resources.resolve("packs/iaf_vanilla_changes");
        if (Files.exists(pack)) {
            try (var walk = Files.walk(pack)) {
                walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
            }
        }
        Files.createDirectories(pack.resolve("data/minecraft/recipe"));
        Files.writeString(pack.resolve("pack.mcmeta"),
                "{ \"pack\": { \"description\": \"IAF: vanilla gear, ore smelting n the crafting table off\", \"min_format\": [101, 0], \"max_format\": 101 } }\n");
        List<String> recipes = new ArrayList<>(RemovedVanillaGear.allRecipes());
        recipes.addAll(OreSmelting.recipes());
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
        // the metals' parts: anvil work, tool modules, the list the texture scripts colour by
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals("--output")) {
                MetalData.generate(Path.of(args[i + 1]));
                vanillaChanges(Path.of(args[i + 1]));
            }
        }
    }
}
