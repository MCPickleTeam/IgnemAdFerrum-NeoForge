package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.knowledge.ItemRules;
import net.picklejar.ignemadferrum.smithing.ModularTools;

public record KnowledgeRulesS2C(List<String> items, List<String> knowledge, List<String> parts, List<String> partKnowledge, List<String> partMaterial) implements CustomPacketPayload {
    public static final Type<KnowledgeRulesS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "knowledge_rules"));
    public static final StreamCodec<ByteBuf, KnowledgeRulesS2C> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8192)), KnowledgeRulesS2C::items,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8192)), KnowledgeRulesS2C::knowledge,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8192)), KnowledgeRulesS2C::parts,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8192)), KnowledgeRulesS2C::partKnowledge,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(8192)), KnowledgeRulesS2C::partMaterial,
            KnowledgeRulesS2C::new);

    public static KnowledgeRulesS2C of(List<ItemRules.Rule> rules) {
        Map<String, String> parts = ModularTools.partKnowledge();
        List<String> items = new ArrayList<>(parts.keySet());
        return new KnowledgeRulesS2C(rules.stream().map(ItemRules.Rule::item).toList(), rules.stream().map(ItemRules.Rule::knowledge).toList(),
                items, items.stream().map(parts::get).toList(), items.stream().map(ModularTools::material).toList());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(KnowledgeRulesS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            List<ItemRules.Rule> rules = new ArrayList<>();
            for (int i = 0; i < Math.min(packet.items().size(), packet.knowledge().size()); i++) {
                rules.add(new ItemRules.Rule(packet.items().get(i), packet.knowledge().get(i)));
            }
            ItemRules.receive(rules);
            Map<String, String> parts = new HashMap<>();
            Map<String, String> materials = new HashMap<>();
            for (int i = 0; i < Math.min(packet.parts().size(), Math.min(packet.partKnowledge().size(), packet.partMaterial().size())); i++) {
                parts.put(packet.parts().get(i), packet.partKnowledge().get(i));
                materials.put(packet.parts().get(i), packet.partMaterial().get(i));
            }
            ModularTools.receivePartKnowledge(parts, materials);
        });
    }
}
