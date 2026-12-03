package net.picklejar.ignemadferrum.map;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * The chronicle of Terrumbra: a book whose pages tell of the territories the player has set foot in. Opening it is
 * the client's business ({@link #openOnClient}, set by the client).
 */
public final class LoreBookItem extends Item {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(IgnemAdFerrum.MODID);
    public static final DeferredItem<LoreBookItem> LORE_BOOK =
            ITEMS.registerItem("lore_book", LoreBookItem::new, properties -> properties.stacksTo(1));

    public static volatile Runnable openOnClient;

    public LoreBookItem(Properties properties) {
        super(properties);
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        modEventBus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
                event.accept(LORE_BOOK.get());
            }
        });
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            Runnable open = openOnClient;
            if (open != null) {
                open.run();
            }
        }
        return InteractionResult.SUCCESS;
    }
}
