package net.picklejar.ignemadferrum.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class KeyNames {
    private static final Pattern IN_TEXT = Pattern.compile("\\{(key\\.[a-z0-9_.]+)}");

    private KeyNames() {
    }

    public static Component of(KeyMapping mapping) {
        InputConstants.Key key = mapping.getKey();
        if (key.getType() == InputConstants.Type.KEYSYM && key.getValue() >= GLFW.GLFW_KEY_A && key.getValue() <= GLFW.GLFW_KEY_Z) {
            return Component.literal(String.valueOf((char) key.getValue()));
        }
        return mapping.getTranslatedKeyMessage();
    }

    public static String fill(String langKey) {
        return IN_TEXT.matcher(Component.translatable(langKey).getString()).replaceAll(found -> {
            KeyMapping mapping = KeyMapping.get(found.group(1));
            return Matcher.quoteReplacement(mapping == null ? found.group() : of(mapping).getString());
        });
    }
}
