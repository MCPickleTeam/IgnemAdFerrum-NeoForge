package dev.theroer.datacraft.common.catalog.validator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.theroer.datacraft.common.datagen.block.GeneratedBlock;
import dev.theroer.datacraft.common.datagen.block.BlockVariantFactory;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.BlockEntry.BlockShape;
import dev.theroer.datacraft.common.spec.ItemEntry;

/**
 * Reports missing and unused textures based on catalog entries and a texture root.
 */
public final class TextureReport {
    private final Path textureRoot;

    public TextureReport(Path textureRoot) {
        this.textureRoot = textureRoot;
    }

    public Result analyze(List<BlockEntry> blocks, List<ItemEntry> items) throws IOException {
        Set<String> required = new LinkedHashSet<>();
        // Block textures (and pillar side/end or ore overlays)
        for (GeneratedBlock block : blocks.stream().flatMap(b -> BlockVariantFactory.expand(b).stream()).toList()) {
            addBlockTextures(required, block);
            // Overlay host textures and shared masks can live in another namespace; ignore them here.
        }
        // Item textures
        for (ItemEntry item : items) {
            required.add("item/" + item.texture() + ".png");
        }

        Set<String> existing = listPng(textureRoot);
        Set<String> missing = new LinkedHashSet<>();
        for (String need : required) {
            if (!existing.contains(need)) {
                missing.add(need);
            }
        }
        Set<String> unused = new LinkedHashSet<>(existing);
        unused.removeAll(required);
        return new Result(required, missing, unused);
    }

    private void addBlockTextures(Set<String> required, GeneratedBlock block) {
        boolean isPillar = block.entry().pillarTextures() != null;
        BlockShape shape = block.entry().shape();
        if (isPillar) {
            required.add("block/" + block.entry().pillarTextures().sideTexture() + ".png");
            required.add("block/" + block.entry().pillarTextures().endTexture() + ".png");
            return;
        }
        switch (shape) {
            case DOOR -> {
                required.add("block/" + block.texture() + "_bottom.png");
                required.add("block/" + block.texture() + "_top.png");
            }
            default -> required.add("block/" + block.texture() + ".png");
        }
    }

    private Set<String> listPng(Path root) throws IOException {
        if (root == null || !Files.isDirectory(root)) {
            return Set.of();
        }
        Set<String> files = new LinkedHashSet<>();
        try (var walk = Files.walk(root)) {
            walk.filter(path -> path.toString().endsWith(".png"))
                    .forEach(path -> {
                        Path rel = root.relativize(path);
                        String norm = rel.toString().replace('\\', '/');
                        files.add(norm);
                    });
        }
        return files;
    }

    public record Result(Set<String> required, Set<String> missing, Set<String> unused) {
        public Map<String, Object> toMap() {
            Map<String, Object> report = new LinkedHashMap<>();
            report.put("required", required);
            report.put("missing", missing);
            report.put("unused", unused);
            return report;
        }
    }
}
