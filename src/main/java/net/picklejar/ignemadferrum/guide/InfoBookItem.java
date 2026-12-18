package net.picklejar.ignemadferrum.guide;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.util.function.Consumer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class InfoBookItem extends Item {
    public static volatile Consumer<String> openOnClient;
    private final String book;

    public InfoBookItem(Properties properties, String book) {
        super(properties);
        this.book = book;
    }

    public static void register() {
        ItemFactories.register("iaf:info_book", (entry, properties) -> new InfoBookItem(properties,
                entry.extras().payload() instanceof String book ? book : null));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        Consumer<String> open = openOnClient;
        if (level.isClientSide() && open != null) {
            open.accept(book != null ? book : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this).toString());
        }
        return InteractionResult.SUCCESS;
    }
}
