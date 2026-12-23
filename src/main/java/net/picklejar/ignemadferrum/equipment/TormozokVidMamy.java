package net.picklejar.ignemadferrum.equipment;

import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.settings.Features;

public final class TormozokVidMamy {
    private static final ResourceKey<LootTable> TABLE = ResourceKey.create(Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "gameplay/start_kit"));
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<Boolean>> GIVEN = ATTACHMENT_TYPES.register("start_kit",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL.fieldOf("given")).copyOnDeath().build());

    private TormozokVidMamy() {
    }

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && Features.on(Features.Feature.START_KIT)
                    && !player.getData(GIVEN.get()) && !player.isCreative() && !player.isSpectator()
                    && player.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) == 0) {
                player.setData(GIVEN.get(), true);
                give(player);
            }
        });
    }

    private static void give(ServerPlayer player) {
        LootParams params = new LootParams.Builder(player.level()).withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.GIFT);
        for (ItemStack stack : player.level().getServer().reloadableRegistries().getLootTable(TABLE).getRandomItems(params)) {
            if (!wear(player, stack) && !player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
        }
    }

    private static boolean wear(ServerPlayer player, ItemStack stack) {
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            if (!(stack.getItem() instanceof EquipmentItem item) || item.kind() != kind) {
                continue;
            }
            if (kind.vanilla != null && player.getItemBySlot(kind.vanilla).isEmpty()) {
                player.setItemSlot(kind.vanilla, stack);
                return true;
            }
            PlayerEquipment equipment = PlayerEquipment.of(player);
            if (kind.vanilla == null && equipment.get(kind).isEmpty()) {
                equipment.setItem(kind.keptIndex(), stack);
                return true;
            }
        }
        return false;
    }
}
