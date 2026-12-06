package net.picklejar.ignemadferrum.combat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.item.ModCreativeModeTabs;

/**
 * A fencing manual, as the skill books of Kingdom Come: read (right click), it teaches one combo and is used up. Its
 * tooltip tells the combo's blows, so a known one can still be looked up.
 */
public final class FencingManualItem extends Item {
    /** The manuals, registered by DataCraft from the catalog (common: SpecialItems): one for each combo but the known one. */
    public static final List<DeferredItem<FencingManualItem>> MANUALS = new ArrayList<>();

    static {
        for (Combos.Combo combo : Combos.ALL) {
            if (!combo.id().equals("cross_cut")) {
                MANUALS.add(DeferredItem.createItem(net.minecraft.resources.Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID,
                        "fencing_manual_" + combo.id())));
            }
        }
    }

    private final String comboId;

    public FencingManualItem(Properties properties, String comboId) {
        super(properties);
        this.comboId = comboId;
    }

    public Combos.Combo combo() {
        return Combos.byId(comboId);
    }

    public static void register(IEventBus modEventBus) {
        // the combo a manual teaches is its catalog payload
        dev.theroer.datacraft.neoforge.registry.ItemFactories.register("iaf:fencing_manual",
                (entry, properties) -> new FencingManualItem(properties, (String) entry.extras().payload()));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        Combos.Combo combo = combo();
        if (combo == null || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.FAIL;
        }
        if (!Combos.learn(serverPlayer, combo)) {
            Guard.tell(player, "combat.iaf.manual.known");
            return InteractionResult.FAIL;
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        player.sendSystemMessage(Component.translatable("combat.iaf.manual.learned",
                Component.translatable("combat.iaf.combo." + combo.id()), blows(combo)));
        ItemStack stack = player.getItemInHand(hand);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    /** A combo's blows in words: "right, left, then right". */
    public static Component blows(Combos.Combo combo) {
        return Component.translatable("combat.iaf.manual.blows",
                Component.translatable("combat.iaf.dir." + combo.opening().get(0).name().toLowerCase(java.util.Locale.ROOT)),
                Component.translatable("combat.iaf.dir." + combo.opening().get(1).name().toLowerCase(java.util.Locale.ROOT)),
                Component.translatable("combat.iaf.dir." + combo.finish().name().toLowerCase(java.util.Locale.ROOT)));
    }
}
