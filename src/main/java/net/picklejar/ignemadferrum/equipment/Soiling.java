package net.picklejar.ignemadferrum.equipment;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.picklejar.ignemadferrum.combat.Wounds;

/**
 * Dirt, blood and wet on what is worn, as in Kingdom Come: they sit on the clothes, not the skin. Walking on earth,
 * sand or mud dirties the shoes and trousers (more when running, more on wet ground); a fall or a dodge rolls the
 * body in it. A cut bloodies the clothes of the wounded zone from the inside out, and bleeding soaks them further;
 * cutting a foe close splashes the outer clothes. Water wets the layers it reaches (rain the outer ones, wading the
 * legs, swimming all) and washes dirt and blood out; a water cauldron washes everything at once. Wet clothes dry by
 * themselves, faster in sun and warmth and by a fire, slower when thick; while wet they keep less warm and weigh
 * more. The player's dirty, bloody and wet states are read off what can be seen of them: the outermost thing worn
 * on each zone (for wet, everything worn).
 */
public final class Soiling {
    public static final String DIRT = "iaf_dirt";
    public static final String BLOOD = "iaf_blood";
    public static final String WET = "iaf_wet";

    /** Shown as dirty / bloody / wet from these shares of the visible clothes. */
    public static final double DIRTY_AT = 0.2;
    public static final double FILTHY_AT = 0.5;
    public static final double BLOODY_AT = 0.12;
    public static final double SOAKED_IN_BLOOD_AT = 0.35;
    public static final double WET_AT = 0.2;

    private Soiling() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Soiling::onTick);
        NeoForge.EVENT_BUS.addListener(Soiling::onUseBlock);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingFallEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player && event.getDistance() > 3.5) {
                rolled(player, Math.min(0.25, 0.04 * (event.getDistance() - 3)));    // a hard landing rolls in the dirt
            }
        });
    }

    // ---- the values on one thing ----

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

    /** What a thing keeps warm and weighs as it is now: wet clothes warm less and weigh more. */
    public static EquipmentItem.Stats effective(ItemStack stack, EquipmentItem.Stats stats) {
        double wet = get(stack, WET);
        if (wet <= 0) {
            return stats;
        }
        double soaks = stats.warmth() > 0 ? 0.35 : 0.05;     // cloth drinks water, metal hardly
        return new EquipmentItem.Stats(stats.warmth() * (1 - 0.6 * wet), stats.weight() * (1 + soaks * wet));
    }

    // ---- what is worn where ----

    /** The things worn on a zone (0 head .. 4 feet), innermost first. */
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

    /** The outermost thing on a zone, or empty. */
    public static ItemStack outer(Player player, int zone) {
        List<ItemStack> layers = zone(player, zone);
        return layers.isEmpty() ? ItemStack.EMPTY : layers.get(layers.size() - 1);
    }

    /** How dirty, bloody or wet the player looks: the visible (outermost) clothes, zone by zone. */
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
        return zones == 0 ? 0 : sum / Math.max(3, zones);   // one dirty glove does not make a dirty man
    }

    /** How wet what is worn is, all layers together (the wettest zone counts most). */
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

    // ---- blood ----

    /** A cut on a zone: blood on the clothes next to the skin, and through to the outer ones if it is a bad one. */
    public static void cut(Player player, int zone, double damage) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.SOILING)) {
            return;
        }
        List<ItemStack> layers = zone(player, zone);
        double amount = Math.min(0.5, 0.15 + damage * 0.04);
        for (ItemStack stack : layers) {
            add(stack, BLOOD, amount);
            amount *= 0.5;
        }
    }

    /** Bleeding soaks the clothes of the cut zones, inside out. */
    public static void bleeding(Player player, int zone, int level) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.SOILING)) {
            return;
        }
        double amount = 0.012 * level;
        for (ItemStack stack : zone(player, zone)) {
            double before = get(stack, BLOOD);
            add(stack, BLOOD, amount);
            if (before < 0.6) {
                return;                                        // soaks through only once the inner layer is full
            }
            amount *= 0.6;
        }
    }

    /** A foe cut close by: a splash on the outer clothes of the body and arms. */
    public static void splash(Player player, double amount) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.SOILING)) {
            return;
        }
        add(outer(player, Wounds.TORSO), BLOOD, amount);
        add(outer(player, Wounds.ARMS), BLOOD, amount * 0.8);
        add(outer(player, Wounds.HEAD), BLOOD, amount * 0.3);
    }

    /** A roll on the ground (a dodge, a fall): earth on the body and legs. */
    public static void rolled(Player player, double amount) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.SOILING)) {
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

    // ---- each second ----

    private static void onTick(PlayerTickEvent.Post event) {
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.SOILING)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0 || player.isSpectator()) {
            return;
        }
        Level level = player.level();
        double depth = player.getFluidHeight(FluidTags.WATER);
        boolean under = player.isUnderWater();
        // how far up the water reaches: feet, legs, body and arms, head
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
                    add(stack, DIRT, -0.06);                   // washing in the water
                    add(stack, BLOOD, -0.08);
                } else if (rain) {
                    add(stack, WET, outermost ? 0.05 : 0.015);
                    add(stack, BLOOD, outermost ? -0.004 : 0);
                } else {
                    double thick = stack.getItem() instanceof EquipmentItem item && item.stats().warmth() >= 2 ? 0.5 : 1;
                    add(stack, WET, -dry * thick);
                }
            }
            // earth underfoot: the shoes, then the trousers, from the ground up
            if (earth && (zone == Wounds.FEET || zone == Wounds.LEGS)) {
                double amount = (player.isSprinting() ? 0.004 : 0.002) * (muddy ? 3 : 1) * (zone == Wounds.FEET ? 1 : 0.4);
                add(outer(player, zone), DIRT, amount);
            }
        }
        if (player.isCrouching() && earth) {
            add(outer(player, Wounds.LEGS), DIRT, 0.002);
        }
        if (player.tickCount % 100 == 0) {
            PlayerEquipment.of(player).setChanged();          // the owner sees it in tooltips and the condition screen
        }
    }

    /** How fast clothes dry here (per second, of a fully wet thing): sun and warmth help, a fire most. */
    private static double dryRate(ServerPlayer player) {
        Level level = player.level();
        BlockPos pos = player.blockPosition();
        double rate = 0.004;                                   // about four minutes in shade
        float temperature = level.getBiome(pos).value().getBaseTemperature();
        rate *= Math.max(0.5, Math.min(2.0, 0.6 + temperature));
        if (level.isBrightOutside() && level.canSeeSky(pos)) {
            rate *= 1.8;
        }
        if (nearFire(level, pos)) {
            rate *= 4;
        }
        return rate;
    }

    private static boolean nearFire(Level level, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 2, 3))) {
            BlockState state = level.getBlockState(at);
            if (state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES) && state.getValue(
                    net.minecraft.world.level.block.CampfireBlock.LIT) || state.is(Blocks.LAVA)
                    || state.is(Blocks.FURNACE) && state.getValue(net.minecraft.world.level.block.FurnaceBlock.LIT)) {
                return true;
            }
        }
        return false;
    }

    private static boolean dirtyGround(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL)
                || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH) || state.is(Blocks.SOUL_SAND)
                || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.CLAY) || state.is(BlockTags.SNOW);
    }

    /** A water cauldron, used with an empty hand while crouching: everything worn is washed (and gets wet). */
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
