package net.picklejar.ignemadferrum.combat;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * Blood on the blade, as in Kingdom Come: a weapon that wounds something with blood in it shows it (its bloodied
 * model), and keeps it until washed off (held in water or rain for a few seconds) or, after a day, dried and flaked
 * away. Foes' weapons get bloody on the player too.
 */
public final class WeaponBlood {
    /** Things that do not bleed (bones, iron, snow, slime, spirits); data-pack tag {@code iaf:bloodless}. */
    public static final TagKey<EntityType<?>> BLOODLESS =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bloodless"));
    private static final String KEY = "iaf_blood";
    private static final long FLAKES_AFTER = 24000;
    private static final int WASH_TICKS = 60;

    private WeaponBlood() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(WeaponBlood::onDamage);
        NeoForge.EVENT_BUS.addListener(WeaponBlood::onPlayerTick);
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity target = event.getEntity();
        if (event.getHealthDamage() < 1.0F || target.level().isClientSide()
                || target.getType().builtInRegistryHolder().is(BLOODLESS)
                || !(event.getSource().getEntity() instanceof LivingEntity attacker)
                || event.getSource().getDirectEntity() != attacker) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (CombatData.isWeapon(weapon)) {
            bloody(weapon, target.level().getGameTime());
        }
        // cutting a foe close splashes the cutter's clothes
        if (attacker instanceof Player player && CombatData.isWeapon(weapon) && attacker.distanceTo(target) < 2.6
                && CombatData.weapon(weapon).panel().strike() < 1.0) {
            net.picklejar.ignemadferrum.equipment.Soiling.splash(player, Math.min(0.08, event.getHealthDamage() * 0.01));
        }
    }

    /** Marks a weapon bloody (from now). */
    public static void bloody(ItemStack weapon, long now) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.WEAPON_BLOOD)) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, weapon, tag -> tag.putLong(KEY, now));
        weapon.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(true), List.of(), List.of()));
    }

    public static boolean isBloody(ItemStack weapon) {
        CustomData data = weapon.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().contains(KEY);
    }

    /** Washes the blood off. */
    public static void clean(ItemStack weapon) {
        if (!isBloody(weapon)) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, weapon, tag -> tag.remove(KEY));
        CustomData data = weapon.get(DataComponents.CUSTOM_DATA);
        if (data != null && data.isEmpty()) {
            weapon.remove(DataComponents.CUSTOM_DATA);
        }
        weapon.remove(DataComponents.CUSTOM_MODEL_DATA);
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 20 != 0) {
            return;
        }
        long now = player.level().getGameTime();
        for (ItemStack stack : List.of(player.getMainHandItem(), player.getOffhandItem())) {
            if (!isBloody(stack)) {
                continue;
            }
            CompoundTag tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
            long since = tag.getLongOr(KEY, now);
            if (now - since > FLAKES_AFTER) {
                clean(stack);
            } else if (player.isInWaterOrRain()) {
                // a few seconds in water or rain wash it: counted from when it got wet
                long wetSince = tag.getLongOr(KEY + "_wet", now);
                if (!tag.contains(KEY + "_wet")) {
                    CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putLong(KEY + "_wet", now));
                } else if (now - wetSince >= WASH_TICKS) {
                    CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.remove(KEY + "_wet"));
                    clean(stack);
                }
            } else if (tag.contains(KEY + "_wet")) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.remove(KEY + "_wet"));
            }
        }
    }
}
