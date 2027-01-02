package net.picklejar.epos.equipment;

import net.neoforged.neoforge.common.NeoForgeMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.CombatData;
import net.picklejar.epos.combat.Exposure;
import net.picklejar.epos.combat.Wounds;
import net.picklejar.epos.settings.Features;

public final class Soiling {
    public static final TagKey<EntityType<?>> BLOODLESS =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(Epos.MODID, "bloodless"));
    public static final String DIRT = "epos_dirt";
    public static final String BLOOD = "epos_blood";
    public static final String WET = "epos_wet";

    public static final double DIRTY_AT = 0.2;
    public static final double FILTHY_AT = 0.5;
    public static final double BLOODY_AT = 0.12;
    public static final double SOAKED_IN_BLOOD_AT = 0.35;
    public static final double WET_AT = 0.2;

    private Soiling() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Soiling::onTick);
        NeoForge.EVENT_BUS.addListener(Soiling::onStrike);
        NeoForge.EVENT_BUS.addListener(Soiling::onUseBlock);
        NeoForge.EVENT_BUS.addListener((LivingFallEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && event.getDistance() > 3.5) {
                rolled(player, Math.min(0.25, 0.04 * (event.getDistance() - 3)));
            }
        });
    }

    public static double get(ItemStack stack, String key) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? 0 : data.copyTag().getFloatOr(key, 0F);
    }

    public static boolean set(ItemStack stack, String key, double value) {
        double clamped = Math.max(0, Math.min(1, value));
        if (Math.abs(clamped - get(stack, key)) < 1e-4) {
            return false;
        }
        if (clamped < 0.005) {
            if (get(stack, key) == 0) {
                return false;
            }
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(key));
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            if (data != null && data.isEmpty()) {
                stack.remove(DataComponents.CUSTOM_DATA);
            }
        } else {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putFloat(key, (float) clamped));
        }
        return true;
    }

    public static boolean add(ItemStack stack, String key, double amount) {
        return !stack.isEmpty() && stack.getItem() instanceof EquipmentItem && set(stack, key, get(stack, key) + amount);
    }

    public static EquipmentItem.Stats whole(ItemStack stack, EquipmentItem.Stats stats) {
        stats = new EquipmentItem.Stats(stats.warmth(), stats.weight() * net.picklejar.epos.smithing.Upgrades.mixed(stack, metal -> metal.heft()));
        for (var upgrade : net.picklejar.epos.smithing.Upgrades.on(stack)) {
            stats = stats.plus(new EquipmentItem.Stats(upgrade.warmth(), net.picklejar.epos.smithing.Upgrades.weight(upgrade, stack)));
        }
        return stats;
    }

    public static EquipmentItem.Stats effective(ItemStack stack, EquipmentItem.Stats stats) {
        stats = whole(stack, stats);
        if (EquipmentItem.broken(stack)) {
            stats = new EquipmentItem.Stats(stats.warmth() * EquipmentItem.BROKEN_SHARE, stats.weight());
        } else {
            stats = new EquipmentItem.Stats(stats.warmth() * net.picklejar.epos.combat.WeaponWear.holds(stack), stats.weight());
        }
        double wet = get(stack, WET);
        if (wet <= 0) {
            return stats;
        }
        double soaks = stats.warmth() > 0 ? 0.35 : 0.05;
        return new EquipmentItem.Stats(stats.warmth() * (1 - 0.6 * wet), stats.weight() * (1 + soaks * wet));
    }

    public static List<ItemStack> zone(Player player, int zone) {
        List<ItemStack> layers = new ArrayList<>();
        for (int layer = 0; layer <= 3; layer++) {
            for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
                if (kind.zone == zone && kind.layer == layer) {
                    ItemStack stack = Wounds.worn(player, kind);
                    if (stack.getItem() instanceof EquipmentItem) {
                        layers.add(stack);
                    }
                }
            }
        }
        return layers;
    }

    public static ItemStack outer(Player player, int zone) {
        List<ItemStack> layers = zone(player, zone);
        return layers.isEmpty() ? ItemStack.EMPTY : layers.get(layers.size() - 1);
    }

    public static double visible(Player player, String key) {
        double sum = 0;
        int zones = 0;
        for (int zone = 0; zone < Wounds.ZONES; zone++) {
            ItemStack stack = outer(player, zone);
            if (!stack.isEmpty()) {
                sum += get(stack, key);
                zones++;
            }
        }
        return zones == 0 ? 0 : sum / Math.max(3, zones);
    }

    public static double wetness(Player player) {
        double most = 0;
        double sum = 0;
        int count = 0;
        for (int zone = 0; zone < Wounds.ZONES; zone++) {
            for (ItemStack stack : zone(player, zone)) {
                double wet = get(stack, WET);
                most = Math.max(most, wet);
                sum += wet;
                count++;
            }
        }
        return count == 0 ? 0 : Math.max(sum / count, most * 0.6);
    }

    public static void cut(Player player, int zone, double damage) {
        if (!Features.on(Features.Feature.SOILING)) {
            return;
        }
        List<ItemStack> layers = zone(player, zone);
        double amount = Math.min(0.5, 0.15 + damage * 0.04);
        for (ItemStack stack : layers) {
            add(stack, BLOOD, amount);
            amount *= 0.5;
        }
    }

    public static void bleeding(Player player, int zone, int level) {
        if (!Features.on(Features.Feature.SOILING)) {
            return;
        }
        double amount = 0.012 * level;
        for (ItemStack stack : zone(player, zone)) {
            double before = get(stack, BLOOD);
            add(stack, BLOOD, amount);
            if (before < 0.6) {
                return;
            }
            amount *= 0.6;
        }
    }

    private static void onStrike(LivingDamageEvent.Post event) {
        var target = event.getEntity();
        if (event.getHealthDamage() < 1.0F || target.level().isClientSide() || target.typeHolder().is(BLOODLESS)
                || !(event.getSource().getEntity() instanceof Player player) || event.getSource().getDirectEntity() != player) {
            return;
        }
        ItemStack weapon = player.getMainHandItem();
        if (CombatData.isWeapon(weapon) && player.distanceTo(target) < 2.6 && CombatData.weapon(weapon).panel().strike() < 1.0) {
            splash(player, Math.min(0.08, event.getHealthDamage() * 0.01));
        }
    }

    public static void splash(Player player, double amount) {
        if (!Features.on(Features.Feature.SOILING)) {
            return;
        }
        add(outer(player, Wounds.TORSO), BLOOD, amount);
        add(outer(player, Wounds.ARMS), BLOOD, amount * 0.8);
        add(outer(player, Wounds.HEAD), BLOOD, amount * 0.3);
    }

    public static void rolled(Player player, double amount) {
        if (!Features.on(Features.Feature.SOILING)) {
            return;
        }
        if (!dirtyGround(player.level(), player.blockPosition().below())) {
            amount *= 0.3;
        }
        add(outer(player, Wounds.TORSO), DIRT, amount);
        add(outer(player, Wounds.LEGS), DIRT, amount);
        add(outer(player, Wounds.ARMS), DIRT, amount * 0.6);
        add(outer(player, Wounds.FEET), DIRT, amount);
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!Features.on(Features.Feature.SOILING)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0 || player.isSpectator()) {
            return;
        }
        Level level = player.level();
        double depth = player.getFluidTypeHeight(NeoForgeMod.WATER_TYPE.value());
        boolean under = player.isUnderWater();
        boolean[] inWater = {under, depth > 1.1 || player.isSwimming(), depth > 1.1 || player.isSwimming(),
                depth > 0.45, depth > 0.05};
        boolean rain = player.isInWaterOrRain() && !player.isInWater();
        double dry = dryRate(player);
        BlockPos below = player.getOnPos();
        double moved = player.getKnownSpeed().horizontalDistance();
        boolean walking = player.onGround() && moved > 0.03 && !player.isPassenger();
        boolean earth = walking && dirtyGround(level, below);
        boolean muddy = earth && (rain || level.getBlockState(below).is(Blocks.MUD));

        for (int zone = 0; zone < Wounds.ZONES; zone++) {
            List<ItemStack> layers = zone(player, zone);
            for (int i = 0; i < layers.size(); i++) {
                ItemStack stack = layers.get(i);
                boolean outermost = i == layers.size() - 1;
                if (inWater[zone]) {
                    set(stack, WET, 1.0);
                    add(stack, DIRT, -0.06);
                    add(stack, BLOOD, -0.08);
                } else if (rain) {
                    add(stack, WET, outermost ? 0.05 : 0.015);
                    add(stack, BLOOD, outermost ? -0.004 : 0);
                } else {
                    double thick = stack.getItem() instanceof EquipmentItem item && item.stats().warmth() >= 2 ? 0.5 : 1;
                    add(stack, WET, -dry * thick);
                }
            }
            if (earth && (zone == Wounds.FEET || zone == Wounds.LEGS)) {
                double amount = (player.isSprinting() ? 0.004 : 0.002) * (muddy ? 3 : 1) * (zone == Wounds.FEET ? 1 : 0.4);
                add(outer(player, zone), DIRT, amount);
            }
        }
        if (player.isCrouching() && earth) {
            add(outer(player, Wounds.LEGS), DIRT, 0.002);
        }
        if (player.tickCount % 100 == 0) {
            PlayerEquipment.of(player).setChanged();
        }
    }

    private static double dryRate(ServerPlayer player) {
        Level level = player.level();
        BlockPos pos = player.blockPosition();
        double rate = 0.004;
        float temperature = level.getBiome(pos).value().getBaseTemperature();
        rate *= Math.max(0.5, Math.min(2.0, 0.6 + temperature));
        if (level.isBrightOutside() && level.canSeeSky(pos)) {
            rate *= 1.8;
        }
        if (Exposure.fireside(level, player).dries()) {
            rate *= 4;
        }
        return rate;
    }

    private static boolean dirtyGround(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.SOUL_SAND)
                || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.CLAY) || state.is(BlockTags.SNOW);
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || !player.getMainHandItem().isEmpty() || !state.is(Blocks.WATER_CAULDRON)) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (event.getLevel().isClientSide()) {
            return;
        }
        boolean any = false;
        for (int zone = 0; zone < Wounds.ZONES; zone++) {
            for (ItemStack stack : zone(player, zone)) {
                any |= get(stack, DIRT) > 0 || get(stack, BLOOD) > 0;
                set(stack, DIRT, get(stack, DIRT) - 0.6);
                set(stack, BLOOD, get(stack, BLOOD) - 0.6);
                add(stack, WET, 0.5);
            }
        }
        if (any) {
            LayeredCauldronBlock.lowerFillLevel(state, event.getLevel(), event.getPos());
            event.getLevel().playSound(null, event.getPos(), SoundEvents.GENERIC_SPLASH, SoundSource.PLAYERS, 0.8F, 1.0F);
            PlayerEquipment.of(player).setChanged();
        }
    }
}
