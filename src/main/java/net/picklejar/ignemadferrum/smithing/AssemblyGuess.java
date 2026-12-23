package net.picklejar.ignemadferrum.smithing;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.ignemadferrum.api.IafEvents;
import net.picklejar.ignemadferrum.knowledge.Knowledge;
import net.picklejar.ignemadferrum.network.NoticeS2C;

public final class AssemblyGuess {
    private AssemblyGuess() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((IafEvents.KnowledgeGranted event) -> {
            if (event.player() instanceof ServerPlayer player && ModularTools.isCombo(event.id())) {
                Forging.assemblies(player).forEach(kind -> close(player, kind));
            }
        });
    }

    public static void made(ServerPlayer player, ItemStack head) {
        String kind = ModularTools.headKind(head);
        String standard = kind == null ? "" : HeadKinds.of(kind).knowledge();
        if (standard.isEmpty() || ModularTools.basic(kind) || Knowledge.knows(player, standard) || close(player, kind) || !Forging.guessAssembly(player, kind)) {
            return;
        }
        PacketDistributor.sendToPlayer(player, new NoticeS2C("smithing.iaf.guess_assembly", "smithing.iaf.guess_assembly_of",
                List.of("", "", "knowledge." + standard.replace(':', '.').replace('/', '.')),
                BuiltInRegistries.ITEM.getKey(head.getItem()).toString()));
    }

    private static boolean close(ServerPlayer player, String kind) {
        String standard = HeadKinds.of(kind).knowledge();
        if (lengths(kind, Knowledge.implied(standard)).stream().noneMatch(length -> ModularTools.knowsLength(player, length))) {
            return false;
        }
        Forging.closeAssembly(player, kind);
        Knowledge.grant(player, List.of(standard), "iaf:making");
        return true;
    }

    static List<String> lengths(String kind, List<String> implied) {
        String prefix = ModularTools.combo(kind, "");
        List<String> found = new ArrayList<>();
        implied.stream().filter(id -> id.startsWith(prefix)).forEach(id -> found.add(id.substring(prefix.length())));
        return found;
    }
}
