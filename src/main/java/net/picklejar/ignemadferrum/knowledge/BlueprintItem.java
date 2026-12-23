package net.picklejar.ignemadferrum.knowledge;

import com.mojang.serialization.Codec;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public final class BlueprintItem extends Item {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, IgnemAdFerrum.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<String>>> GRANTS =
            COMPONENTS.registerComponentType("blueprint", builder -> builder.persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())));

    public BlueprintItem(Properties properties) {
        super(properties);
    }

    static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
        ItemFactories.register("iaf:blueprint", (entry, properties) -> new BlueprintItem(properties));
    }

    private static List<String> grants(ItemStack stack) {
        return stack.getOrDefault(GRANTS.get(), List.of());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (Knowledge.off()) {
            return InteractionResult.FAIL;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            List<String> grants = grants(stack);
            return !grants.isEmpty() && Knowledge.known(player).containsAll(grants) ? InteractionResult.FAIL : InteractionResult.SUCCESS;
        }
        Set<String> before = Knowledge.known(serverPlayer);
        Knowledge.grant(serverPlayer, grants(stack), KnowledgeSources.BLUEPRINT);
        KnowledgeSources.fire(serverPlayer, KnowledgeSources.BLUEPRINT, stack);
        if (Knowledge.known(serverPlayer).size() == before.size()) {
            return InteractionResult.FAIL;
        }
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        for (String id : grants(stack)) {
            tooltip.accept(Knowledge.name(id).copy().withStyle(ChatFormatting.GRAY));
        }
    }
}
