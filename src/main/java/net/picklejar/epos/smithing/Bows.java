package net.picklejar.epos.smithing;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public final class Bows {
    private static final float FULL_DRAW = 20;

    private Bows() {
    }

    private static float speed(ItemStack weapon) {
        ModularTools.Stats stats = ModularTools.shooter(weapon) == null ? null : ModularTools.stats(weapon);
        return stats == null ? 1 : stats.speed();
    }

    private static float power(ItemStack weapon) {
        ModularTools.Stats stats = ModularTools.shooter(weapon) == null ? null : ModularTools.stats(weapon);
        return stats == null ? 1 : stats.damage();
    }

    static float stiff(ItemStack weapon) {
        HeadKinds.Kind kind = ModularTools.shooter(weapon);
        return kind == null ? 0 : Math.max(0, (power(weapon) / kind.blow() - 0.95F) * 30);
    }

    public static float full(ItemStack weapon) {
        return FULL_DRAW / speed(weapon);
    }

    public static float drawn(ItemStack weapon, @Nullable LivingEntity holder) {
        if (weapon.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(weapon)) {
            return 2;
        }
        if (holder != null && Stringing.going(holder) && holder.getItemInHand(Stringing.hand(holder)) == weapon) {
            return Stringing.strung(weapon) ? -1 : Stringing.bend(holder);
        }
        if (holder == null || !holder.isUsingItem() || holder.getUseItem() != weapon) {
            return -1;
        }
        float ticks = holder.getTicksUsingItem() * speed(weapon);
        return Math.min(1, ticks / (weapon.getItem() instanceof CrossbowItem ? CrossbowItem.getChargeDuration(weapon, holder) : FULL_DRAW));
    }

    private static int hurried(Item item, ItemStack weapon, LivingEntity entity, int left) {
        int whole = item.getUseDuration(weapon, entity);
        return whole - Math.round((whole - left) * speed(weapon));
    }

    private static void describe(ItemStack stack, Consumer<Component> tooltip, TooltipFlag flag) {
        Stringing.describe(stack, tooltip);
        ModularTools.describeParts(stack, tooltip);
        if (ModularTools.stats(stack) instanceof ModularTools.Stats stats) {
            tooltip.accept(Component.translatable("smithing.epos.shot_stats", String.format("%.1f", full(stack) / 20),
                    Math.round(stats.damage() * 100)).withColor(0xA0A0A0));
        }
        Smithing.describe(stack, tooltip, flag.isAdvanced());
    }

    private static void settle(ItemStack stack) {
        if (!stack.has(Smithing.ASSEMBLY.get())) {
            ModularTools.rebuild(stack);
        }
    }

    public static final class Bow extends BowItem implements ModularTools.Assembled {
        public Bow(Item.Properties properties) {
            super(properties.stacksTo(1));
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            super.inventoryTick(stack, level, owner, slot);
            settle(stack);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            InteractionResult strings = Stringing.begin(player, hand, player.getItemInHand(hand));
            return strings != null ? strings : super.use(level, player, hand);
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int left) {
            return super.releaseUsing(stack, level, entity, hurried(this, stack, entity, left));
        }

        @Override
        protected void shoot(ServerLevel level, LivingEntity shooter, InteractionHand hand, ItemStack weapon, List<ItemStack> arrows,
                float power, float spread, boolean critical, @Nullable LivingEntity target) {
            super.shoot(level, shooter, hand, weapon, arrows, power * power(weapon), spread, critical, target);
        }

        @Override
        public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T owner, Consumer<Item> onBroken) {
            return ModularTools.wear(this, stack, amount, owner, onBroken);
        }

        @Override
        public boolean isBarVisible(ItemStack stack) {
            return ModularTools.weakest(stack) < 1;
        }

        @Override
        public int getBarWidth(ItemStack stack) {
            return ModularTools.barWidth(stack);
        }

        @Override
        public int getBarColor(ItemStack stack) {
            return ModularTools.barColor(stack);
        }

        @Override
        public Component getName(ItemStack stack) {
            return ModularTools.nameOf(stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
            describe(stack, tooltip, flag);
        }
    }

    public static final class Crossbow extends CrossbowItem implements ModularTools.Assembled {
        public Crossbow(Item.Properties properties) {
            super(properties.stacksTo(1));
        }

        @Override
        public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
            super.inventoryTick(stack, level, owner, slot);
            settle(stack);
        }

        @Override
        public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int left) {
            super.onUseTick(level, entity, stack, hurried(this, stack, entity, left));
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            InteractionResult strings = Stringing.begin(player, hand, player.getItemInHand(hand));
            return strings != null ? strings : super.use(level, player, hand);
        }

        @Override
        public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int left) {
            return super.releaseUsing(stack, level, entity, hurried(this, stack, entity, left));
        }

        @Override
        protected void shoot(ServerLevel level, LivingEntity shooter, InteractionHand hand, ItemStack weapon, List<ItemStack> bolts,
                float power, float spread, boolean critical, @Nullable LivingEntity target) {
            super.shoot(level, shooter, hand, weapon, bolts, power * power(weapon), spread, critical, target);
        }

        @Override
        public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T owner, Consumer<Item> onBroken) {
            return ModularTools.wear(this, stack, amount, owner, onBroken);
        }

        @Override
        public boolean isBarVisible(ItemStack stack) {
            return ModularTools.weakest(stack) < 1;
        }

        @Override
        public int getBarWidth(ItemStack stack) {
            return ModularTools.barWidth(stack);
        }

        @Override
        public int getBarColor(ItemStack stack) {
            return ModularTools.barColor(stack);
        }

        @Override
        public Component getName(ItemStack stack) {
            return ModularTools.nameOf(stack);
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
            describe(stack, tooltip, flag);
        }
    }
}
