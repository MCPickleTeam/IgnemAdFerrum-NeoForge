package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.skills.Skills;

/** Server → Client: what the player has learned: experience by skill (in the order of the skills) and the perks chosen. */
public record SkillsS2C(float[] xp, String[] perks) implements CustomPacketPayload {
    public static final Type<SkillsS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "skills"));
    public static final StreamCodec<ByteBuf, SkillsS2C> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SkillsS2C decode(ByteBuf buf) {
            float[] xp = new float[Math.min(256, ByteBufCodecs.VAR_INT.decode(buf))];
            for (int i = 0; i < xp.length; i++) {
                xp[i] = buf.readFloat();
            }
            String[] perks = new String[Math.min(256, ByteBufCodecs.VAR_INT.decode(buf))];
            for (int i = 0; i < perks.length; i++) {
                perks[i] = ByteBufCodecs.STRING_UTF8.decode(buf);
            }
            return new SkillsS2C(xp, perks);
        }

        @Override
        public void encode(ByteBuf buf, SkillsS2C packet) {
            ByteBufCodecs.VAR_INT.encode(buf, packet.xp().length);
            for (float value : packet.xp()) {
                buf.writeFloat(value);
            }
            ByteBufCodecs.VAR_INT.encode(buf, packet.perks().length);
            for (String perk : packet.perks()) {
                ByteBufCodecs.STRING_UTF8.encode(buf, perk);
            }
        }
    };

    public static volatile Consumer<SkillsS2C> clientHandler;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SkillsS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Skills.receive(packet.xp(), packet.perks());
            Consumer<SkillsS2C> handler = clientHandler;
            if (handler != null) {
                handler.accept(packet);
            }
        });
    }
}
