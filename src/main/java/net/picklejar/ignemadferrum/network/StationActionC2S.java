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
import net.picklejar.ignemadferrum.smithing.ToolSlots;
import net.picklejar.ignemadferrum.smithing.Smithing;

public record StationActionC2S(BlockPos station, String action, String value) implements CustomPacketPayload {
    public static final Type<StationActionC2S> TYPE = new Type<>(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "station_action"));
    public static final StreamCodec<ByteBuf, StationActionC2S> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StationActionC2S::station, ByteBufCodecs.STRING_UTF8, StationActionC2S::action,
            ByteBufCodecs.STRING_UTF8, StationActionC2S::value, StationActionC2S::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static int slot(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static float number(String value) {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
    }

    public static void handle(StationActionC2S packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !Smithing.at(player, packet.station())
                    || !net.picklejar.ignemadferrum.smithing.Strikes.mayWork(player, packet.station())) {
                return;
            }
            var level = player.level();
            if (packet.action().equals("form") && level.getBlockEntity(packet.station()) instanceof AnvilBlockEntity anvil
                    && !anvil.piece().isEmpty()) {
                ItemStack piece = anvil.piece();
                if (net.picklejar.ignemadferrum.smithing.AnvilWork.all(piece, player).stream().anyMatch(work -> work.form().equals(packet.value()))) {
                    piece.set(Smithing.FORM.get(), packet.value());
                    piece.remove(Smithing.ACTION.get());
                    anvil.setPiece(piece);
                    if (net.picklejar.ignemadferrum.smithing.Shaping.target(packet.value()) != null) {
                        anvil.setHorn(net.picklejar.ignemadferrum.smithing.Shaping.horn(packet.value()));
                    }
                }
            } else if (packet.action().equals("turn") && level.getBlockEntity(packet.station()) instanceof AnvilBlockEntity anvil) {
                anvil.turn();
            } else if (packet.action().equals("act") && level.getBlockEntity(packet.station()) instanceof AnvilBlockEntity anvil
                    && !anvil.piece().isEmpty() && net.picklejar.ignemadferrum.smithing.Shaping.action(packet.value()) != null) {
                ItemStack piece = anvil.piece();
                piece.remove(Smithing.FORM.get());
                piece.set(Smithing.ACTION.get(), packet.value());
                anvil.setPiece(piece);
            } else if (packet.action().equals("pick") && level.getBlockEntity(packet.station()) instanceof AssemblyBenchBlockEntity bench) {
                String[] plan = packet.value().split("[|]", -1);
                if (plan.length == 2 && (plan[0].equals("work") || plan[0].equals(AssemblyBenchBlockEntity.DISASSEMBLE) || ToolSlots.of(plan[0]) != null)) {
                    bench.plan(player, plan[0], plan[1]);
                }
                level.playSound(null, packet.station(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.6F, 1.0F);
            } else if (packet.action().equals("stroke") && level.getBlockEntity(packet.station()) instanceof AssemblyBenchBlockEntity bench) {
                String[] at = packet.value().split(" ", -1);
                if (at.length == 2) {
                    bench.stroke(player, number(at[0]), number(at[1]));
                }
            } else if (packet.action().equals("craft") && level.getBlockEntity(packet.station()) instanceof AssemblyBenchBlockEntity) {
                AssemblyBenchBlock.openCrafting(level, packet.station(), player);
            } else if (packet.action().equals("lay")) {
                AssemblyBenchBlock.layFromSlot(player, packet.station(), slot(packet.value()));
            } else if (packet.action().equals("take")) {
                AssemblyBenchBlock.takeToSlot(player, packet.station(), slot(packet.value()));
            }
        });
    }
}
