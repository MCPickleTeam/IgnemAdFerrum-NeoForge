package net.picklejar.ignemadferrum.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.AnvilBlockEntity;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlock;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlockEntity;
import net.picklejar.ignemadferrum.smithing.ModularTools;
import net.picklejar.ignemadferrum.smithing.Smithing;

/**
 * Client → Server, from a station view's book: on an anvil, the form picked for the piece on it ("form" its name); on
 * the assembly bench, the schematic picked to work by ("pick").
 */
public record StationActionC2S(BlockPos station, String action, String value) implements CustomPacketPayload {
    public static final Type<StationActionC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "station_action"));
    public static final StreamCodec<ByteBuf, StationActionC2S> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StationActionC2S::station, ByteBufCodecs.STRING_UTF8, StationActionC2S::action,
            ByteBufCodecs.STRING_UTF8, StationActionC2S::value, StationActionC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // TODO ліміту на пакети ніякого. наспамиш і сервер буде жувать хоч кулдаун якийсь
    public static void handle(StationActionC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || player.distanceToSqr(packet.station().getCenter()) > 49
                    || !net.picklejar.ignemadferrum.smithing.Strikes.mayWork(player, packet.station())) {
                return;
            }
            var level = player.level();
            if (packet.action().equals("form") && level.getBlockEntity(packet.station()) instanceof AnvilBlockEntity anvil
                    && !anvil.piece().isEmpty()) {
                ItemStack piece = anvil.piece();
                piece.set(Smithing.FORM.get(), packet.value());
                anvil.setPiece(piece);
            } else if (packet.action().equals("pick") && level.getBlockEntity(packet.station()) instanceof AssemblyBenchBlockEntity bench) {
                // a slot and the part for it ("slot|item", the item empty to take the module off), or put away
                String[] plan = packet.value().split("[|]", -1);
                if (plan.length == 2 && (plan[0].equals("work") || ModularTools.SLOTS.contains(plan[0]))) {
                    bench.plan(plan[0], plan[1]);
                }
                level.playSound(null, packet.station(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.6F, 1.0F);
            } else if (packet.action().equals("craft") && level.getBlockEntity(packet.station()) instanceof AssemblyBenchBlockEntity) {
                // the bench turned to its workbench: the vanilla crafting grid, seen over the bench
                AssemblyBenchBlock.openCrafting(level, packet.station(), player);
            }
        });
    }
}
