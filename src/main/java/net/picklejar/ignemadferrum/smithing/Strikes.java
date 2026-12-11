package net.picklejar.ignemadferrum.smithing;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.Stamina;
import net.picklejar.ignemadferrum.combat.Swing;
import net.picklejar.ignemadferrum.network.SwingS2C;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

/**
 * Beating with a hammer. A hammer does not mine: a left click with it at a block starts a blow; the hammer is raised (as a
 * blow in a fight, the same windup) and comes down a moment later, if the smith still stands at the anvil. Each blow
 * costs breath, cools the piece, and by plain chance with a few multipliers moves the work on and the quality up or
 * down:
 * <ul>
 *   <li>a mark on the piece (a small glowing ring, a new one after each blow) shows where to strike: how near the
 *       blow falls to it (aim 0..1) decides most of the work and the quality, a little chance stays;</li>
 *   <li>work = 0.9..1.1 × (0.45 + 0.75 × aim) × (0.8 + 0.5 × smithing) × (0.55 out of the working heat) / hardness,
 *       against what the piece needs × (1.5 for a novice .. 0.9 for a master); a blow costs 10 breath (a master 5)
 *       and cools the piece 12..20 °C (a master less);</li>
 *   <li>quality: up for a true blow in the working heat (more often for a better smith), down for one gone astray,
 *       down out of the working heat, much down when burnt; on cold metal a blow does nothing but harm.</li>
 * </ul>
 * When the work reaches what the piece needs ({@link AnvilWork}), it becomes the thing, as hot and as good as it was.
 */
public final class Strikes {
    /** Ticks from raising the hammer to the blow. */
    private static final int WINDUP = 9;
    /** Breath a blow costs a novice (a master pays half). */
    private static final double COST = 10.0;
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private record Pending(BlockPos anvil, net.minecraft.world.phys.Vec3 hit, long landsAt) {
    }

    private Strikes() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Strikes::onTick);
        NeoForge.EVENT_BUS.addListener(Strikes::onLeftClick);
    }

    /**
     * A hammer does not mine: a left click with it at a block is a blow (the client sends HammerStrikeC2S), so the
     * mining is stopped on both sides.
     */
    private static void onLeftClick(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.LeftClickBlock event) {
        if (Hammers.is(event.getEntity().getMainHandItem())) {
            event.setCanceled(true);
        }
    }

    /** The hammer raised at a block (a left click with it): the blow lands a moment later. */
    public static void raise(ServerPlayer player, BlockPos anvil, net.minecraft.world.phys.Vec3 hit) {
        if (PENDING.containsKey(player.getUUID()) || !Hammers.is(player.getMainHandItem())
                || player.distanceToSqr(anvil.getCenter()) > 30) {
            return;
        }
        if (!Stamina.spend(player, COST * (1 - 0.5 * (Skills.level(player, Skill.SMITHING) - 1) / 19.0))) {
            Smithing.tell(player, "smithing.iaf.out_of_breath");
            return;
        }
        // the hammer goes up as for an overhead blow
        Swing.broadcast(player, SwingS2C.ATTACK, AttackDirection.TOP, WINDUP + 4, Swing.style(player.getMainHandItem()));
        PENDING.put(player.getUUID(), new Pending(anvil.immutable(), hit, player.level().getGameTime() + WINDUP));
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) {
            return;
        }
        PENDING.entrySet().removeIf(entry -> {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                return true;
            }
            if (player.level().getGameTime() < entry.getValue().landsAt()) {
                return false;
            }
            BlockPos pos = entry.getValue().anvil();
            if (player.distanceToSqr(pos.getCenter()) < 30 && Hammers.is(player.getMainHandItem())) {
                if (player.level().getBlockEntity(pos) instanceof AnvilBlockEntity anvil) {
                    land(player, (ServerLevel) player.level(), pos, anvil, entry.getValue().hit());
                } else if (player.level().getBlockEntity(pos) instanceof BloomeryBlockEntity bloomery) {
                    bloomery.strike(player);                           // a finished bloomery is broken open
                } else if (!Crushing.blow(player, (ServerLevel) player.level(), pos, player.level().getBlockState(pos))) {
                    // any other block takes a dull blow (a block of stony ore breaks into ore, see Crushing)
                    var state = player.level().getBlockState(pos);
                    player.level().playSound(null, pos, state.getSoundType().getHitSound(), net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.7F);
                    ((ServerLevel) player.level()).sendParticles(new net.minecraft.core.particles.BlockParticleOption(
                            net.minecraft.core.particles.ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 1.0,
                            pos.getZ() + 0.5, 6, 0.25, 0.05, 0.25, 0.05);
                }
            }
            return true;
        });
    }

    private static void land(ServerPlayer player, ServerLevel level, BlockPos pos, AnvilBlockEntity anvil, net.minecraft.world.phys.Vec3 hit) {
        RandomSource random = level.getRandom();
        ItemStack piece = anvil.piece();
        AnvilWork.Work work = AnvilWork.of(piece);
        Metals.Metal metal = Metals.of(piece);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.95;
        double z = pos.getZ() + 0.5;
        if (piece.isEmpty() || work == null || (metal == null && !work.cold())) {
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3F, 1.6F);   // the bare anvil rings
            return;
        }
        if (work.cold()) {
            // work without heat (charcoal beaten to dust): blow after blow until it gives
            float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
            float progress = piece.getOrDefault(Smithing.WORK.get(), 0.0F) + (0.8F + 0.4F * skill) * (0.9F + random.nextFloat() * 0.2F);
            if (work.result().contains("dust")) {
                level.playSound(null, pos, SoundEvents.BASALT_HIT, SoundSource.BLOCKS, 0.8F, 1.2F);
                level.sendParticles(ParticleTypes.SMOKE, hit.x, y, hit.z, 6, 0.1, 0.05, 0.1, 0.02);   // black dust
            } else {
                level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.9F, 1.3F);   // wire cut into rings
            }
            level.blockEvent(pos, anvil.getBlockState().getBlock(), 1, 0);
            Skills.gain(player, Skill.SMITHING, 0.5);
            if (progress >= work.strikes()) {
                ItemStack result = work.make(random);
                piece.shrink(1);
                anvil.setPiece(piece.isEmpty() ? ItemStack.EMPTY : piece);
                net.minecraft.world.level.block.Block.popResource(level, pos.above(), result);
            } else {
                piece.set(Smithing.WORK.get(), progress);
                anvil.setPiece(piece);
            }
            return;
        }
        if (Skills.level(player, Skill.SMITHING) < work.skill()) {
            // a land's own make (a Moremian blade): the smith must know how
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3F, 1.5F);
            player.sendOverlayMessage(Component.translatable("smithing.iaf.need_skill", work.skill()));
            return;
        }
        if (piece.getCount() < work.inputCount()) {
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3F, 1.5F);
            player.sendOverlayMessage(Component.translatable("smithing.iaf.need_more", work.inputCount() - piece.getCount(), piece.getHoverName()));
            return;
        }
        long now = level.getGameTime();
        float t = Heat.of(piece, now);
        float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
        player.getMainHandItem().hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        Skills.gain(player, Skill.SMITHING, 2.0);
        if (t < metal.workMin() * 0.55F) {
            // cold iron: the blow jars, the piece suffers
            Quality.add(piece, -2);
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 1.4F);
            Smithing.tell(player, "smithing.iaf.too_cold");
            anvil.setPiece(piece);
            return;
        }
        boolean working = t >= metal.workMin() && t <= metal.workMax();
        // how near the mark the blow fell decides most of it; a little chance stays
        float aim = anvil.accuracy(hit);
        float roll = 0.9F + random.nextFloat() * 0.2F;
        float done = roll * (0.45F + 0.75F * aim) * (0.8F + 0.5F * skill) * (working ? 1.0F : 0.55F)
                / Math.max(0.2F, metal.hardness());
        // the grade follows the hand, not the level: only true blows raise it, and the finer the piece already is, the
        // truer a blow must be to count; true blows in a row (a rhythm kept) raise it faster, a miss breaks the rhythm.
        // Blows gone astray spoil it whatever the smith's level: a master who hammers anywhere makes a wretched piece.
        // The level sets how far the hand can carry a piece: past it a true blow raises it only now and then.
        if (!net.picklejar.ignemadferrum.settings.Features.on(net.picklejar.ignemadferrum.settings.Features.Feature.SMITHING_AIM)) {
            aim = 1.0F;                                        // aiming turned off: every blow counts as true; the skill still bounds it
        }
        int was = Quality.of(piece);
        float needed = 0.55F + 0.35F * Math.min(1, was / 100.0F);              // Fair asks for a near blow, Legendary for a dead-on one
        int quality;
        if (t > metal.burns()) {
            quality = -4;
            anvil.streak = 0;
        } else if (!working) {
            quality = -2;                                                       // worked too cold: it cracks and laps
            anvil.streak = 0;
        } else if (aim >= needed) {
            anvil.streak++;
            int smithLevel = Skills.level(player, Skill.SMITHING);
            float reach = 35 + 3.2F * smithLevel;                                    // level 1: ~38 .. level 4: ~48 .. 20: ~99
            float chance = was < reach ? 1.0F : (float) Math.exp(-(was - reach) / 6.0);
            quality = random.nextFloat() < chance ? 1 + Math.min(2, (anvil.streak - 1) / 3) : 0;
        } else if (aim >= 0.3F) {
            quality = was > 40 && random.nextFloat() < 0.5F ? -1 : 0;           // near but not true: a fine piece suffers
            anvil.streak = 0;
        } else {
            quality = aim <= 0.0F ? -3 : -2;                                    // gone astray: a dent, a cold shut
            anvil.streak = 0;
        }
        Quality.set(piece, Math.max(0, Math.min(100, was + quality)));
        float progress = piece.getOrDefault(Smithing.WORK.get(), 0.0F) + done;
        Heat.set(piece, t - (12 + random.nextFloat() * 8) * (1 - 0.4F * skill), now);
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.45F + 0.25F * aim, 0.85F + random.nextFloat() * 0.35F);
        level.sendParticles(ParticleTypes.SMALL_FLAME, hit.x, y, hit.z, 4 + (int) (aim * 8), 0.1, 0.05, 0.1, 0.07);
        level.sendParticles(ParticleTypes.LAVA, hit.x, y, hit.z, aim > 0.7F ? 3 : 1, 0.08, 0.02, 0.08, 0);
        level.blockEvent(pos, anvil.getBlockState().getBlock(), 1, 0);   // the piece jumps under the hammer
        anvil.newMark(random);
        // what is welded in as it is finished (a plate on the ingot, nuggets on the blade): laid on the anvil, or else
        // from the smith's things
        boolean welded = work.with() != null && anvil.extra().getCount() >= work.withCount();
        if (progress >= work.strikes() * (1.5F - 0.6F * skill) && work.with() != null && !welded && !takeWith(player, work.with(), work.withCount())) {
            // a massive head wants its second piece welded on at the end (a plate onto the ingot): none at hand
            piece.set(Smithing.WORK.get(), progress);
            anvil.setPiece(piece);
            player.sendOverlayMessage(Component.translatable("smithing.iaf.need_with",
                    new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(work.with()))).getHoverName(),
                    work.withCount()));
            return;
        }
        if (progress >= work.strikes() * (1.5F - 0.6F * skill)) {
            if (welded) {
                anvil.takeExtra();                              // the plate laid on is welded in
            }
            ItemStack result = work.make(random);
            Heat.set(result, Heat.of(piece, now), now);
            Quality.set(result, Quality.of(piece));
            if (anvil.streak >= 3) {
                Quality.roll(result, skill, random);            // finished in rhythm: a skilled hand may lift it a grade
            }
            result.remove(Smithing.WEAR.get());                 // forged anew: its wear is gone
            anvil.setPiece(result);
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.4F, 1.1F);
            player.sendOverlayMessage(Component.translatable("smithing.iaf.done", result.getHoverName(),
                    Quality.name(Quality.of(result))));
            Skills.gain(player, Skill.SMITHING, 10.0);
        } else {
            piece.set(Smithing.WORK.get(), progress);
            anvil.setPiece(piece);
            player.sendOverlayMessage(Component.translatable("smithing.iaf.progress",
                    Math.min(99, Math.round(progress / (work.strikes() * (1.5F - 0.6F * skill)) * 100)), Quality.of(piece), Math.round(Heat.of(piece, now))));
        }
    }

    /** Takes one of this from the smith's things (the second piece of a massive head); false if there is none. */
    private static boolean takeWith(net.minecraft.world.entity.player.Player player, String id, int count) {
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(id));
        var inventory = player.getInventory();
        if (inventory.countItem(item) < count) {
            return false;
        }
        int left = count;
        for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
            if (inventory.getItem(i).is(item)) {
                int used = Math.min(left, inventory.getItem(i).getCount());
                inventory.getItem(i).shrink(used);
                left -= used;
            }
        }
        return true;
    }
}
