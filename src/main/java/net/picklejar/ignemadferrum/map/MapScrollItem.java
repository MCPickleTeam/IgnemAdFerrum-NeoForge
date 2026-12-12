package net.picklejar.ignemadferrum.map;

import com.mojang.serialization.Codec;
import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.item.ModCreativeModeTabs;

/**
 * A map scroll of one biome pack (named in its {@link #PACK} component). Reading it charts the region on the
 * player's world map: the clouds over it clear and its outline shows, but the paper stays blank until walked.
 * The tooltip tells what the region is like: land or water, its climate and how varied its land is.
 */
public final class MapScrollItem extends Item {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, IgnemAdFerrum.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> PACK =
            COMPONENTS.registerComponentType("map_pack",
                    builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    // registered by DataCraft from the catalog (common: SpecialItems), made by the factory below
    public static final DeferredItem<MapScrollItem> MAP_SCROLL =
            DeferredItem.createItem(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "map_scroll"));

    public MapScrollItem(Properties properties) {
        super(properties);
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
        ItemFactories.register("iaf:map_scroll", (entry, properties) -> new MapScrollItem(properties));
        modEventBus.addListener(MapScrollItem::fillCreativeTab);
    }

    // a scroll of the given pack
    public static ItemStack of(String pack) {
        ItemStack stack = new ItemStack(MAP_SCROLL.get());
        stack.set(PACK.get(), pack);
        return stack;
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES
                    || ModCreativeModeTabs.is(event.getTabKey(), "iaf_travel_tab")) {
            for (String pack : MapPackInfo.all().keySet()) {
                event.accept(of(pack));
            }
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        String pack = stack.get(PACK.get());
        return pack == null ? super.getName(stack) : Component.translatable("item.iaf.map_scroll.named", pack);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        String pack = stack.get(PACK.get());
        if (pack == null) {
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (!MapExploration.chart(serverPlayer, pack)) {
                serverPlayer.sendSystemMessage(Component.translatable("map.iaf.already_charted", pack)
                        .withStyle(ChatFormatting.GRAY), true);
                return InteractionResult.FAIL;
            }
            serverPlayer.sendSystemMessage(Component.translatable("map.iaf.charted", pack)
                    .withStyle(ChatFormatting.GOLD), true);
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        MapPackInfo.Pack pack = MapPackInfo.get(stack.get(PACK.get()));
        if (pack == null) {
            return;
        }
        tooltip.accept(Component.translatable(pack.water() ? "map.iaf.scroll.water" : "map.iaf.scroll.land")
                .withStyle(ChatFormatting.GRAY));
        if (!pack.water()) {
            String warmth = pack.temperature() < 0.3 ? "cold" : pack.temperature() < 0.6 ? "temperate"
                    : pack.temperature() < 0.9 ? "warm" : "hot";
            String wetness = pack.downfall() < 0.3 ? "dry" : pack.downfall() < 0.7 ? "moderate" : "wet";
            tooltip.accept(Component.translatable("map.iaf.scroll.climate",
                    Component.translatable("map.iaf.scroll.warmth." + warmth),
                    Component.translatable("map.iaf.scroll.wetness." + wetness)).withStyle(ChatFormatting.GRAY));
            tooltip.accept(Component.translatable("map.iaf.scroll.lands", pack.biomes())
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.accept(Component.translatable("map.iaf.scroll.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
