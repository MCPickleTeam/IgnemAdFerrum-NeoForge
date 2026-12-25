package net.picklejar.ignemadferrum.network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public class PackRegistrat {
    @SubscribeEvent
    public void registerPayloads(RegisterPayloadHandlersEvent event) {
        var builder = event.registrar(ModList.get().getModContainerById(IgnemAdFerrum.MODID).orElseThrow()
                .getModInfo().getVersion().toString());

        builder.playToServer(
                HammerStrikeC2S.TYPE,
                HammerStrikeC2S.STREAM_CODEC,
                DoNotSpamition.limit(HammerStrikeC2S::handle));
        builder.playToServer(
                StationActionC2S.TYPE,
                StationActionC2S.STREAM_CODEC,
                DoNotSpamition.limit(StationActionC2S::handle));
        builder.playToServer(
                StationC2S.TYPE,
                StationC2S.STREAM_CODEC,
                DoNotSpamition.limit(StationC2S::handle));
        builder.playToClient(
                StationS2C.TYPE,
                StationS2C.STREAM_CODEC,
                StationS2C::handle);
        builder.playToServer(
                CombatModeC2S.TYPE,
                CombatModeC2S.STREAM_CODEC,
                DoNotSpamition.limit(CombatModeC2S::handle));
        builder.playToServer(
                CancelInteractionC2S.TYPE,
                CancelInteractionC2S.STREAM_CODEC,
                DoNotSpamition.limit(CancelInteractionC2S::handle));
        builder.playToServer(
                LearnPerkC2S.TYPE,
                LearnPerkC2S.STREAM_CODEC,
                DoNotSpamition.limit(LearnPerkC2S::handle));
        builder.playToClient(
                SkillsS2C.TYPE,
                SkillsS2C.STREAM_CODEC,
                SkillsS2C::handle);
        builder.playToClient(
                NoticeS2C.TYPE,
                NoticeS2C.STREAM_CODEC,
                NoticeS2C::handle);
        builder.playToClient(
                KnowledgeS2C.TYPE,
                KnowledgeS2C.STREAM_CODEC,
                KnowledgeS2C::handle);
        builder.playToClient(
                KnowledgeRulesS2C.TYPE,
                KnowledgeRulesS2C.STREAM_CODEC,
                KnowledgeRulesS2C::handle);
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
                DoNotSpamition.limit(AttackStartC2S::handle));
        builder.playToServer(
                DodgeC2S.TYPE,
                DodgeC2S.STREAM_CODEC,
                DoNotSpamition.limit(DodgeC2S::handle));
        builder.playToServer(
                FistGuardC2S.TYPE,
                FistGuardC2S.STREAM_CODEC,
                DoNotSpamition.limit(FistGuardC2S::handle));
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
                DoNotSpamition.limit(AttackDirectionC2S::handle));
        builder.playToServer(
                OpenInventoryC2S.TYPE,
                OpenInventoryC2S.STREAM_CODEC,
                DoNotSpamition.limit(OpenInventoryC2S::handle));
        builder.playToServer(
                OpenedC2S.TYPE,
                OpenedC2S.STREAM_CODEC,
                DoNotSpamition.limit(OpenedC2S::handle));
        builder.playToServer(
                MapTeleportC2S.TYPE,
                MapTeleportC2S.STREAM_CODEC,
                DoNotSpamition.limit(MapTeleportC2S::handle));

        builder.playToClient(
                MapExploredS2C.TYPE,
                MapExploredS2C.STREAM_CODEC,
                MapExploredS2C::handle);
        builder.playToClient(
                SettlementsS2C.TYPE,
                SettlementsS2C.STREAM_CODEC,
                SettlementsS2C::handle);

        builder.playToClient(ConfirmStartS2C.TYPE, ConfirmStartS2C.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> TimingHooks.onConfirmStart.accept(packet.durationTicks())));
        builder.playToClient(ConfirmCancelS2C.TYPE, ConfirmCancelS2C.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> TimingHooks.onConfirmCancel.run()));
        builder.playToClient(ConfirmCompleteS2C.TYPE, ConfirmCompleteS2C.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> TimingHooks.onConfirmComplete.run()));
        builder.playToClient(GatherS2C.TYPE, GatherS2C.STREAM_CODEC, GatherS2C::handle);
        builder.playToClient(SwingArmS2C.TYPE, SwingArmS2C.STREAM_CODEC,
                (packet, context) -> context.enqueueWork(() -> TimingHooks.onSwingArm.accept(packet.entityId())));

        builder.playToClient(SmithingDataS2C.TYPE, SmithingDataS2C.STREAM_CODEC, SmithingDataS2C::handle);
        builder.playToClient(FoeStaminaS2C.TYPE, FoeStaminaS2C.STREAM_CODEC, FoeStaminaS2C::handle);
        builder.playToClient(GuideS2C.TYPE, GuideS2C.STREAM_CODEC, GuideS2C::handle);
        builder.playToServer(CraftC2S.TYPE, CraftC2S.STREAM_CODEC, DoNotSpamition.limit(CraftC2S::handle));
        builder.playToClient(CraftS2C.TYPE, CraftS2C.STREAM_CODEC, CraftS2C::handle);
        builder.playToServer(BreakC2S.TYPE, BreakC2S.STREAM_CODEC, BreakC2S::handle);
        builder.playToClient(BreakS2C.TYPE, BreakS2C.STREAM_CODEC, BreakS2C::handle);
        builder.playToClient(TimerModulesS2C.TYPE, TimerModulesS2C.STREAM_CODEC, TimerModulesS2C::handle);
        builder.playToServer(RecipeAskC2S.TYPE, RecipeAskC2S.STREAM_CODEC, DoNotSpamition.limit(RecipeAskC2S::handle));
        builder.playToClient(RecipeShowS2C.TYPE, RecipeShowS2C.STREAM_CODEC, RecipeShowS2C::handle);
        builder.playToClient(HintsS2C.TYPE, HintsS2C.STREAM_CODEC, HintsS2C::handle);
        builder.playToClient(ThreatS2C.TYPE, ThreatS2C.STREAM_CODEC, ThreatS2C::handle);

        builder.playToClient(InventoryPresetS2C.TYPE, InventoryPresetS2C.STREAM_CODEC, InventoryPresetS2C::handle);
        builder.playToServer(SettingC2S.TYPE, SettingC2S.STREAM_CODEC, DoNotSpamition.limit(SettingC2S::handle));
        builder.playToServer(SitC2S.TYPE, SitC2S.STREAM_CODEC, DoNotSpamition.limit(SitC2S::handle));
        builder.playToClient(
                ConfigSyncS2C.TYPE,
                ConfigSyncS2C.STREAM_CODEC,
                ConfigSyncS2C::handle);
    }
}
