package net.picklejar.ignemadferrum.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Registers C2S and ConfigSyncS2C network packets.
 * The timed-interaction S2C packets (ConfirmStart, ConfirmCancel, ConfirmComplete, SwingArm) are registered here
 * too, on both sides; the client sets what they do (TimingHooks).
 */
public class PacketRegistration {

    @SubscribeEvent
    public void registerPayloads(RegisterPayloadHandlersEvent event) {
        var builder = event.registrar("iaf-timing");

        // C2S packets
        builder.playToServer(
                HammerStrikeC2S.TYPE,
                HammerStrikeC2S.STREAM_CODEC,
                HammerStrikeC2S::handle);
        builder.playToServer(
                StationActionC2S.TYPE,
                StationActionC2S.STREAM_CODEC,
                StationActionC2S::handle);
        builder.playToServer(
                StationC2S.TYPE,
                StationC2S.STREAM_CODEC,
                StationC2S::handle);
        builder.playToServer(
                CombatModeC2S.TYPE,
                CombatModeC2S.STREAM_CODEC,
                CombatModeC2S::handle);
        builder.playToServer(
                CancelInteractionC2S.TYPE,
                CancelInteractionC2S.STREAM_CODEC,
                CancelInteractionC2S::handle);
        builder.playToServer(
                LearnPerkC2S.TYPE,
                LearnPerkC2S.STREAM_CODEC,
                LearnPerkC2S::handle);
        builder.playToClient(
                SkillsS2C.TYPE,
                SkillsS2C.STREAM_CODEC,
                SkillsS2C::handle);
        builder.playToClient(
                StaminaS2C.TYPE,
                StaminaS2C.STREAM_CODEC,
                StaminaS2C::handle);
        builder.playToClient(
                CombatDataS2C.TYPE,
                CombatDataS2C.STREAM_CODEC,
                CombatDataS2C::handle);
        builder.playToServer(
                AttackStartC2S.TYPE,
                AttackStartC2S.STREAM_CODEC,
                AttackStartC2S::handle);
        builder.playToServer(
                DodgeC2S.TYPE,
                DodgeC2S.STREAM_CODEC,
                DodgeC2S::handle);
        builder.playToServer(
                FistGuardC2S.TYPE,
                FistGuardC2S.STREAM_CODEC,
                FistGuardC2S::handle);
        builder.playToClient(
                WornS2C.TYPE,
                WornS2C.STREAM_CODEC,
                WornS2C::handle);
        builder.playToClient(
                StatusS2C.TYPE,
                StatusS2C.STREAM_CODEC,
                StatusS2C::handle);
        builder.playToClient(
                LockTargetS2C.TYPE,
                LockTargetS2C.STREAM_CODEC,
                LockTargetS2C::handle);
        builder.playToClient(
                HitFlowS2C.TYPE,
                HitFlowS2C.STREAM_CODEC,
                HitFlowS2C::handle);
        builder.playToClient(
                SwingS2C.TYPE,
                SwingS2C.STREAM_CODEC,
                SwingS2C::handle);
        builder.playToServer(
                AttackDirectionC2S.TYPE,
                AttackDirectionC2S.STREAM_CODEC,
                AttackDirectionC2S::handle);
        builder.playToServer(
                OpenInventoryC2S.TYPE,
                OpenInventoryC2S.STREAM_CODEC,
                OpenInventoryC2S::handle);
        builder.playToServer(
                MapTeleportC2S.TYPE,
                MapTeleportC2S.STREAM_CODEC,
                MapTeleportC2S::handle);

        builder.playToClient(
                MapExploredS2C.TYPE,
                MapExploredS2C.STREAM_CODEC,
                MapExploredS2C::handle);

        // timed interactions: registered on both sides (a dedicated server must know the channels); the client sets
        // what they do in TimingHooks
        builder.playToClient(ConfirmStartS2C.TYPE, ConfirmStartS2C.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> TimingHooks.onConfirmStart.accept(packet.durationTicks())));
        builder.playToClient(ConfirmCancelS2C.TYPE, ConfirmCancelS2C.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> TimingHooks.onConfirmCancel.run()));
        builder.playToClient(ConfirmCompleteS2C.TYPE, ConfirmCompleteS2C.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> TimingHooks.onConfirmComplete.run()));
        builder.playToClient(SwingArmS2C.TYPE, SwingArmS2C.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> TimingHooks.onSwingArm.accept(packet.entityId())));

        builder.playToClient(FoeStaminaS2C.TYPE, FoeStaminaS2C.STREAM_CODEC, FoeStaminaS2C::handle);
        builder.playToClient(ThreatS2C.TYPE, ThreatS2C.STREAM_CODEC, ThreatS2C::handle);

        builder.playToClient(InventoryPresetS2C.TYPE, InventoryPresetS2C.STREAM_CODEC, InventoryPresetS2C::handle);
        builder.playToServer(SettingC2S.TYPE, SettingC2S.STREAM_CODEC, SettingC2S::handle);

        // ConfigSyncS2C - registered here because it doesn't need client-side methods
        builder.playToClient(
                ConfigSyncS2C.TYPE,
                ConfigSyncS2C.STREAM_CODEC,
                ConfigSyncS2C::handle);
    }
}
