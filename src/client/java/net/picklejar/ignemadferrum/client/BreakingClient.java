package net.picklejar.ignemadferrum.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.ItemAbilities;
import net.picklejar.ignemadferrum.client.anim.CombatAnimator;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.Swing;
import net.picklejar.ignemadferrum.network.BreakC2S;
import net.picklejar.ignemadferrum.network.BreakS2C;
import net.picklejar.ignemadferrum.network.SwingS2C;
import net.picklejar.ignemadferrum.network.TimerModulesS2C;

public final class BreakingClient {
    public static final TagKey<Item> SWINGS_SIDEWAYS = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("iaf", "swings_sideways"));
    private static BlockPos target;
    private static BlockPos vanilla;
    private static long start;
    private static int ticks;
    private static long rest;
    private static BlockPos pending;
    private static int held;
    private static final int BUFFER = 3;

    private BreakingClient() {
    }

    public static void install() {
        BreakS2C.clientHandler = BreakingClient::receive;
    }

    private static BlockPos aimed(Minecraft minecraft) {
        return minecraft.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && !minecraft.level.getBlockState(hit.getBlockPos()).isAir() ? hit.getBlockPos() : null;
    }

    private static boolean applies(Minecraft minecraft) {
        return TimerModulesS2C.breakingOn && minecraft.player != null && !minecraft.player.getAbilities().instabuild
                && !minecraft.player.isSpectator() && minecraft.getConnection() != null
                && minecraft.getConnection().hasChannel(BreakC2S.TYPE);
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!event.isAttack() || !applies(minecraft)) {
            return;
        }
        BlockPos pos = aimed(minecraft);
        if (pos == null || pos.equals(vanilla) || minecraft.level.getBlockState(pos).getDestroySpeed(minecraft.level, pos) < 0) {
            return;
        }
        if (net.picklejar.ignemadferrum.smithing.Hammers.is(minecraft.player.getMainHandItem())
                && net.picklejar.ignemadferrum.smithing.Strikes.struck(minecraft.level, pos)) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (StaminaHud.winded() || minecraft.level.getGameTime() < rest) {
            return;
        }
        if (target != null && target.equals(pos)) {
            return;
        }
        if (target != null) {
            stop(minecraft);
        }
        if (!pos.equals(pending)) {
            pending = pos.immutable();
            held = 0;
        }
        if (++held < BUFFER) {
            return;
        }
        pending = null;
        target = pos.immutable();
        ticks = 0;
        ClientPacketDistributor.sendToServer(new BreakC2S(target, true));
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (vanilla != null && !vanilla.equals(aimed(minecraft))) {
            vanilla = null;
        }
        if (pending != null && (!minecraft.options.keyAttack.isDown() || !pending.equals(aimed(minecraft)))) {
            pending = null;
            held = 0;
        }
        if (target == null) {
            return;
        }
        boolean holding = minecraft.options.keyAttack.isDown() && minecraft.screen == null && target.equals(aimed(minecraft));
        if (!holding || !applies(minecraft)) {
            stop(minecraft);
        }
    }

    private static void stop(Minecraft minecraft) {
        ClientPacketDistributor.sendToServer(new BreakC2S(target, false));
        if (minecraft.player != null && minecraft.level != null) {
            float done = ticks > 0 ? (minecraft.level.getGameTime() - start) / (float) ticks : 0;
            if (done >= TimerModulesS2C.breakingMinPartial) {
                CombatAnimator.strikeNow(minecraft.player.getId());
            } else {
                CombatAnimator.cancel(minecraft.player.getId());
            }
        }
        target = null;
        ticks = 0;
    }

    private static AttackDirection direction(Minecraft minecraft) {
        return minecraft.hitResult instanceof BlockHitResult hit && hit.getDirection().getAxis().isHorizontal()
                && (minecraft.player.getMainHandItem().is(SWINGS_SIDEWAYS)
                || minecraft.player.getMainHandItem().canPerformAction(ItemAbilities.AXE_STRIP)) ? AttackDirection.RIGHT : AttackDirection.TOP;
    }

    private static void receive(BreakS2C packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || target == null || !target.equals(packet.pos())) {
            return;
        }
        if (packet.ticks() > 0) {
            start = minecraft.level.getGameTime();
            ticks = packet.ticks();
            CombatAnimator.start(minecraft.player.getId(), SwingS2C.WORK, direction(minecraft), ticks / 20F / 0.85F,
                    Swing.style(minecraft.player.getMainHandItem()));
            return;
        }
        if (packet.ticks() < 0) {
            rest = minecraft.level.getGameTime() + 10;
        } else if (packet.refused()) {
            vanilla = target;
        }
        ticks = 0;
        target = null;
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ticks <= 0 || target == null || minecraft.level == null) {
            return;
        }
        float progress = Math.min(1F, (minecraft.level.getGameTime() - start + delta.getGameTimeDeltaPartialTick(true)) / ticks);
        InteractionProgressBarRenderer.drawRing(graphics, graphics.guiWidth() / 2, graphics.guiHeight() / 2, 32, 14, 3, progress,
                0xFFE8D5B0, 0x3A2A22, 255);
    }
}
