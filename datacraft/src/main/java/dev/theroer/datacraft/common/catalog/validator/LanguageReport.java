package dev.theroer.datacraft.common.catalog.validator;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.theroer.datacraft.common.datagen.block.BlockVariantFactory;
import dev.theroer.datacraft.common.datagen.block.GeneratedBlock;
import dev.theroer.datacraft.common.spec.BlockEntry;
import dev.theroer.datacraft.common.spec.ItemEntry;

/**
 * Reports missing and unused translation keys for the given language files.
 */
public final class LanguageReport {
    private final Path langRoot;
    private final String namespace;

    public LanguageReport(Path langRoot, String namespace) {
        this.langRoot = langRoot;
        this.namespace = namespace;
    }

    public Result analyze(List<BlockEntry> blocks, List<ItemEntry> items) throws IOException {
        Set<String> required = requiredKeys(blocks, items);
        Map<String, LanguageStatus> languages = new LinkedHashMap<>();

        if (langRoot == null || !Files.isDirectory(langRoot)) {
            return new Result(required, languages);
        }

        try (var stream = Files.list(langRoot)) {
            stream.filter(path -> path.getFileName().toString().endsWith(".json"))
                    .forEach(file -> {
                        try {
                            String langCode = stripExtension(file.getFileName().toString());
                            Set<String> existing = readKeys(file);
                            Set<String> missing = new LinkedHashSet<>(required);
                            missing.removeAll(existing);
                            Set<String> unused = new LinkedHashSet<>(existing);
                            unused.removeAll(required);
                            languages.put(langCode, new LanguageStatus(existing, missing, unused));
                        } catch (IOException ignored) {
                        }
                    });
        }
        return new Result(required, languages);
    }

    private Set<String> requiredKeys(List<BlockEntry> blocks, List<ItemEntry> items) {
        Set<String> keys = new LinkedHashSet<>();
        List<GeneratedBlock> variants = blocks.stream()
                .flatMap(entry -> BlockVariantFactory.expand(entry).stream())
                .toList();
        for (GeneratedBlock block : variants) {
            String name = block.name();
            keys.add("block." + namespace + "." + name);
            keys.add("item." + namespace + "." + name);
        }
        for (ItemEntry item : items) {
            keys.add("item." + namespace + "." + item.id());
        }
        collectTabs(blocks, items).forEach(keys::add);
        return keys;
    }

    private Set<String> collectTabs(List<BlockEntry> blocks, List<ItemEntry> items) {
        Set<String> tabKeys = new LinkedHashSet<>();
        blocks.stream()
                .filter(entry -> entry.getCreativeTabs() != null)
                .flatMap(entry -> entry.getCreativeTabs().stream())
                .map(tab -> tabTranslationKey(tab.tabId()))
                .filter(key -> key != null && !key.isBlank())
                .forEach(tabKeys::add);
        items.stream()
                .filter(entry -> entry.tabs() != null)
                .flatMap(entry -> entry.tabs().stream())
                .map(tab -> tabTranslationKey(tab.tabId()))
                .filter(key -> key != null && !key.isBlank())
                .forEach(tabKeys::add);
        return tabKeys;
    }

    private String tabTranslationKey(String tabId) {
        if (tabId == null || tabId.isBlank()) {
            return null;
        }
        String ns = namespace;
        String path = tabId;
        int colon = tabId.indexOf(':');
        if (colon >= 0) {
            ns = tabId.substring(0, colon);
            path = tabId.substring(colon + 1);
        }
        if (!namespace.equals(ns)) {
            return null;
        }
        if (path.endsWith("_tab")) {
            path = path.substring(0, path.length() - 4);
        }
        return "creativetab." + ns + "." + path;
    }

    private Set<String> readKeys(Path file) throws IOException {
        Set<String> keys = new LinkedHashSet<>();
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                keys.add(entry.getKey());
            }
        }
        return keys;
    }

    private static String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 ? fileName.substring(0, dot) : fileName;
    }

    public record LanguageStatus(Set<String> existing, Set<String> missing, Set<String> unused) {
    }

    public record Result(Set<String> required, Map<String, LanguageStatus> languages) {
    }
}
