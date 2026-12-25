package net.picklejar.ignemadferrum.furniture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SignApplicator;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public record SignItem(ItemStack stack, boolean fixed) {
    private static final SignItem NONE = new SignItem(ItemStack.EMPTY, false);
    private static final MapCodec<SignItem> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("stack").forGetter(SignItem::stack),
            Codec.BOOL.optionalFieldOf("fixed", false).forGetter(SignItem::fixed)
    ).apply(instance, SignItem::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, SignItem> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, SignItem::stack, ByteBufCodecs.BOOL, SignItem::fixed, SignItem::new);

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, IgnemAdFerrum.MODID);
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, IgnemAdFerrum.MODID);
    private static final Supplier<AttachmentType<SignItem>> HUNG = ATTACHMENTS.register("sign_item",
            () -> AttachmentType.builder(() -> NONE).serialize(CODEC).sync(STREAM_CODEC).build());
    private static final Supplier<MapCodec<Dropped>> DROPPED = LOOT_MODIFIERS.register("sign_item", () -> Dropped.CODEC);

    static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
        LOOT_MODIFIERS.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(SignItem::use);
    }

    public static ItemStack on(SignBlockEntity sign) {
        return sign.getExistingData(HUNG).orElse(NONE).stack();
    }

    public static void fix(SignBlockEntity sign, ItemStack stack) {
        sign.setData(HUNG, new SignItem(stack, true));
    }

    private static void use(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player.isSpectator() || !player.mayBuild() || !(event.getLevel().getBlockEntity(event.getPos()) instanceof SignBlockEntity sign)
                || sign.isWaxed()) {
            return;
        }
        ItemStack held = event.getItemStack();
        boolean hung = !on(sign).isEmpty();
        boolean takes = hung && player.isSecondaryUseActive() && player.getMainHandItem().isEmpty() && held.isEmpty();
        boolean hangs = !hung && !player.isSecondaryUseActive() && !held.isEmpty()
                && !(held.getItem() instanceof SignApplicator) && !(held.getItem() instanceof HangingSignItem);
        if (!takes && !hangs) {
            return;
        }
        if (!event.getLevel().isClientSide()) {
            if (takes) {
                player.getInventory().placeItemBackInInventory(on(sign));
                sign.removeData(HUNG);
            } else {
                sign.setData(HUNG, new SignItem(held.consumeAndReturn(1, player), false));
            }
            SoundEvent sound = takes ? SoundEvents.ITEM_FRAME_REMOVE_ITEM : SoundEvents.ITEM_FRAME_ADD_ITEM;
            event.getLevel().playSound(null, event.getPos(), sound, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static final class Dropped extends LootModifier {
        private static final MapCodec<Dropped> CODEC = RecordCodecBuilder.mapCodec(
                instance -> codecStart(instance).apply(instance, Dropped::new));

        private Dropped(LootItemCondition[] conditions, int priority) {
            super(conditions, priority);
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            if (context.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof SignBlockEntity sign) {
                sign.getExistingData(HUNG).filter(hung -> !hung.fixed()).ifPresent(hung -> loot.add(hung.stack().copy()));
            }
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return DROPPED.get();
        }
    }
}
