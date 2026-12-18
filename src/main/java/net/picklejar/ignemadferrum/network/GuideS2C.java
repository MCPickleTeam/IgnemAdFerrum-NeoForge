package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record GuideS2C(boolean skipped, List<Quest> quests, List<String> hidden) implements CustomPacketPayload {
    public record Part(String text, boolean done) {
        static final StreamCodec<ByteBuf, Part> STREAM_CODEC =
                StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Part::text, ByteBufCodecs.BOOL, Part::done, Part::new);
    }

    public record Step(String text, boolean done, List<Part> parts) {
        static final StreamCodec<ByteBuf, Step> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Step::text,
                ByteBufCodecs.BOOL, Step::done, Part.STREAM_CODEC.apply(ByteBufCodecs.list()), Step::parts, Step::new);
    }

    public record Quest(String title, String stage, List<Step> steps, String skill, float xp, String info) {
        static final StreamCodec<ByteBuf, Quest> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Quest::title,
                ByteBufCodecs.STRING_UTF8, Quest::stage,
                Step.STREAM_CODEC.apply(ByteBufCodecs.list()), Quest::steps, ByteBufCodecs.STRING_UTF8, Quest::skill,
                ByteBufCodecs.FLOAT, Quest::xp, ByteBufCodecs.STRING_UTF8, Quest::info, Quest::new);

        public net.minecraft.network.chat.Component heading() {
            var name = net.minecraft.network.chat.Component.translatable(title);
            return stage.isEmpty() ? name : name.append(": ").append(net.minecraft.network.chat.Component.translatable(stage));
        }

        public boolean done() {
            return steps.stream().allMatch(Step::done);
        }
    }

    public static final GuideS2C NOTHING = new GuideS2C(false, List.of(), List.of());
    public static final Type<GuideS2C> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "guide"));
    public static final StreamCodec<ByteBuf, GuideS2C> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, GuideS2C::skipped,
            Quest.STREAM_CODEC.apply(ByteBufCodecs.list()), GuideS2C::quests,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), GuideS2C::hidden, GuideS2C::new);

    public static volatile GuideS2C shown = NOTHING;

    public Quest current() {
        return quests.stream().filter(quest -> !quest.done()).findFirst().orElse(null);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(GuideS2C packet, IPayloadContext context) {
        context.enqueueWork(() -> shown = packet);
    }
}
