package net.picklejar.epos.smithing;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.equipment.Sheathing;

public final class Visor {
    public static final String FACE = "visor";
    private static final int TICKS = 12;
    private static final float LIFTED = 0.58F;

    private Visor() {
    }

    public static boolean on(ItemStack helmet) {
        return FACE.equals(helmet.get(Smithing.FACE.get()));
    }

    public static boolean raised(ItemStack helmet) {
        return on(helmet) && Boolean.TRUE.equals(helmet.get(Smithing.VISOR_UP.get()));
    }

    public static void toggle(ServerPlayer player) {
        ItemStack helmet = Wounds.worn(player, EquipmentSlotKind.HELMET);
        if (on(helmet)) {
            boolean up = !raised(helmet);
            Sheathing.move(player, Sheathing.HEAD, up, TICKS, LIFTED, done -> turn(done, up));
        }
    }

    private static void turn(ServerPlayer player, boolean up) {
        ItemStack helmet = Wounds.worn(player, EquipmentSlotKind.HELMET);
        if (!on(helmet) || raised(helmet) == up) {
            return;
        }
        if (up) {
            helmet.set(Smithing.VISOR_UP.get(), true);
        } else {
            helmet.remove(Smithing.VISOR_UP.get());
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.7F, up ? 1.3F : 1.0F);
    }
}
