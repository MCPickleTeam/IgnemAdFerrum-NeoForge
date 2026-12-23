package net.picklejar.ignemadferrum.client.smithing;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.picklejar.ignemadferrum.network.StationActionC2S;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlockEntity;
import net.picklejar.ignemadferrum.smithing.BenchWork;
import net.picklejar.ignemadferrum.smithing.Hammers;

public final class BenchMark {
    private static final double BESIDE = 0.45;

    private BenchMark() {
    }

    static boolean shown(AssemblyBenchBlockEntity bench) {
        var player = Minecraft.getInstance().player;
        return StationView.working() && bench.getBlockPos().equals(StationView.station()) && !StationTray.lifted(bench.getBlockPos())
                && bench.act() != null && !bench.target().empty() && player != null && bench.canWork(player);
    }

    static AssemblyBenchBlockEntity bench() {
        var level = Minecraft.getInstance().level;
        return level != null && StationView.working() && !StationView.isAnvil()
                && level.getBlockEntity(StationView.station()) instanceof AssemblyBenchBlockEntity bench && shown(bench) ? bench : null;
    }

    static boolean ready(AssemblyBenchBlockEntity bench) {
        return bench.getLevel().getGameTime() >= bench.readyAt();
    }

    static Vec3 at(AssemblyBenchBlockEntity bench) {
        BenchScene scene = BenchScene.of(bench);
        return scene == null ? null : scene.mark();
    }

    static BenchWork.Motion motion() {
        AssemblyBenchBlockEntity bench = bench();
        return bench == null ? null : bench.act().motion();
    }

    static boolean stroke() {
        AssemblyBenchBlockEntity bench = bench();
        Vec3 mark = bench == null ? null : at(bench);
        Vec3 hand = mark == null ? null : StationView.onPlane(mark.y);
        if (hand == null) {
            return false;
        }
        if (ready(bench) && Math.hypot(hand.x - mark.x, hand.z - mark.z) < BESIDE) {
            var point = bench.target().current();
            if (!bench.act().motion().hammered() || Hammers.is(Minecraft.getInstance().player.getMainHandItem())) {
                BenchScene.strike(bench);
            }
            ClientPacketDistributor.sendToServer(new StationActionC2S(bench.getBlockPos(), "stroke",
                    (float) (point.x() + hand.x - mark.x) + " " + (float) (point.z() + hand.z - mark.z)));
        }
        return true;
    }
}
