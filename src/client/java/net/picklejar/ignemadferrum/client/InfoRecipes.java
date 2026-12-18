package net.picklejar.ignemadferrum.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.network.RecipeAskC2S;
import net.picklejar.ignemadferrum.network.RecipeShowS2C;

public final class InfoRecipes {
    private static final Map<Identifier, RecipeDisplay> KNOWN = new ConcurrentHashMap<>();
    private static final Set<Identifier> ASKED = new HashSet<>();

    private InfoRecipes() {
    }

    public static void init() {
        RecipeShowS2C.clientHandler = packet -> {
            for (RecipeShowS2C.Shown shown : packet.recipes()) {
                KNOWN.put(shown.id(), shown.display());
            }
        };
    }

    public static void forget() {
        KNOWN.clear();
        ASKED.clear();
    }

    public static RecipeDisplay get(Identifier id) {
        return KNOWN.get(id);
    }

    public static void ask(List<Identifier> ids) {
        if (Minecraft.getInstance().getConnection() == null) {
            return;
        }
        List<Identifier> wanted = new ArrayList<>();
        for (Identifier id : ids) {
            if (!KNOWN.containsKey(id) && ASKED.add(id) && wanted.size() < 64) {
                wanted.add(id);
            }
        }
        if (!wanted.isEmpty()) {
            ClientPacketDistributor.sendToServer(new RecipeAskC2S(wanted));
        }
    }
}
