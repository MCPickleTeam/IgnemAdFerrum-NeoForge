package dev.theroer.datacraft.common.datagen.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

public final class JsonWriters {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private JsonWriters() {
    }

    public static void writeJson(Path target, Object payload) throws IOException {
        Files.createDirectories(target.getParent());
        try (var writer = Files.newBufferedWriter(target, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
            GSON.toJson(payload, writer);
        }
    }
}
