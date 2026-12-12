package net.picklejar.ignemadferrum.smithing;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.catalog.items.MetalCatalog;
import net.picklejar.ignemadferrum.common.catalog.items.MetalData;

/**
 * Metals that addons bring (iaf_metals/ in their jar): their items are registered with iaf's, and at game start this
 * builds the rest for them into iaf/addon_metals/ in the game folder - the smithing data (heat, anvil, modules, alloys,
 * armour) and the looks (the grey base of each part tinted with the metal's colour, names in both languages) - and
 * adds it as a built-in pack, for data and for resources. Worn armour on the body and heads on an assembled tool
 * don't have looks for addon metals yet.
 */
public final class AddonMetals {
    private AddonMetals() {
    }

    public static void register(IEventBus modBus) {
        List<MetalCatalog> addons = Arrays.stream(MetalCatalog.values()).filter(metal -> metal.addon).toList();
        if (addons.isEmpty()) {
            return;
        }
        Path dir = FMLPaths.GAMEDIR.get().resolve("iaf/addon_metals");
        try {
            build(dir, addons);
        } catch (IOException e) {
            IgnemAdFerrum.LOGGER.error("Couldn't build the addon metals pack", e);
            return;
        }
        IgnemAdFerrum.LOGGER.info("Addon metals: " + addons.stream().map(metal -> metal.id).toList());
        modBus.addListener((AddPackFindersEvent event) -> {
            Pack pack = Pack.readMetaAndCreate(
                    new PackLocationInfo("iaf/addon_metals", Component.literal("IAF: addon metals"), PackSource.BUILT_IN, Optional.empty()),
                    new PathPackResources.PathResourcesSupplier(dir), event.getPackType(),
                    new PackSelectionConfig(true, Pack.Position.TOP, false));
            if (pack != null) {
                event.addRepositorySource(consumer -> consumer.accept(pack));
            }
        });
    }

    private static void build(Path dir, List<MetalCatalog> metals) throws IOException {
        if (Files.exists(dir)) {
            try (Stream<Path> walk = Files.walk(dir)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
            }
        }
        MetalData.generateAddons(dir);
        var gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        TreeMap<String, String> english = new TreeMap<>();
        TreeMap<String, String> ukrainian = new TreeMap<>();
        Path items = dir.resolve("assets/iaf/items");
        Files.createDirectories(items);
        for (MetalCatalog metal : metals) {
            int color = metal.tint == null ? 0xFFB0B0B0 : 0xFF000000 | Integer.parseInt(metal.tint.substring(1), 16);
            for (MetalCatalog.Part part : metal.parts()) {
                String id = metal.itemId(part);
                // the part's grey base, tinted with the metal's colour
                JsonObject tint = new JsonObject();
                tint.addProperty("type", "minecraft:constant");
                tint.addProperty("value", color);
                JsonObject model = new JsonObject();
                model.addProperty("type", "minecraft:model");
                model.addProperty("model", "iaf:item/metal_base/" + part.suffix());
                var tints = new com.google.gson.JsonArray();
                tints.add(tint);
                model.add("tints", tints);
                JsonObject definition = new JsonObject();
                definition.add("model", model);
                Files.writeString(items.resolve(id + ".json"), gson.toJson(definition), StandardCharsets.UTF_8);
                english.put("item.iaf." + id, metal.englishName(part));
                ukrainian.put("item.iaf." + id, metal.ukrainianName(part));
            }
        }
        Path lang = dir.resolve("assets/iaf/lang");
        Files.createDirectories(lang);
        Files.writeString(lang.resolve("en_us.json"), gson.toJson(english), StandardCharsets.UTF_8);
        Files.writeString(lang.resolve("uk_ua.json"), gson.toJson(ukrainian), StandardCharsets.UTF_8);
        Files.writeString(dir.resolve("pack.mcmeta"),
                "{ \"pack\": { \"description\": \"IAF: addon metals\", \"min_format\": 84, \"max_format\": 101 } }\n",
                StandardCharsets.UTF_8);
    }
}
