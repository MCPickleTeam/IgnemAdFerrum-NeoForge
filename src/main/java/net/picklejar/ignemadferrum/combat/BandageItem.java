package net.picklejar.ignemadferrum.combat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.item.ModCreativeModeTabs;

/**
 * A linen bandage: two seconds of binding (held right click) lessen bleeding and close the worst cut a little. It is
 * used up; it cannot be used with nothing to bind.
 */
public final class BandageItem extends Item {
    /** Registered by DataCraft from the catalog (common: SpecialItems), made by the factory below. */
    public static final DeferredItem<BandageItem> LINEN_BANDAGE =
            DeferredItem.createItem(net.minecraft.resources.Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "linen_bandage"));

    private static BandageItem make(Item.Properties properties) {
        return new BandageItem(properties.component(DataComponents.CONSUMABLE,
                    Consumable.builder().consumeSeconds(2.0F).animation(ItemUseAnimation.BRUSH)
                            .sound(SoundEvents.ARMOR_EQUIP_LEATHER).hasConsumeParticles(false).build()));
    }

    public BandageItem(Properties properties) {
        super(properties);
    }

    public static void register(IEventBus modEventBus) {
        dev.theroer.datacraft.neoforge.registry.ItemFactories.register("iaf:bandage", (entry, properties) -> make(properties));
    }

    /** Who each bandager is binding (another player), while the binding lasts. */
    private static final java.util.Map<java.util.UUID, java.util.UUID> PATIENTS = new java.util.HashMap<>();
    private static final double REACH = 3.5;

    /** Used on another player: their wounds are bound instead (the same two seconds, standing by them). */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player patient) || patient == player) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide()) {
            if (!Wounds.needsBandage(patient)) {
                Guard.tell(player, "combat.iaf.nothing_to_bandage_other");
                return InteractionResult.FAIL;
            }
            PATIENTS.put(player.getUUID(), patient.getUUID());
            Guard.tell(patient, "combat.iaf.being_bandaged", player.getDisplayName());
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        PATIENTS.remove(player.getUUID());
        if (!level.isClientSide() && !Wounds.needsBandage(player)) {
            Guard.tell(player, "combat.iaf.nothing_to_bandage");
            return InteractionResult.FAIL;
        }
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            java.util.UUID patientId = PATIENTS.remove(player.getUUID());
            if (patientId != null) {
                Player patient = player.level().getPlayerByUUID(patientId);
                if (patient == null || patient.distanceTo(player) > REACH || !Wounds.bandage(patient)) {
                    Guard.tell(player, "combat.iaf.bandage_failed");
                    return stack;                              // they went away: the bandage is kept
                }
                Guard.tell(player, "combat.iaf.bandaged_other", patient.getDisplayName());
                Guard.tell(patient, "combat.iaf.bandaged_by", player.getDisplayName());
            } else if (Wounds.bandage(player)) {
                Guard.tell(player, "combat.iaf.bandaged");
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
