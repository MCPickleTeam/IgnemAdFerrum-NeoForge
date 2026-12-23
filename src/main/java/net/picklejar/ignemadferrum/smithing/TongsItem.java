package net.picklejar.ignemadferrum.smithing;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.fluids.CauldronFluidContent;

public class TongsItem extends Item {
    public TongsItem(Properties properties) {
        super(properties);
    }

    public static ItemStack held(ItemStack tongs) {
        var held = tongs.get(Smithing.TONGS_HELD.get());
        return held == null ? ItemStack.EMPTY : held.copyOne();
    }

    public static boolean loaded(ItemStack stack) {
        return stack.getItem() instanceof TongsItem && stack.has(Smithing.TONGS_HELD.get());
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickBlock event) -> {
            var state = event.getLevel().getBlockState(event.getPos());
            if (loaded(event.getItemStack()) && event.getLevel().getBlockEntity(event.getPos()) != null && !Smithing.station(state.getBlock())
                    && !(state.getBlock() instanceof MouldBlock) && state.getMenuProvider(event.getLevel(), event.getPos()) == null) {
                refuse(event.getEntity());
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.EntityInteract event) -> {
            if (loaded(event.getItemStack()) && keeps(event.getTarget())) {
                refuse(event.getEntity());
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.EntityInteractSpecific event) -> {
            if (loaded(event.getItemStack()) && keeps(event.getTarget())) {
                refuse(event.getEntity());
                event.setCancellationResult(InteractionResult.FAIL);
                event.setCanceled(true);
            }
        });
    }

    private static boolean keeps(Entity target) {
        return target instanceof ItemFrame || target instanceof ArmorStand;
    }

    static void refuse(Player player) {
        if (!player.level().isClientSide()) {
            Smithing.tell(player, "smithing.iaf.tongs_loaded");
        }
    }

    @Override
    public boolean canFitInsideContainerItems(ItemStack stack) {
        return !loaded(stack) && super.canFitInsideContainerItems(stack);
    }

    public static void hold(ItemStack tongs, ItemStack piece) {
        if (!piece.isEmpty() && tongs.isDamageableItem() && piece.has(Smithing.HEAT.get())) {
            tongs.setDamageValue(tongs.getDamageValue() + 1);
            if (tongs.getDamageValue() >= tongs.getMaxDamage()) {
                tongs.shrink(1);
                return;
            }
        }
        if (piece.isEmpty()) {
            tongs.remove(Smithing.TONGS_HELD.get());
        } else {
            tongs.set(Smithing.TONGS_HELD.get(), ItemContainerContents.fromItems(List.of(piece)));
        }
    }

    public static ItemStack in(Player player, ItemStack used) {
        if (used.getItem() instanceof TongsItem) {
            return used;
        }
        ItemStack other = player.getOffhandItem();
        return other.getItem() instanceof TongsItem && Metals.of(used) == null ? other : null;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        ItemStack tongs = context.getItemInHand();
        ItemStack held = held(tongs);
        if (player == null || held.isEmpty()) {
            return InteractionResult.PASS;
        }
        var state = level.getBlockState(context.getClickedPos());
        var cauldron = CauldronFluidContent.getForBlock(state.getBlock());
        if (cauldron != null && cauldron.fluid == Fluids.WATER) {
            if (level instanceof ServerLevel server) {
                quench(server, context.getClickedPos(), held);
                hold(tongs, held);
                if (server.getRandom().nextFloat() < 0.15F && state.getBlock() instanceof LayeredCauldronBlock) {
                    LayeredCauldronBlock.lowerFillLevel(state, server, context.getClickedPos());
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide()) {
            var at = context.getClickLocation();
            var entity = new ItemEntity(level, at.x, at.y + 0.05, at.z, held);
            entity.setDeltaMovement(0, 0, 0);
            entity.setPickUpDelay(20);
            level.addFreshEntity(entity);
            hold(tongs, ItemStack.EMPTY);
            level.playSound(null, context.getClickedPos(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6F, 0.9F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack tongs = player.getItemInHand(hand);
        ItemStack held = held(tongs);
        if (held.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                if (Heat.burns(held, level.getGameTime())) {
                    Smithing.tell(player, "smithing.iaf.still_hot");
                } else {
                    player.getInventory().placeItemBackInInventory(held);
                    hold(tongs, ItemStack.EMPTY);
                }
            }
            return InteractionResult.SUCCESS;
        }
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() == HitResult.Type.BLOCK && level.getFluidState(hit.getBlockPos()).is(Fluids.WATER)) {
            if (level instanceof ServerLevel server) {
                quench(server, hit.getBlockPos(), held);
                hold(tongs, held);
            }
            return InteractionResult.SUCCESS;
        }
        if (!level.isClientSide()) {
            player.drop(held, false);
            hold(tongs, ItemStack.EMPTY);
        }
        return InteractionResult.SUCCESS;
    }

    static void quench(ServerLevel level, BlockPos pos, ItemStack piece) {
        if (Heat.of(piece, level.getGameTime()) > 100) {
            level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.2, 0.1, 0.2, 0.02);
        }
        Heat.set(piece, Heat.AIR, level.getGameTime());
    }

    @Override
    public Component getName(ItemStack stack) {
        ItemStack held = held(stack);
        return held.isEmpty() ? super.getName(stack)
                : Component.translatable("item.iaf.tongs.holding", super.getName(stack), held.getHoverName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip,
            TooltipFlag flag) {
        ItemStack held = held(stack);
        if (!held.isEmpty()) {
            Smithing.describe(held, tooltip, flag.isAdvanced());
        }
    }
}
