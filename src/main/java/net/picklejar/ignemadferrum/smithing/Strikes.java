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
import net.picklejar.ignemadferrum.handler.ServerState;
import net.picklejar.ignemadferrum.network.SwingS2C;
import net.picklejar.ignemadferrum.settings.Features;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

public final class Strikes {
    private static final int WINDUP = 9;
    private static final double COST = 10.0;
    private static final int WELD_BLOWS = 3;
    private static final int BIT_BLOWS = 2;
    private static final Map<UUID, Pending> PENDING = ServerState.perServer(new HashMap<>());

    private record Pending(BlockPos anvil, Vec3 hit, float markX, float markZ, long landsAt, double time) {
    }

    private Strikes() {
    }

    private static final ThreadLocal<Boolean> PROBING = ThreadLocal.withInitial(() -> false);

    public static boolean struck(net.minecraft.world.level.Level level, BlockPos pos) {
        var entity = level.getBlockEntity(pos);
        return entity instanceof AnvilBlockEntity || Crushing.crushes(level.getBlockState(pos));
    }

    public static boolean mayWork(ServerPlayer player, BlockPos pos) {
        if (!player.level().mayInteract(player, pos)) {
            return false;
        }
        PROBING.set(true);
        try {
            return !NeoForge.EVENT_BUS.post(new PlayerInteractEvent.LeftClickBlock(player, pos, net.minecraft.core.Direction.UP,
                    PlayerInteractEvent.LeftClickBlock.Action.START)).isCanceled();
        } finally {
            PROBING.set(false);
        }
    }

    private static void blow(ServerPlayer player) {
        Skills.gain(player, Skill.SMITHING, 0.2);
        Skills.gain(player, Skill.STRENGTH, 0.05);
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(Strikes::onTick);
        NeoForge.EVENT_BUS.addListener(Strikes::onLeftClick);
    }

    private static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (!PROBING.get() && Hammers.is(event.getEntity().getMainHandItem())) {
            event.setCanceled(true);
        }
    }

    public static void raise(ServerPlayer player, BlockPos anvil, Vec3 hit, float markX, float markZ, double time) {
        if (PENDING.containsKey(player.getUUID()) || !Hammers.is(player.getMainHandItem())
                || player.distanceToSqr(anvil.getCenter()) > 30 || !mayWork(player, anvil)) {
            return;
        }
        if (!Stamina.spend(player, COST * (1 - 0.5 * (Skills.level(player, Skill.SMITHING) - 1) / 19.0))) {
            return;
        }
        hit = checked(player, anvil, hit);
        Swing.broadcast(player, SwingS2C.ATTACK, AttackDirection.TOP, WINDUP + 4, Swing.style(player.getMainHandItem()));
        long now = player.level().getGameTime();
        double clicked = Math.abs(time - now) <= 20 ? time : now;
        PENDING.put(player.getUUID(), new Pending(anvil.immutable(), hit, markX, markZ, now + WINDUP, clicked));
    }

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
            return claimed;
        }
        if (leaned == null) {
            leaned = plain;
        }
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
                    anvil.seen(entry.getValue().markX(), entry.getValue().markZ());
                    land(player, (ServerLevel) player.level(), pos, anvil, entry.getValue().hit(), entry.getValue().time());
                } else if (!Crushing.blow(player, (ServerLevel) player.level(), pos, player.level().getBlockState(pos))) {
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

    private static void land(ServerPlayer player, ServerLevel level, BlockPos pos, AnvilBlockEntity anvil, Vec3 hit, double time) {
        RandomSource random = level.getRandom();
        ItemStack piece = anvil.piece();
        AnvilWork.Work work = AnvilWork.of(piece, player);
        Metals.Metal metal = Metals.of(piece);
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 0.95;
        double z = pos.getZ() + 0.5;
        if (!piece.isEmpty()) {
            var facing = anvil.getBlockState().getValue(AnvilBlock.FACING);
            double along = (hit.x - x) * facing.getStepX() + (hit.z - z) * facing.getStepZ();
            AnvilWork.Work guided = Shaping.guide(player, piece);
            boolean wantHorn = guided != null ? Shaping.horn(guided.form()) : along < -0.2;
            if (wantHorn != anvil.horn()) {
                anvil.setHorn(wantHorn);
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
                return;
            }
        }
        if (!anvil.extra().isEmpty() && metal != null && Shaping.shapes(piece)) {
            weld(player, level, pos, anvil, hit, piece, metal, random);
            return;
        }
        String chosen = piece.get(Smithing.FORM.get());
        boolean shaping = !piece.isEmpty() && metal != null && Shaping.shapes(piece)
                && !(work != null && chosen != null && work.form().equals(chosen) && Shaping.target(chosen) == null);
        if (shaping) {
            shape(player, level, pos, anvil, hit, piece, metal, random, time);
            return;
        }
        if (piece.isEmpty() || work == null || (metal == null && !work.cold())) {
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3F, 1.6F);
            return;
        }
        if (work.cold()) {
            float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
            float progress = piece.getOrDefault(Smithing.WORK.get(), 0.0F) + (0.8F + 0.4F * skill) * (0.9F + random.nextFloat() * 0.2F);
            if (work.result().contains("dust")) {
                level.playSound(null, pos, SoundEvents.BASALT_HIT, SoundSource.BLOCKS, 0.8F, 1.2F);
                level.sendParticles(ParticleTypes.SMOKE, hit.x, y, hit.z, 6, 0.1, 0.05, 0.1, 0.02);
            } else {
                level.playSound(null, pos, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.9F, 1.3F);
            }
            level.blockEvent(pos, anvil.getBlockState().getBlock(), 1, 0);
            blow(player);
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
        if (piece.getCount() < work.inputCount()) {
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3F, 1.5F);
            return;
        }
        long now = level.getGameTime();
        float t = Heat.of(piece, now);
        float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
        player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        blow(player);
        if (t < metal.workMin() * 0.55F) {
            if (work.refine() != null) {
                Forging.refine(piece, 0);
            }
            Quality.add(piece, -2);
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 1.4F);
            anvil.setPiece(piece);
            return;
        }
        boolean working = t >= metal.workMin() && t <= metal.workMax();
        float aim = anvil.accuracy(hit);
        float roll = 0.9F + random.nextFloat() * 0.2F;
        float done = roll * (0.45F + 0.75F * aim) * (0.8F + 0.5F * skill) * (working ? 1.0F : 0.55F)
                / Math.max(0.2F, metal.hardness());
        if (!Features.on(Features.Feature.SMITHING_AIM)) {
            aim = 1.0F;
        }
        if (work.refine() != null) {
            float beat = Forging.rhythm(time, anvil.markX(), anvil.markZ(), skill);
            Forging.refine(piece, t > metal.burns() || !working ? 0 : Forging.score(beat, aim, Forging.sweet(metal, t)));
        }
        int was = Quality.of(piece);
        float needed = 0.55F + 0.35F * Math.min(1, was / 100.0F);
        int quality;
        if (t > metal.burns()) {
            quality = -4;
            anvil.streak = 0;
        } else if (!working) {
            quality = -2;
            anvil.streak = 0;
        } else if (aim >= needed) {
            anvil.streak++;
            int smithLevel = Skills.level(player, Skill.SMITHING);
            float reach = 35 + 3.2F * smithLevel;
            float chance = was < reach ? 1.0F : (float) Math.exp(-(was - reach) / 6.0);
            quality = random.nextFloat() < chance ? 1 + Math.min(2, (anvil.streak - 1) / 3) : 0;
        } else if (aim >= 0.3F) {
            quality = was > 40 && random.nextFloat() < 0.5F ? -1 : 0;
            anvil.streak = 0;
        } else {
            quality = aim <= 0.0F ? -3 : -2;
            anvil.streak = 0;
        }
        Quality.set(piece, Math.max(0, Math.min(100, was + quality)));
        float progress = piece.getOrDefault(Smithing.WORK.get(), 0.0F) + done;
        Heat.set(piece, t - (12 + random.nextFloat() * 8) * (1 - 0.4F * skill), now);
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.45F + 0.25F * aim, 0.85F + random.nextFloat() * 0.35F);
        level.sendParticles(ParticleTypes.SMALL_FLAME, hit.x, y, hit.z, 4 + (int) (aim * 8), 0.1, 0.05, 0.1, 0.07);
        level.sendParticles(ParticleTypes.LAVA, hit.x, y, hit.z, aim > 0.7F ? 3 : 1, 0.08, 0.02, 0.08, 0);
        level.blockEvent(pos, anvil.getBlockState().getBlock(), 1, 0);
        anvil.newMark(random);
        boolean welded = work.with() != null && anvil.extra().getCount() >= work.withCount();
        if (progress >= work.strikes() * (1.5F - 0.6F * skill) && work.with() != null && !welded && !takeWith(player, work.with(), work.withCount())) {
            piece.set(Smithing.WORK.get(), progress);
            anvil.setPiece(piece);
            player.sendOverlayMessage(Component.translatable("smithing.iaf.need_with",
                    new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(work.with()))).getHoverName(),
                    work.withCount()));
            return;
        }
        if (progress >= work.strikes() * (1.5F - 0.6F * skill)) {
            if (welded) {
                anvil.takeExtra();
            }
            ItemStack result = work.make(random);
            int total = Amounts.total(piece);
            if (work.with() == null && work.countMax() == work.count() && total > 0 && Amounts.base(result) > 0) {
                result.setCount(Math.max(1, Amounts.units(work, total)));
                if (total < Amounts.base(result)) {
                    Amounts.set(result, total);
                }
            }
            Heat.set(result, Heat.of(piece, now), now);
            if (work.refine() != null) {
                Forging.purity(result, Forging.refined(work.refine(), Forging.purity(piece), Forging.craft(piece)));
            } else {
                Quality.set(result, Quality.of(piece));
                if (anvil.streak >= 3) {
                    Quality.roll(result, skill, random);
                }
            }
            result.remove(Smithing.WEAR.get());
            ModularTools.counted(piece, result);
            NeoForge.EVENT_BUS.post(new IafEvents.Forged(player, result, work.form()));
            anvil.setPiece(result);
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.4F, 1.1F);
            Shaping.reward(player, piece, result);
        } else {
            piece.set(Smithing.WORK.get(), progress);
            anvil.setPiece(piece);
        }
    }

    private static void shape(ServerPlayer player, ServerLevel level, BlockPos pos, AnvilBlockEntity anvil, Vec3 hit, ItemStack piece,
            Metals.Metal metal, RandomSource random, double time) {
        Shaping.Action action = Shaping.action(piece.getOrDefault(Smithing.ACTION.get(), ""));
        AnvilWork.Work guided = action == null ? Shaping.guide(player, piece) : null;
        if (action == null && guided == null) {
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.3F, 1.6F);
            player.sendOverlayMessage(Component.translatable("smithing.iaf.pick_action"));
            return;
        }
        long now = level.getGameTime();
        float t = Heat.of(piece, now);
        float skill = (Skills.level(player, Skill.SMITHING) - 1) / 19.0F;
        double y = pos.getY() + 0.95;
        player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        blow(player);
        if (t < metal.workMin() * 0.55F) {
            Forging.blow(piece, 0, random);
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 1.4F);
            anvil.setPiece(piece);
            return;
        }
        boolean working = t >= metal.workMin() && t <= metal.workMax();
        float aim = Features.on(Features.Feature.SMITHING_AIM) ? anvil.accuracy(hit) : 1.0F;
        float rhythm = Forging.rhythm(time, anvil.markX(), anvil.markZ(), skill);
        boolean sweet = working && Forging.sweet(metal, t);
        float score = t > metal.burns() ? 0 : working ? Forging.score(rhythm, aim, sweet) : 0.3F * Forging.score(rhythm, aim, false);
        Forging.blow(piece, score, random);
        int flash = score >= 0.75F ? 1 : score >= 0.45F ? 2 : 3;
        if (guided != null) {
            Shaping.follow(player, anvil.horn(), piece, guided, aim, working ? 1.0F : 0.55F, skill, metal.hardness(), random);
        } else {
            Shaping.strike(player, anvil.horn(), piece, action, aim, working ? 1.0F : 0.5F, skill, metal.hardness(), random);
        }
        Heat.set(piece, t - (4 + random.nextFloat() * 4) * (1 - 0.4F * skill), now);
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.45F + 0.25F * aim, (sweet ? 1.3F : 0.85F) + random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.SMALL_FLAME, hit.x, y, hit.z, 4 + (int) (aim * 8), 0.1, 0.05, 0.1, 0.07);
        level.sendParticles(ParticleTypes.LAVA, hit.x, y, hit.z, aim > 0.7F ? 3 : 1, 0.08, 0.02, 0.08, 0);
        level.blockEvent(pos, anvil.getBlockState().getBlock(), 1, flash);
        anvil.newMark(random);
        anvil.setPiece(piece);
    }

    public static float weldHeat(Metals.Metal metal, ItemStack extra) {
        return big(extra) ? metal.workMin() + 0.6F * (metal.workMax() - metal.workMin()) : metal.workMin();
    }

    public static boolean big(ItemStack extra) {
        return Amounts.one(extra) >= Amounts.INGOT;
    }

    private static void weld(ServerPlayer player, ServerLevel level, BlockPos pos, AnvilBlockEntity anvil, Vec3 hit, ItemStack piece,
            Metals.Metal metal, RandomSource random) {
        ItemStack extra = anvil.extra();
        long now = level.getGameTime();
        boolean big = big(extra);
        float heat = Heat.of(piece, now);
        float other = Heat.of(extra, now);
        float aim = Features.on(Features.Feature.SMITHING_AIM) ? anvil.accuracy(hit) : 1.0F;
        boolean hot = (big ? Math.min(heat, other) : heat) >= weldHeat(metal, extra);
        double y = pos.getY() + 0.95;
        player.getMainHandItem().hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        blow(player);
        anvil.streak = 0;
        level.blockEvent(pos, anvil.getBlockState().getBlock(), 1, 0);
        anvil.newMark(random);
        if (!hot || aim < 0.3F) {
            level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 1.4F);
            player.sendOverlayMessage(Component.translatable(hot ? "smithing.iaf.weld_missed" : "smithing.iaf.weld_cold"));
            if (big) {
                anvil.weld = 0;
                Amounts.lose(piece);
                Quality.add(piece, -2);
                level.sendParticles(ParticleTypes.SMOKE, hit.x, y, hit.z, 8, 0.1, 0.05, 0.1, 0.02);
            }
            anvil.setPiece(piece);
            return;
        }
        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.45F + 0.25F * aim, 0.85F + random.nextFloat() * 0.35F);
        level.sendParticles(ParticleTypes.LAVA, hit.x, y, hit.z, 3, 0.1, 0.02, 0.1, 0);
        if (heat > metal.burns() || other > metal.burns()) {
            Quality.add(piece, -4);
        }
        if (++anvil.weld >= (big ? WELD_BLOWS : BIT_BLOWS)) {
            int own = Amounts.total(piece);
            int added = Amounts.one(extra);
            Forging.mix(piece, own, extra, added);
            Shaping.weld(player, anvil.horn(), piece, added);
            Heat.set(piece, (heat * own + other * added) / (own + added), now);
            anvil.welded();
        }
        anvil.setPiece(piece);
    }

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
