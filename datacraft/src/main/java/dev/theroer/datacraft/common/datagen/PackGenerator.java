package dev.theroer.datacraft.common.datagen;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import dev.theroer.datacraft.common.catalog.blocks.BlockRegistry;
import dev.theroer.datacraft.common.catalog.items.ItemRegistry;
import dev.theroer.datacraft.common.catalog.validator.LanguageReport;
import dev.theroer.datacraft.common.catalog.validator.TextureReport;
import dev.theroer.datacraft.common.datagen.block.BlockResourceWriter;
import dev.theroer.datacraft.common.datagen.block.BlockVariantFactory;
import dev.theroer.datacraft.common.datagen.block.GeneratedBlock;
import dev.theroer.datacraft.common.datagen.item.ItemDescriptorWriter;
import dev.theroer.datacraft.common.datagen.item.ItemModelWriter;
import dev.theroer.datacraft.common.datagen.recipe.RecipeWriter;
import dev.theroer.datacraft.common.datagen.tag.BlockTagWriter;
import dev.theroer.datacraft.common.datagen.worldgen.WorldgenWriter;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;

public final class PackGenerator {
    private static final String DEFAULT_NAMESPACE = "iaf";

    private final String namespace;
    private final Path outputRoot;
    private final Path assetsDir;
    private final Path dataDir;
    private final Path texturesSource;
    private final Path langSource;

    private PackGenerator(Path outputRoot, String namespace, Path texturesSource, Path langSource) {
        this.namespace = namespace != null && !namespace.isBlank() ? namespace : DEFAULT_NAMESPACE;
        this.outputRoot = outputRoot;
        this.assetsDir = outputRoot.resolve("assets").resolve(this.namespace);
        this.dataDir = outputRoot.resolve("data").resolve(this.namespace);
        this.texturesSource = texturesSource;
        this.langSource = langSource;
    }

    public static void main(String[] args) throws IOException {
        Path output = Path.of("src/generated/resources");
        Path textures = null;
        Path lang = null;
        String namespace = null;
        boolean clean = false;

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--output" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("--output requires a path");
                    }
                    output = Path.of(args[++i]);
                }
                case "--clean" -> clean = true;
                case "--textures" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("--textures requires a path");
                    }
                    textures = Path.of(args[++i]);
                }
                case "--lang" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("--lang requires a path");
                    }
                    lang = Path.of(args[++i]);
                }
                case "--namespace" -> {
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("--namespace requires a value");
                    }
                    namespace = args[++i];
                }
                default -> throw new IllegalArgumentException("Unknown argument: " + args[i]);
            }
        }

        if (clean && Files.exists(output)) {
            try (var walk = Files.walk(output)) {
                walk.sorted((a, b) -> b.compareTo(a)).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException e) {
                        throw new UncheckedIOException(e);
                    }
                });
            }
        }

        PackGenerator generator = new PackGenerator(output, namespace, textures, lang);
        generator.run();
        System.out.printf("Generated pack data into %s%n", output.toAbsolutePath());
    }

    private void run() throws IOException {
        Files.createDirectories(assetsDir);
        Files.createDirectories(dataDir);

        List<BlockEntry> blockEntries = BlockRegistry.all();
        List<ItemEntry> itemEntries = ItemRegistry.all();
        List<GeneratedBlock> blocks = blockEntries.stream()
                .flatMap(entry -> BlockVariantFactory.expand(entry).stream())
                .toList();

        Function<String, String> namespaced = this::namespaced;

        new BlockResourceWriter(assetsDir, dataDir, namespaced).write(blocks);
        new ItemModelWriter(assetsDir, namespaced).write(itemEntries);
        new ItemDescriptorWriter(assetsDir, namespaced).write(descriptorNames(blocks, itemEntries));
        new RecipeWriter(dataDir, namespaced).write(blockEntries);
        new WorldgenWriter(dataDir, namespaced).write(blockEntries, blocks);
        new BlockTagWriter(outputRoot.resolve("data"), namespaced).write(blockEntries, blocks);
        reportTextures(blockEntries, itemEntries);
        reportLanguages(blockEntries, itemEntries);
        // copyTextures() прибрано — текстури вже в src/main/resources, дублікати в generated не потрібні
    }

    private void reportTextures(List<BlockEntry> blocks, List<ItemEntry> items) throws IOException {
        Path textureRoot = texturesSource != null ? texturesSource : assetsDir.resolve("textures");
        TextureReport.Result result = new dev.theroer.datacraft.common.catalog.validator.TextureReport(textureRoot)
                .analyze(blocks, items);
        if (!result.missing().isEmpty()) {
            System.out.printf("Missing textures (%d): %s%n", result.missing().size(), result.missing());
        }
        if (!result.unused().isEmpty()) {
            System.out.printf("Unused textures (%d): %s%n", result.unused().size(), result.unused());
        }
    }

    private void reportLanguages(List<BlockEntry> blocks, List<ItemEntry> items) throws IOException {
        Path langRoot = langSource != null ? langSource : assetsDir.resolve("lang");
        if (!Files.isDirectory(langRoot)) {
            System.err.printf("Warning: lang source %s does not exist, skipping translation check%n",
                    langRoot.toAbsolutePath());
            return;
        }
        LanguageReport.Result result = new LanguageReport(langRoot, namespace).analyze(blocks, items);
        result.languages().forEach((code, status) -> {
            if (!status.missing().isEmpty()) {
                System.out.printf("Missing translations in %s (%d): %s%n",
                        code, status.missing().size(), status.missing());
            }
            if (!status.unused().isEmpty()) {
                System.out.printf("Unused translations in %s (%d): %s%n",
                        code, status.unused().size(), status.unused());
            }
        });
    }

    private Set<String> descriptorNames(List<GeneratedBlock> blocks, List<ItemEntry> items) {
        Set<String> names = new LinkedHashSet<>();
        blocks.forEach(block -> names.add(block.name()));
        items.forEach(item -> names.add(item.id()));
        return names;
    }

    private void copyTextures() throws IOException {
        if (texturesSource == null) {
            return;
        }
        if (!Files.exists(texturesSource)) {
            System.err.printf("Warning: texture source %s does not exist, skipping texture copy%n",
                    texturesSource.toAbsolutePath());
            return;
        }
        try (var walk = Files.walk(texturesSource)) {
            walk.forEach(source -> {
                try {
                    Path relative = texturesSource.relativize(source);
                    Path target = assetsDir.resolve("textures").resolve(relative);
                    if (Files.isDirectory(source)) {
                        Files.createDirectories(target);
                    } else {
                        Files.createDirectories(target.getParent());
                        Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        }
    }

    private String namespaced(String value) {
        return value.contains(":") ? value : namespace + ":" + value;
    }
}
