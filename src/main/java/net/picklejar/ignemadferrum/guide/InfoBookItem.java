package net.picklejar.ignemadferrum.guide;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.util.function.Consumer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class InfoBookItem extends Item {
    public static volatile Consumer<ItemStack> openOnClient;

    public InfoBookItem(Properties properties) {
        super(properties);
    }

    public static void register() {
        ItemFactories.register("iaf:info_book", (entry, properties) -> new InfoBookItem(properties));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        Consumer<ItemStack> open = openOnClient;
        if (level.isClientSide() && open != null) {
            open.accept(player.getItemInHand(hand));
        }
        return InteractionResult.SUCCESS;
    }
}
