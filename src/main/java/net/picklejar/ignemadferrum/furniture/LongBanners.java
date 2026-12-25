package net.picklejar.ignemadferrum.furniture;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

import java.util.ArrayList;
import java.util.List;

public final class LongBanners {
    private static final ResourceKey<CreativeModeTab> TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB,
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "iaf_wood_tab"));
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(IgnemAdFerrum.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(IgnemAdFerrum.MODID);
    private static final List<DeferredBlock<LongBannerBlock>> BANNERS = new ArrayList<>();
    private static final List<DeferredItem<LongBannerItem>> HELD = new ArrayList<>();

    private LongBanners() {
    }

    public static void register(IEventBus modEventBus) {
        for (DyeColor color : DyeColor.values()) {
            String id = color.getName() + "_long_banner";
            DeferredBlock<LongBannerBlock> block = BLOCKS.registerBlock(id, properties -> new LongBannerBlock(color, properties),
                    () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                            .noCollision().strength(1.0F).sound(SoundType.WOOD).ignitedByLava());
            BANNERS.add(block);
            HELD.add(ITEMS.registerItem(id, properties -> new LongBannerItem(block.get(), properties),
                    () -> new Item.Properties().useBlockDescriptionPrefix().stacksTo(16)
                            .component(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY)));
        }
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        modEventBus.addListener((BlockEntityTypeAddBlocksEvent event) ->
                event.modify(BlockEntityType.BANNER, BANNERS.stream().map(DeferredBlock::get).toArray(Block[]::new)));
        modEventBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().equals(TAB)) {
                HELD.forEach(event::accept);
            }
        });
    }
}
