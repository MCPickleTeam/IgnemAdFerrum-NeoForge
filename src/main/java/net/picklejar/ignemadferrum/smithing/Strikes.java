package net.picklejar.ignemadferrum.smithing;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.picklejar.ignemadferrum.api.IafEvents;
import net.picklejar.ignemadferrum.combat.AttackDirection;
import net.picklejar.ignemadferrum.combat.Stamina;
import net.picklejar.ignemadferrum.combat.Swing;
import net.picklejar.ignemadferrum.network.SwingS2C;
import net.picklejar.ignemadferrum.settings.Features;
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
    // ticks from raise to blow
    private static final int WINDUP = 9;
    // breath per blow for a noob (master pays half)
    private static final double COST = 10.0;
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private record Pending(BlockPos anvil, Vec3 hit, long landsAt) {
    }

    private Strikes() {
    }

    private static final ThreadLocal<Boolean> PROBING = ThreadLocal.withInitial(() -> false);

    // claim mods (FTB Chunks, OPAC) block via the left click event, our blows come by packet so ask them the same way.
    // the blow IS a left click, client just doesnt send it as one
    public static boolean mayWork(ServerPlayer player, BlockPos pos) {
        if (!player.level().mayInteract(player, pos)) {
            return false;  // spawn protection
        }
        PROBING.set(true);
        try {
            return !NeoForge.EVENT_BUS.post(new PlayerInteractEvent.LeftClickBlock(player, pos, net.minecraft.core.Direction.UP,
                    PlayerInteractEvent.LeftClickBlock.Action.START)).isCanceled();
        } finally {
            PROBING.set(false);
        }
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Strikes::onTick);
        NeoForge.EVENT_BUS.addListener(Strikes::onLeftClick);
    }

    // hammer doesnt mine, left click = blow (client sends HammerStrikeC2S), mining stopped both sides
    private static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (!PROBING.get() && Hammers.is(event.getEntity().getMainHandItem())) {
            event.setCanceled(true);
        }
    }

    // raised, blow lands a bit later
    public static void raise(ServerPlayer player, BlockPos anvil, Vec3 hit) {
        if (PENDING.containsKey(player.getUUID()) || !Hammers.is(player.getMainHandItem())
                || player.distanceToSqr(anvil.getCenter()) > 30 || !mayWork(player, anvil)) {
            return;
        }
        if (!Stamina.spend(player, COST * (1 - 0.5 * (Skills.level(player, Skill.SMITHING) - 1) / 19.0))) {
            Smithing.tell(player, "smithing.iaf.out_of_breath");
            return;
        }
        hit = checked(player, anvil, hit);
        // overhead swing anim
        Swing.broadcast(player, SwingS2C.ATTACK, AttackDirection.TOP, WINDUP + 4, Swing.style(player.getMainHandItem()));
        PENDING.put(player.getUUID(), new Pending(anvil.immutable(), hit, player.level().getGameTime() + WINDUP));
    }

    // dont trust the client point. we get our own from the eyes n from the leaned-in view (client can be anywhere between
    // or not lean), take the clients only if its on that line close enough, else ours
    private static Vec3 checked(ServerPlayer player, BlockPos anvil, Vec3 claimed) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        double face = anvil.getY() + 0.95;
        Vec3 target = Vec3.atBottomCenterOf(anvil).add(0, 1.0, 0);
        Vec3 to = target.subtract(eye);
        Vec3 flat = new Vec3(to.x, 0, to.z);
        double reach = Math.min(0.35, Math.max(0, flat.length() - 0.55));
        Vec3 lean = (flat.lengthSqr() < 1e-6 ? Vec3.ZERO : flat.normalize().scale(reach))
                .add(0, -0.18, 0);
        Vec3 plain = onFace(eye, look, face);
        Vec3 leaned = onFace(eye.add(lean), look, face);
        if (plain == null) {
            return claimed;  // looking up, misses anyway
        }
        if (leaned == null) {
            leaned = plain;
        }
        // claimed point vs segment plain..leaned
        Vec3 seg = leaned.subtract(plain);
        double t = seg.lengthSqr() < 1e-9 ? 0 : Math.clamp(claimed.subtract(plain).dot(seg) / seg.lengthSqr(), 0, 1);
        Vec3 nearest = plain.add(seg.scale(t));
        return claimed.distanceTo(nearest) <= 0.12 ? claimed : nearest;
    }

    private static Vec3 onFace(Vec3 from, Vec3 look, double y) {
        if (Math.abs(look.y) < 1e-4) {
            return null;
        }
        double k = (y - from.y) / look.y;
        return k <= 0 || k > 6 ? null : from.add(look.scale(k));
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
                    bloomery.strike(player);  // done bloomery gets broken open
                } else if (!Crushing.blow(player, (ServerLevel) player.level(), pos, player.level().getBlockState(pos))) {
                    // other blocks get a dull hit (stony ore breaks, see Crushing)
                    var state = player.level().getBlockState(pos);
                    player.level().playSound(null, pos, state.getSoundType(player.level(), pos, player).getHitSound(), SoundSource.BLOCKS, 0.8F, 0.7F);
                    ((ServerLevel) player.level()).sendParticles(new BlockParticleOption(
                            ParticleTypes.BLOCK, state), pos.getX() + 0.5, pos.getY() + 1.0,
                            pos.getZ() + 0.5, 6, 0.25, 0.05, 0.25, 0.05);
                }
            }
            return true;
        });
    }

    private static void land(ServerPlayer player, ServerLevel level, BlockPos pos, AnvilBlockEntity anvil, Vec3 hit) {
        RandomSource random = level.getRandom();
        ItemStack piece = anvil.piece();
        AnvilWork.Work work = AnvilWork.of(piece);
        Metals.Metal metal = Metals.of(piece);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.95;
        double z = pos.getZ() + 0.5;
        if (piece.isEmpty() || work == null || (metal == null && !work.cold())) {
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3F, 1.6F);  // bare anvil rings
            return;
        }
        if (work.cold()) {
            // cold work (charcoal to dust), hit till it gives
            float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
            float progress = piece.getOrDefault(Smithing.WORK.get(), 0.0F) + (0.8F + 0.4F * skill) * (0.9F + random.nextFloat() * 0.2F);
            if (work.result().contains("dust")) {
                level.playSound(null, pos, SoundEvents.BASALT_HIT, SoundSource.BLOCKS, 0.8F, 1.2F);
                level.sendParticles(ParticleTypes.SMOKE, hit.x, y, hit.z, 6, 0.1, 0.05, 0.1, 0.02);  // black dust
            } else {
                level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.9F, 1.3F);  // wire to rings
            }
            level.blockEvent(pos, anvil.getBlockState().getBlock(), 1, 0);
            Skills.gain(player, Skill.SMITHING, 0.5);
            if (progress >= work.strikes()) {
                ItemStack result = work.make(random);
                piece.shrink(1);
                anvil.setPiece(piece.isEmpty() ? ItemStack.EMPTY : piece);
                Block.popResource(level, pos.above(), result);
            } else {
                piece.set(Smithing.WORK.get(), progress);
                anvil.setPiece(piece);
            }
            return;
        }
        if (Skills.level(player, Skill.SMITHING) < work.skill()) {
            // faction make (moremian blade), smith must know it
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
        player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        Skills.gain(player, Skill.SMITHING, 2.0);
        if (t < metal.workMin() * 0.55F) {
            // cold iron, piece suffers
            Quality.add(piece, -2);
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 1.4F);
            Smithing.tell(player, "smithing.iaf.too_cold");
            anvil.setPiece(piece);
            return;
        }
        boolean working = t >= metal.workMin() && t <= metal.workMax();
        // how close to the mark decides most, a bit of luck stays
        float aim = anvil.accuracy(hit);
        float roll = 0.9F + random.nextFloat() * 0.2F;
        float done = roll * (0.45F + 0.75F * aim) * (0.8F + 0.5F * skill) * (working ? 1.0F : 0.55F)
                / Math.max(0.2F, metal.hardness());
        // grade follows the hand not the lvl: only true blows raise it n the finer the piece the truer they gotta be.
        // rhythm raises faster, a miss breaks it. sloppy blows ruin it at any lvl, even a master hammering anywhere makes junk.
        // lvl only caps how far u can carry it, past that a true blow helps only now n then
        if (!Features.on(Features.Feature.SMITHING_AIM)) {
            aim = 1.0F;  // aim off: every blow true, skill still caps
        }
        int was = Quality.of(piece);
        float needed = 0.55F + 0.35F * Math.min(1, was / 100.0F);  // fair wants near, legendary dead on
        int quality;
        if (t > metal.burns()) {
            quality = -4;
            anvil.streak = 0;
        } else if (!working) {
            quality = -2;  // too cold, cracks n laps
            anvil.streak = 0;
        } else if (aim >= needed) {
            anvil.streak++;
            int smithLevel = Skills.level(player, Skill.SMITHING);
            float reach = 35 + 3.2F * smithLevel;  // lvl1 ~38, lvl4 ~48, lvl20 ~99
            float chance = was < reach ? 1.0F : (float) Math.exp(-(was - reach) / 6.0);
            quality = random.nextFloat() < chance ? 1 + Math.min(2, (anvil.streak - 1) / 3) : 0;
        } else if (aim >= 0.3F) {
            quality = was > 40 && random.nextFloat() < 0.5F ? -1 : 0;  // close but not true, fine piece suffers
            anvil.streak = 0;
        } else {
            quality = aim <= 0.0F ? -3 : -2;  // astray: dent, cold shut
            anvil.streak = 0;
        }
        Quality.set(piece, Math.max(0, Math.min(100, was + quality)));
        float progress = piece.getOrDefault(Smithing.WORK.get(), 0.0F) + done;
        Heat.set(piece, t - (12 + random.nextFloat() * 8) * (1 - 0.4F * skill), now);
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.45F + 0.25F * aim, 0.85F + random.nextFloat() * 0.35F);
        level.sendParticles(ParticleTypes.SMALL_FLAME, hit.x, y, hit.z, 4 + (int) (aim * 8), 0.1, 0.05, 0.1, 0.07);
        level.sendParticles(ParticleTypes.LAVA, hit.x, y, hit.z, aim > 0.7F ? 3 : 1, 0.08, 0.02, 0.08, 0);
        level.blockEvent(pos, anvil.getBlockState().getBlock(), 1, 0);  // piece jumps
        anvil.newMark(random);
        // welded in on finish (plate on ingot, nuggets on blade): from the anvil or the smiths stuff
        boolean welded = work.with() != null && anvil.extra().getCount() >= work.withCount();
        if (progress >= work.strikes() * (1.5F - 0.6F * skill) && work.with() != null && !welded && !takeWith(player, work.with(), work.withCount())) {
            // massive head wants its 2nd piece on at the end, none here
            piece.set(Smithing.WORK.get(), progress);
            anvil.setPiece(piece);
            player.sendOverlayMessage(Component.translatable("smithing.iaf.need_with",
                    new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(work.with()))).getHoverName(),
                    work.withCount()));
            return;
        }
        if (progress >= work.strikes() * (1.5F - 0.6F * skill)) {
            if (welded) {
                anvil.takeExtra();  // welded in
            }
            ItemStack result = work.make(random);
            Heat.set(result, Heat.of(piece, now), now);
            Quality.set(result, Quality.of(piece));
            if (anvil.streak >= 3) {
                Quality.roll(result, skill, random);  // in rhythm, good hand may lift a grade
            }
            result.remove(Smithing.WEAR.get());  // forged anew, wear gone
            NeoForge.EVENT_BUS.post(new IafEvents.Forged(player, result, work.form()));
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

    // takes one from the smiths stuff (2nd piece of a massive head), false if none
    private static boolean takeWith(Player player, String id, int count) {
        var item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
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
