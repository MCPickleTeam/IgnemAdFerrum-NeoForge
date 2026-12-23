package net.picklejar.ignemadferrum.client.smithing;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlock;
import net.picklejar.ignemadferrum.smithing.AssemblyBenchBlockEntity;
import net.picklejar.ignemadferrum.smithing.BenchWork;
import net.picklejar.ignemadferrum.smithing.BenchWork.Motion;
import net.picklejar.ignemadferrum.smithing.Carving;
import net.picklejar.ignemadferrum.smithing.Hammers;
import net.picklejar.ignemadferrum.smithing.MailWork;
import net.picklejar.ignemadferrum.smithing.ModularTools;
import net.picklejar.ignemadferrum.smithing.Target;
import net.picklejar.ignemadferrum.smithing.ToolSlots;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class BenchScene {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "textures/misc/white.png");
    private static final Map<AssemblyBenchBlockEntity, BenchScene> SCENES = new WeakHashMap<>();
    private static final float CONTACT = 110;
    private static final float STICKS = 50;
    private static final float RECOVERS = 290;
    private static final float SECOND_TAP = 150;
    private static final float SEEN = 520;
    private static final float FADES = 420;
    private static final float SETTLES = 120;
    private static final float TURNS = 260;
    private static final float PICKED_UP = 320;
    private static final float FETCHED = 300;
    private static final float ADMIRED = 260;
    private static final float LAID_DOWN = 380;
    private static final float LYING = 0.75F;
    private static final float TABLE = 0.1F / 16;
    private static final float HELD = 0.56F;
    private static final float CARVED = 0.5F;
    private static final float GAP = 0.3F;
    private static final float CLEAR = 0.14F;
    private static final float SWUNG_OUT = 0.2F;
    private static final float SPOTS_WITHIN = 0.3F;
    private static final float NAIL = 0.17F;
    private static final float ORBIT = 380;
    private static final float RIVET = 0.05F;
    private static final double HANDLE = 0.31;
    private static final double HEAD_HALF = 0.17;

    record Hands(Vec3 right, Vec3 left, float lift, boolean hammer) {
    }

    record Prop(ItemStackRenderState item, Vector3f at, Quaternionf turn, float scale) {
        Vector3f on(Vector3f spot) {
            return new Vector3f(spot).mul(scale / LYING).rotate(turn).add(at);
        }
    }

    record Nail(Vector3f at, float height, float head) {
    }

    record Band(Vector3f at, float halfX, float halfZ, float height) {
    }

    record Thread(Vector3f from, Vector3f to) {
    }

    record Ring(Vector3f at, float radius, int alpha, int colour) {
    }

    public record Stage(List<Prop> props, List<Nail> nails, List<Band> bands, List<Thread> threads, int metal, List<Ring> rings) {
    }

    private final AssemblyBenchBlockEntity bench;
    private final ItemStack piece;
    private final String slot;
    private final String part;
    private final Motion motion;
    private final int points;
    private final float radius;
    private final long started = System.currentTimeMillis();
    private final ItemStackRenderState base;
    private final ItemStackRenderState added;
    private final ItemStackRenderState striker;
    private final ItemStack chips;
    private final boolean swung;
    private final boolean paired;
    private float thick = 0.05F;
    private final Vector3f gripBase;
    private final Vector3f gripAdded;
    private final int side;
    private final float top;
    private final int metal;
    private final List<Vector3f> spots = new ArrayList<>();
    private ItemStackRenderState result;
    private int left;
    private long seen;
    private long hitAt;
    private long movedAt;
    private boolean landed;
    private boolean sparked = true;
    private long ended;

    private BenchScene(AssemblyBenchBlockEntity bench, ItemModelResolver resolver) {
        this.bench = bench;
        piece = bench.piece().copy();
        slot = bench.plannedSlot();
        part = bench.plannedPart();
        BenchWork.Act act = bench.act();
        motion = act.motion();
        points = Math.max(act.target().points(), bench.target().left());
        radius = act.target().radius();
        left = bench.target().left();
        seen = bench.struckAt;
        side = slot.equals(ToolSlots.HEAD) ? -1 : 1;
        String kind = bench.planned();
        boolean fits = ToolSlots.of(kind) != null;
        ItemStack other = ItemStack.EMPTY;
        ItemStack hand = motion == Motion.HEW ? piece.copyWithCount(1) : motion == Motion.SCRAPE ? edge() : ItemStack.EMPTY;
        ItemStack made = null;
        String key = null;
        if (fits) {
            other = stack(part);
            made = ModularTools.install(ModularTools.asTool(piece.copy()), slot, other, old -> { });
            key = motion == Motion.JOIN ? ModularTools.keyIn(made, slot) : null;
        } else if (!slot.equals("work")) {
            made = ModularTools.asTool(piece.copy());
            key = ModularTools.keyIn(made, slot.equals(AssemblyBenchBlockEntity.DISASSEMBLE) ? ToolSlots.HANDLE : slot);
        } else if (MailWork.option(piece, part) instanceof MailWork.Option option) {
            other = option.needs().stream().filter(need -> !need.item().contains("nails")).map(MailWork.Need::icon).findFirst().orElse(ItemStack.EMPTY);
        }
        chips = (motion == Motion.JOIN || motion == Motion.DRIVE) && !other.isEmpty() ? other : piece;
        swung = !hand.isEmpty() && ModularTools.isTool(hand);
        striker = look(resolver, hand);
        ItemStackRenderState whole = key == null ? null : only(resolver, made, key, false);
        ItemStackRenderState split = key == null ? null : only(resolver, made, key, true);
        boolean parted = split != null && !solid(split).isEmpty() && !solid(whole).isEmpty();
        base = parted ? whole : look(resolver, piece);
        added = parted ? split : look(resolver, other);
        paired = (motion == Motion.JOIN || motion == Motion.PULL) && !added.isEmpty();
        List<float[]> own = solid(base);
        gripBase = middle(own);
        gripAdded = middle(solid(added));
        PoseStack lying = new PoseStack();
        lie(lying);
        top = AnvilMark.top(base, lying.last(), TABLE);
        metal = colour(motion == Motion.RIVET ? stack("iaf:iron_nails") : other.isEmpty() ? piece : other, resolver);
        List<float[]> wood = fits && (motion == Motion.DRIVE || motion == Motion.WRAP) ? handle(resolver) : List.of();
        if (motion == Motion.WRAP && fits && ModularTools.isPair(made)) {
            List<float[]> bound = solid(only(resolver, made, ModularTools.keyIn(made, slot), true));
            wind(bound.isEmpty() ? own : bound);
        } else if (motion == Motion.WRAP) {
            wind(wood.isEmpty() ? own : wood);
        } else {
            choose(wood.isEmpty() ? own : wood, own);
        }
    }

    private ItemStackRenderState only(ItemModelResolver resolver, ItemStack tool, String key, boolean kept) {
        ItemStackRenderState state = look(resolver, tool);
        ((PieceLayers) state).iaf$only(name -> name.contains(key) == kept);
        return state;
    }

    private List<float[]> handle(ItemModelResolver resolver) {
        ItemStack tool = ModularTools.asTool(piece.copy());
        String key = ModularTools.keyIn(tool, ToolSlots.HANDLE);
        if (key == null) {
            return List.of();
        }
        List<float[]> wood = solid(only(resolver, tool, key, true));
        List<float[]> rest = solid(only(resolver, tool, key, false));
        List<float[]> bare = wood.stream().filter(at -> rest.stream().noneMatch(on -> Math.hypot(at[0] - on[0], at[1] - on[1]) < 0.03)).toList();
        List<float[]> found = bare.isEmpty() ? wood : bare;
        if (slot.equals("wrap") || rest.isEmpty()) {
            return found;
        }
        Vector3f head = middle(rest);
        List<float[]> near = found.stream().sorted(Comparator.comparingDouble(at -> Math.hypot(at[0] - head.x, at[1] - head.z))).toList();
        return near.subList(0, Math.max(1, near.size() * 2 / 5));
    }

    private void wind(List<float[]> along) {
        List<Vector3f> turned = along.stream().map(at -> new Vector3f(at[0], at[2], at[1]).rotateY((float) Math.toRadians(-45))).toList();
        float from = (float) turned.stream().mapToDouble(at -> at.x).min().orElse(-0.1);
        float to = (float) turned.stream().mapToDouble(at -> at.x).max().orElse(0.1);
        float height = (float) turned.stream().mapToDouble(at -> at.y).max().orElse(0);
        float slice = Math.max(0.03F, (to - from) / points);
        float widest = 0.02F;
        for (int i = 0; i < points; i++) {
            float x = mix(from, to, (i + 0.5F) / points);
            var here = turned.stream().filter(at -> Math.abs(at.x - x) <= slice).mapToDouble(at -> at.z).summaryStatistics();
            float z = here.getCount() == 0 ? 0 : (float) (here.getMin() + here.getMax()) / 2;
            widest = here.getCount() == 0 ? widest : Math.max(widest, (float) (here.getMax() - here.getMin()) / 2);
            spots.add(new Vector3f(x, height, z).rotateY((float) Math.toRadians(45)));
        }
        thick = Math.min(0.12F, widest + 0.02F) * HELD / LYING;
    }

    private static ItemStack edge() {
        ItemStack held = Minecraft.getInstance().player.getMainHandItem();
        ModularTools.Module module = ModularTools.of(held);
        boolean cuts = ModularTools.isTool(held) || Carving.of(held).stream().anyMatch(carve -> BenchWork.of("carve", carve.option()).motion() == Motion.HEW) || module != null && module.slot().equals(ToolSlots.HEAD);
        return cuts ? held.copyWithCount(1) : ItemStack.EMPTY;
    }

    private static ItemStack stack(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)));
    }

    private ItemStackRenderState look(ItemModelResolver resolver, ItemStack stack) {
        ItemStackRenderState state = new ItemStackRenderState();
        resolver.updateForTopItem(state, stack, ItemDisplayContext.FIXED, bench.getLevel(), null, (int) bench.getBlockPos().asLong());
        return state;
    }

    private static void lie(PoseStack pose) {
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(LYING, LYING, LYING);
    }

    private static List<float[]> solid(ItemStackRenderState item) {
        PoseStack pose = new PoseStack();
        pose.translate(0.5F, 0, 0.5F);
        lie(pose);
        return AnvilMark.solid(item, pose.last(), (x, z) -> true);
    }

    private static Vector3f middle(List<float[]> solid) {
        Vector3f sum = new Vector3f();
        solid.forEach(at -> sum.add(at[0], 0, at[1]));
        return solid.isEmpty() ? sum : sum.div(solid.size());
    }

    private static int colour(ItemStack of, ItemModelResolver resolver) {
        ItemStackRenderState state = new ItemStackRenderState();
        resolver.updateForTopItem(state, of, ItemDisplayContext.FIXED, Minecraft.getInstance().level, null, 0);
        long[] sum = new long[4];
        ((PieceLayers) state).iaf$quads((layer, quad) -> {
            if (sum[3] == 0) {
                var image = quad.materialInfo().sprite().contents().getOriginalImage();
                for (int x = 0; x < image.getWidth(); x++) {
                    for (int y = 0; y < image.getHeight(); y++) {
                        int argb = image.getPixel(x, y);
                        if (argb >>> 24 > 128) {
                            sum[0] += argb >> 16 & 255;
                            sum[1] += argb >> 8 & 255;
                            sum[2] += argb & 255;
                            sum[3]++;
                        }
                    }
                }
            }
        });
        return sum[3] == 0 ? 0xA0A0A0 : (int) (sum[0] / sum[3]) << 16 | (int) (sum[1] / sum[3]) << 8 | (int) (sum[2] / sum[3]);
    }

    private void choose(List<float[]> solid, List<float[]> surface) {
        List<Target.Point> wanted = new ArrayList<>();
        wanted.add(bench.target().current());
        wanted.addAll(bench.target().later());
        boolean here = here(bench);
        for (int i = 0; i < points; i++) {
            Target.Point point = i < points - left ? new Target.Point(i * 0.1F, 0.1F) : wanted.get(i - points + left);
            Random random = new Random(Float.floatToIntBits(point.x()) * 31L + Float.floatToIntBits(point.z()));
            Vector3f best = new Vector3f(point.x() * 0.5F, 0, point.z() * 0.5F);
            float bestScore = -100;
            for (int n = 0; n < 48 && !solid.isEmpty(); n++) {
                float[] at = solid.get(random.nextInt(solid.size()));
                Vector3f spot = new Vector3f(at[0], over(surface, at), at[1]);
                float near = Float.MAX_VALUE;
                for (Vector3f taken : spots) {
                    near = Math.min(near, taken.distance(spot));
                }
                float score = Math.min(near, 0.12F) * 10 - (spot.length() > SPOTS_WITHIN ? 5 : 0);
                if (motion == Motion.HEW || motion == Motion.SCRAPE) {
                    score += new Vector3f(spot).rotateY((float) Math.toRadians(angle(i))).x * 6;
                }
                if (score > bestScore && !(here && StationView.covered(world(rest(i).on(spot))))) {
                    best = spot;
                    bestScore = score;
                }
            }
            spots.add(best);
        }
    }

    private static float over(List<float[]> surface, float[] at) {
        float highest = at[2];
        for (float[] on : surface) {
            if (Math.abs(on[0] - at[0]) < 0.025F && Math.abs(on[1] - at[1]) < 0.025F) {
                highest = Math.max(highest, on[2]);
            }
        }
        return highest;
    }

    private Prop rest(int done) {
        return switch (motion) {
            case HEW, SCRAPE -> new Prop(base, new Vector3f(CLEAR - 0.07F, 0.17F, 0.05F), carved(angle(done)), CARVED);
            case RIVET -> new Prop(base, new Vector3f(CLEAR, top + 0.035F, 0), spin(angle(done)), LYING);
            default -> new Prop(base, new Vector3f(CLEAR, top, 0), new Quaternionf(), LYING);
        };
    }

    static boolean here(AssemblyBenchBlockEntity bench) {
        return StationView.working() && bench.getBlockPos().equals(StationView.station());
    }

    private static boolean active(AssemblyBenchBlockEntity bench) {
        var player = Minecraft.getInstance().player;
        if (bench.act() == null || bench.target().empty() || StationTray.lifted(bench.getBlockPos()) || player == null) {
            return false;
        }
        return here(bench) && bench.canWork(player);
    }

    private boolean same() {
        return slot.equals(bench.plannedSlot()) && part.equals(bench.plannedPart()) && bench.target().left() <= left
                && ItemStack.isSameItemSameComponents(piece, bench.piece());
    }

    static BenchScene of(AssemblyBenchBlockEntity bench) {
        return SCENES.get(bench);
    }

    static Stage stage(AssemblyBenchBlockEntity bench, ItemModelResolver resolver) {
        BenchScene scene = SCENES.get(bench);
        long now = System.currentTimeMillis();
        if (active(bench)) {
            if (scene == null || scene.ended > 0 || !scene.same()) {
                scene = new BenchScene(bench, resolver);
                SCENES.put(bench, scene);
            }
            scene.notice(now);
        } else if (scene != null && scene.ended == 0) {
            if (scene.left == 1 && bench.struckAt > scene.seen && bench.struckHit() && here(bench) && (scene.motion == Motion.PULL || !bench.piece().isEmpty()) && !StationTray.lifted(bench.getBlockPos())) {
                scene.notice(now);
                scene.left = 0;
                scene.ended = now;
                scene.result = scene.look(resolver, bench.piece());
            } else {
                SCENES.remove(bench);
                return null;
            }
        }
        if (scene == null || scene.ended > 0 && (!here(bench) || now - scene.ended > ADMIRED + LAID_DOWN || StationTray.lifted(bench.getBlockPos()) || scene.motion != Motion.PULL && bench.piece().isEmpty())) {
            SCENES.remove(bench);
            return null;
        }
        return scene.stage(now);
    }

    private void notice(long now) {
        if (bench.struckAt != seen) {
            seen = bench.struckAt;
            if (now - hitAt > 500) {
                hitAt = now;
                sparked = false;
            }
            landed = bench.struckHit();
            movedAt = Math.max(now, hitAt + (long) CONTACT);
        }
        if (!bench.target().empty()) {
            left = bench.target().left();
        }
        if (!sparked && now - hitAt >= CONTACT) {
            sparked = true;
            sparks();
        }
    }

    static void strike(AssemblyBenchBlockEntity bench) {
        BenchScene scene = SCENES.get(bench);
        if (scene != null) {
            scene.hitAt = System.currentTimeMillis();
            scene.sparked = false;
        }
    }

    private void sparks() {
        var level = bench.getLevel();
        Vec3 at = mark();
        var random = level.getRandom();
        int many = switch (motion) {
            case HEW -> 10;
            case SCRAPE -> 6;
            case WRAP, SEW, PULL -> 0;
            default -> 3;
        };
        for (int i = 0; i < many; i++) {
            double x = (random.nextDouble() - 0.5) * 0.16;
            double z = (random.nextDouble() - 0.5) * 0.16;
            double y = 0.06 + random.nextDouble() * 0.1;
            level.addParticle(new ItemParticleOption(ParticleTypes.ITEM, chips.getItem()), at.x, at.y + 0.02, at.z, x, y, z);
        }
    }

    private static float smooth(float t) {
        float x = Math.clamp(t, 0, 1);
        return x * x * (3 - 2 * x);
    }

    private static float out(float t) {
        float x = Math.clamp(t, 0, 1);
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private float raise(long now) {
        float ms = now - hitAt;
        if (ms < CONTACT) {
            float t = ms / CONTACT;
            float fall = Math.max(0, (t - 0.3F) / 0.7F);
            return 1 + 0.16F * (float) Math.sin(Math.PI * Math.min(1, t / 0.6F)) - fall * fall;
        }
        ms -= CONTACT;
        if (motion == Motion.RIVET) {
            if (ms < SECOND_TAP) {
                return 0.5F * (float) Math.sin(Math.PI * ms / SECOND_TAP);
            }
            ms -= SECOND_TAP;
        }
        float t = (ms - STICKS) / RECOVERS;
        return t < 0 ? 0 : t < 1 ? smooth(t) + 0.08F * (float) Math.sin(Math.PI * t) : 1 + 0.02F * (float) Math.sin(now / 420.0);
    }

    private float recoil(long now) {
        float ms = now - hitAt - CONTACT;
        return ms < 0 || ms > 700 ? 0 : (float) (Math.exp(-ms / 85) * Math.cos(ms / 24));
    }

    private float done(long now) {
        int done = points - left;
        return landed ? Math.max(0, done - 1 + out((now - movedAt) / SETTLES)) : done;
    }

    private float angle(int done) {
        return done >= points ? 0 : switch (motion) {
            case HEW, SCRAPE -> 26 * (float) Math.sin(done * 2.1);
            case RIVET -> 7 * (float) Math.sin(done * 1.7);
            default -> 0;
        };
    }

    private float turned(long now) {
        int done = points - left;
        return landed && done > 0 ? mix(angle(done - 1), angle(done), smooth((now - movedAt - SETTLES) / TURNS)) : angle(done);
    }

    private float inHand(long now) {
        return ended > 0 ? 1 - smooth((now - ended - ADMIRED) / LAID_DOWN) : smooth((now - started) / PICKED_UP);
    }

    private static Quaternionf spin(float degrees) {
        return new Quaternionf().rotateY((float) Math.toRadians(degrees));
    }

    private static Quaternionf carved(float degrees) {
        return new Quaternionf().rotateX((float) Math.toRadians(40)).rotateY((float) Math.toRadians(degrees));
    }

    private Prop carried(ItemStackRenderState item, Vector3f from, Vector3f held, Quaternionf turn, float scale, float t) {
        return new Prop(item, new Vector3f(from).lerp(held, t), new Quaternionf().slerp(turn, t), mix(LYING, scale, t));
    }

    private Prop base(long now) {
        float jolt = recoil(now);
        float done = done(now);
        Vector3f table = new Vector3f(0, top, 0);
        if (paired) {
            return held(now, base, -side);
        }
        ItemStackRenderState shown = ended > 0 && motion != Motion.PULL ? result : base;
        return switch (motion) {
            case HEW, SCRAPE -> carried(shown, table, new Vector3f(CLEAR - 0.07F - 0.012F * jolt, 0.17F - 0.03F * jolt, 0.05F), carved(turned(now)),
                    ended > 0 ? CARVED : CARVED * (1 - (motion == Motion.HEW ? 0.14F : 0.05F) * done / points), inHand(now));
            case WRAP -> {
                Quaternionf turn = new Quaternionf().rotateY((float) Math.toRadians(-45));
                Vector3f centre = new Vector3f(spot(points / 2)).mul(HELD / LYING).rotate(turn);
                yield carried(shown, table, new Vector3f(CLEAR - centre.x, 0.13F, 0.04F - centre.z), turn, HELD, inHand(now));
            }
            case JOIN, PULL, SEW, DRIVE -> new Prop(shown, table.add(CLEAR * inHand(now), 0.008F * Math.abs(jolt), 0),
                    new Quaternionf().rotateZ((float) Math.toRadians(1.6 * jolt)), LYING);
            case RIVET -> new Prop(shown, table.add(CLEAR * inHand(now), 0.035F * inHand(now) + 0.006F * Math.abs(jolt), 0), spin(turned(now)), LYING);
        };
    }

    private Prop held(long now, ItemStackRenderState item, int way) {
        boolean pulls = motion == Motion.PULL;
        float apart = pulls ? done(now) / points : 1 - done(now) / points;
        float gap = pulls ? GAP * apart + 0.03F * Math.max(0, recoil(now)) : apart <= 0.001F ? 0 : GAP * apart + 0.05F * raise(now) * Math.min(1, apart * 3);
        boolean own = way != side;
        float twist = (own ? 3 : -11) * recoil(now);
        Quaternionf tilt = new Quaternionf().rotateX((float) Math.toRadians(32));
        Quaternionf turn = new Quaternionf(tilt).rotateX((float) Math.toRadians(twist))
                .rotateY((float) Math.toRadians(-45 + way * (own ? 6 : 13) * apart));
        Vector3f middle = new Vector3f(gripBase).add(gripAdded).mul(0.5F * HELD / LYING).rotateY((float) Math.toRadians(-45));
        Vector3f at = new Vector3f(way * gap * 0.5F - middle.x, 0, -middle.z).rotate(tilt).add(CLEAR * 1.5F, 0.2F, 0.04F);
        return carried(item, own || pulls || ended > 0 ? new Vector3f(0, top, 0) : new Vector3f(0.5F * way, top + 0.05F, 0.2F), at, turn, HELD, inHand(now));
    }

    private Vector3f spot(int index) {
        return spots.get(Math.clamp(index, 0, spots.size() - 1));
    }

    private Vector3f ring(long now, int index) {
        if (paired) {
            Vector3f jitter = spot(index);
            return new Vector3f(jitter.x * 0.12F, 0.05F, jitter.z * 0.12F).rotateX((float) Math.toRadians(32)).add(CLEAR * 1.5F, 0.2F, 0.04F);
        }
        return base(now).on(spot(index)).add(0, 0.022F, 0);
    }

    private Vec3 world(Vector3f local) {
        var facing = bench.getBlockState().getValue(AssemblyBenchBlock.FACING);
        var along = facing.getCounterClockWise();
        Vector3f turned = new Vector3f(local).rotate(Axis.YP.rotationDegrees(-facing.toYRot()));
        return Vec3.atLowerCornerOf(bench.getBlockPos()).add(0.5 + along.getStepX() + turned.x, 1 + TABLE + turned.y, 0.5 + along.getStepZ() + turned.z);
    }

    private Vector3f local(Vec3 world) {
        var facing = bench.getBlockState().getValue(AssemblyBenchBlock.FACING);
        var along = facing.getCounterClockWise();
        Vec3 from = world.subtract(Vec3.atLowerCornerOf(bench.getBlockPos()).add(0.5 + along.getStepX(), 1 + TABLE, 0.5 + along.getStepZ()));
        return from.toVector3f().rotate(Axis.YP.rotationDegrees(facing.toYRot()));
    }

    Vec3 mark() {
        return world(ring(System.currentTimeMillis(), points - left));
    }

    private Prop striker(long now) {
        float raise = raise(now) * inHand(now);
        Vector3f mark = ring(now, landed && now - movedAt < SETTLES ? points - left - 1 : points - left);
        float through = Math.max(0, recoil(now));
        if (motion == Motion.SCRAPE) {
            Quaternionf turn = swung ? new Quaternionf().rotateZ((float) Math.toRadians(-18 - 8 * raise)).rotateX((float) Math.toRadians(90)).rotateY((float) Math.toRadians(-45))
                    : new Quaternionf().rotateZ((float) Math.toRadians(-35)).rotateX((float) Math.toRadians(25)).rotateY((float) Math.toRadians(70));
            Vector3f reach = swung ? new Vector3f(0.26F, 0, 0).rotateZ((float) Math.toRadians(-18 - 8 * raise)) : new Vector3f(0.05F, 0.04F, 0);
            return new Prop(striker, reach.add(mark).add(0.2F * raise - 0.06F, 0.05F * raise, 0.07F * raise), turn, swung ? 0.6F : 0.34F);
        }
        if (swung) {
            Quaternionf turn = new Quaternionf().rotateZ((float) Math.toRadians(-8 - 55 * raise)).rotateX((float) Math.toRadians(90)).rotateY((float) Math.toRadians(-45));
            Vector3f reach = new Vector3f(0.26F, 0, 0).rotateZ((float) Math.toRadians(-8 - 55 * raise));
            return new Prop(striker, reach.add(mark).add(0.02F * raise, 0.1F * raise, 0), turn, 0.6F);
        }
        Quaternionf turn = new Quaternionf().rotateZ((float) Math.toRadians(-20 - 40 * raise)).rotateX((float) Math.toRadians(25)).rotateY((float) Math.toRadians(70));
        return new Prop(striker, mark.add(0.07F + 0.16F * raise - 0.05F * through, 0.05F + 0.2F * raise - 0.05F * through, -0.03F * raise + 0.05F * through), turn, 0.38F);
    }

    private float driven(long now, int index) {
        int done = points - left;
        if (index >= done) {
            return 0;
        }
        if (index < done - 1 || !landed) {
            return 1;
        }
        float ms = now - movedAt;
        return motion == Motion.RIVET ? 0.5F * out(ms / 50) + 0.5F * out((ms - SECOND_TAP) / 50) : out(ms / 60);
    }

    private float fetched(long now) {
        return ended > 0 ? 0 : smooth((now - Math.max(started, landed ? movedAt + 140 : 0)) / FETCHED);
    }

    private Nail nail(long now, int index) {
        float driven = driven(now, index);
        Vector3f at = base(now).on(spot(index));
        if (motion == Motion.RIVET) {
            return new Nail(at, mix(RIVET, 0.02F, driven), mix(0.012F, 0.022F, driven));
        }
        if (index == points - left) {
            at = new Vector3f(-0.36F, 0.12F, 0.24F).lerp(at, fetched(now));
        }
        return new Nail(at, mix(NAIL, 0.02F, driven), 0.024F);
    }

    private Stage stage(long now) {
        List<Prop> props = new ArrayList<>();
        List<Nail> nails = new ArrayList<>();
        List<Ring> rings = new ArrayList<>();
        int next = points - left;
        if (motion == Motion.RIVET && !added.isEmpty() && ended == 0) {
            float apart = 1 - done(now) / points;
            props.add(new Prop(added, new Vector3f(CLEAR * inHand(now) + 0.09F * apart, top, 0.06F * apart), spin(turned(now) + 14 * apart), LYING * 1.06F));
        }
        if (!(ended > 0 && now - ended > ADMIRED && bench.piece().isEmpty())) {
            props.add(base(now));
        }
        if (paired && !(motion == Motion.PULL && ended > 0 && now - ended > ADMIRED)) {
            props.add(held(now, added, side));
        }
        if ((motion == Motion.HEW || motion == Motion.SCRAPE) && !striker.isEmpty() && ended == 0) {
            props.add(striker(now));
        }
        if (ended == 0 && (motion == Motion.RIVET || motion == Motion.DRIVE)) {
            for (int i = 0; i < (motion == Motion.RIVET ? points : next + 1); i++) {
                nails.add(nail(now, i));
            }
        }
        List<Band> bands = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();
        if (ended == 0 && motion == Motion.WRAP && inHand(now) > 0.98F) {
            Prop held = base(now);
            for (int i = 0; i < next; i++) {
                bands.add(new Band(held.on(spot(i)).add(0, -0.045F, 0), 0.016F, thick, 0.052F));
            }
            threads.add(new Thread(held.on(spot(next)), orbit(now)));
        }
        if (ended == 0 && motion == Motion.SEW) {
            Prop lies = base(now);
            for (int i = 0; i < next; i++) {
                bands.add(new Band(lies.on(spot(i)), 0.022F, 0.008F, 0.01F));
            }
            Vector3f needle = needle(now);
            nails.add(new Nail(needle, 0.14F, 0.011F));
            threads.add(new Thread(next == 0 ? new Vector3f(needle).add(0.12F, -0.02F, 0.08F) : lies.on(spot(next - 1)), new Vector3f(needle).add(0, 0.13F, 0)));
        }
        if (ended == 0 && here(bench)) {
            boolean ready = BenchMark.ready(bench);
            for (int i = next + 1; i < points && !paired && motion != Motion.HEW && motion != Motion.SCRAPE; i++) {
                rings.add(new Ring(ring(now, i), radius * 0.7F, 80, 0xFFFFFF));
            }
            rings.add(new Ring(ring(now, next), radius, ready ? 230 : 100, 0xFFFFFF));
            float fades = (now - movedAt) / FADES;
            if (fades >= 0 && fades < 1) {
                rings.add(new Ring(ring(now, landed ? next - 1 : next), radius * (1 + 1.2F * fades), (int) (240 * (1 - fades)), landed ? 0x50E65A : 0xE6463C));
            }
        }
        return new Stage(props, nails, bands, threads, metal, rings);
    }

    private Vector3f orbit(long now) {
        double angle = Math.toRadians(55 + 360 * smooth((now - hitAt) / ORBIT));
        return base(now).on(spot(points - left)).add(0.07F, 0.02F + 0.13F * (float) Math.cos(angle), 0.15F * (float) Math.sin(angle));
    }

    private Vector3f needle(long now) {
        return base(now).on(spot(landed && now - movedAt < SETTLES ? points - left - 1 : points - left)).add(0, 0.17F * raise(now) - 0.06F, 0);
    }

    static void submit(Stage stage, PoseStack pose, SubmitNodeCollector collector, int light) {
        for (Prop prop : stage.props()) {
            pose.pushPose();
            pose.translate(prop.at().x, prop.at().y, prop.at().z);
            pose.mulPose(prop.turn());
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.scale(prop.scale(), prop.scale(), prop.scale());
            prop.item().submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        if (!stage.nails().isEmpty() || !stage.bands().isEmpty() || !stage.threads().isEmpty()) {
            collector.submitCustomGeometry(pose, RenderTypes.entitySolid(WHITE), (p, buffer) -> {
                for (Nail nail : stage.nails()) {
                    Vector3f at = nail.at();
                    box(buffer, p, at.x, at.y, at.z, 0.011F, 0.011F, nail.height() - 0.01F, stage.metal(), light);
                    box(buffer, p, at.x, at.y + nail.height() - 0.011F, at.z, nail.head(), nail.head(), 0.011F, stage.metal(), light);
                }
                for (Band band : stage.bands()) {
                    box(buffer, p, band.at().x, band.at().y, band.at().z, band.halfX(), band.halfZ(), band.height(), stage.metal(), light);
                }
                for (Thread thread : stage.threads()) {
                    ribbon(buffer, p, thread.from(), thread.to(), stage.metal(), light);
                }
            });
        }
    }

    private static void ribbon(VertexConsumer buffer, PoseStack.Pose p, Vector3f a, Vector3f b, int colour, int light) {
        float w = 0.006F;
        face(buffer, p, colour, light, 0, 1, 0, a.x, a.y, a.z + w, b.x, b.y, b.z + w, b.x, b.y, b.z - w, a.x, a.y, a.z - w);
        face(buffer, p, colour, light, 0, 1, 0, a.x, a.y, a.z - w, b.x, b.y, b.z - w, b.x, b.y, b.z + w, a.x, a.y, a.z + w);
        face(buffer, p, colour, light, 0, 1, 0, a.x, a.y - w, a.z, b.x, b.y - w, b.z, b.x, b.y + w, b.z, a.x, a.y + w, a.z);
        face(buffer, p, colour, light, 0, 1, 0, a.x, a.y + w, a.z, b.x, b.y + w, b.z, b.x, b.y - w, b.z, a.x, a.y - w, a.z);
    }

    private static void box(VertexConsumer buffer, PoseStack.Pose p, float x, float y, float z, float halfX, float halfZ, float height, int colour, int light) {
        float a = x - halfX;
        float b = x + halfX;
        float c = z - halfZ;
        float d = z + halfZ;
        float up = y + height;
        face(buffer, p, colour, light, 0, 1, 0, a, up, d, b, up, d, b, up, c, a, up, c);
        face(buffer, p, colour, light, 0, 0, 1, a, y, d, b, y, d, b, up, d, a, up, d);
        face(buffer, p, colour, light, 0, 0, -1, b, y, c, a, y, c, a, up, c, b, up, c);
        face(buffer, p, colour, light, 1, 0, 0, b, y, d, b, y, c, b, up, c, b, up, d);
        face(buffer, p, colour, light, -1, 0, 0, a, y, c, a, y, d, a, up, d, a, up, c);
    }

    private static void face(VertexConsumer buffer, PoseStack.Pose p, int colour, int light, float nx, float ny, float nz, float... at) {
        for (int i = 0; i < 4; i++) {
            buffer.addVertex(p, at[i * 3], at[i * 3 + 1], at[i * 3 + 2]).setColor(0xFF000000 | colour).setUv(i == 0 || i == 3 ? 0 : 1, i < 2 ? 1 : 0)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
        }
    }

    Hands hands(Vec3 cursor, boolean hammer) {
        long now = System.currentTimeMillis();
        Prop base = base(now);
        if (motion == Motion.WRAP) {
            return new Hands(world(orbit(now)), world(new Vector3f(base.on(spot(0))).add(-0.17F, 0.03F, 0.05F)), 0, false);
        }
        if (motion == Motion.SEW) {
            return new Hands(world(needle(now).add(0.03F, 0.17F, 0.04F)), world(new Vector3f(base.at()).add(-0.22F, 0.05F, 0.1F)), 0, false);
        }
        if (motion == Motion.HEW || motion == Motion.SCRAPE) {
            Vector3f holding = new Vector3f(-0.15F, 0.02F, 0.05F).rotateX((float) Math.toRadians(40)).add(base.at());
            Prop stone = striker(now);
            Vector3f working = striker.isEmpty() ? stone.at() : swung ? new Vector3f(0.32F, 0, 0).rotateZ((float) Math.toRadians(motion == Motion.SCRAPE ? -18 - 8 * raise(now) : -8 - 55 * raise(now) * inHand(now))).add(stone.at())
                    : new Vector3f(stone.at()).add(0.06F, 0.05F, 0.05F);
            return new Hands(world(working), world(holding), 0, false);
        }
        if (!paired && (motion == Motion.PULL || motion == Motion.JOIN)) {
            float tug = 0.17F + 0.05F * Math.abs(recoil(now));
            return new Hands(world(new Vector3f(base.at()).add(tug, 0.05F, 0.06F)), world(new Vector3f(base.at()).add(-tug, 0.05F, 0.06F)), 0, false);
        }
        if (paired) {
            Prop other = held(now, added, side);
            Vector3f mine = base.on(gripBase).add(0, 0.03F, 0.03F);
            Vector3f its = other.on(gripAdded).add(0, 0.03F, 0.03F);
            return side > 0 ? new Hands(world(its), world(mine), 0, false) : new Hands(world(mine), world(its), 0, false);
        }
        int struck = landed && now - movedAt < SETTLES + SECOND_TAP ? points - left - 1 : points - left;
        Nail nail = nail(now, struck);
        Vector3f blow = now - hitAt < CONTACT + SETTLES + SECOND_TAP || cursor == null ? new Vector3f(nail.at()) : local(cursor);
        blow.x = Math.clamp(blow.x, -0.36F, 0.36F);
        blow.z = Math.clamp(blow.z, -0.36F, 0.3F);
        float raise = raise(now) * (motion == Motion.RIVET ? 0.6F : 1);
        float height = base.at().y + nail.height();
        Vector3f working = hammer ? new Vector3f(blow.x + SWUNG_OUT * raise, height + (float) HEAD_HALF + 0.13F * raise, blow.z + (float) HANDLE)
                : new Vector3f(blow.x, height + 0.04F + 0.2F * raise, blow.z + 0.05F);
        Vector3f holding;
        if (motion == Motion.RIVET) {
            holding = new Vector3f(-0.24F, 0.06F - 0.02F * recoil(now), 0.12F).rotateY((float) Math.toRadians(turned(now))).add(base.at());
        } else {
            Nail next = nail(now, points - left);
            float away = now - hitAt < CONTACT + SETTLES ? smooth((now - hitAt) / CONTACT) : 0;
            holding = new Vector3f(next.at()).add(-0.2F - 0.06F * away, next.height() * 0.2F, 0.02F);
        }
        return new Hands(world(working), world(holding), mix(-4, 62, raise), hammer);
    }

    static boolean hammers(AssemblyBenchBlockEntity bench, ItemStack held) {
        BenchScene scene = SCENES.get(bench);
        return scene != null && scene.motion.hammered() && Hammers.is(held);
    }

    public static float[] posture(AssemblyBenchBlockEntity bench) {
        float t = (System.currentTimeMillis() - bench.struckAt) / SEEN;
        if (t < 0 || t >= 1) {
            return new float[2];
        }
        float beat = (float) Math.sin(Math.PI * t);
        return switch (bench.struckMotion()) {
            case JOIN, PULL, WRAP -> new float[] {0.35F * beat, 0.15F * beat};
            case SCRAPE -> new float[] {0.3F * (float) Math.sin(2 * Math.PI * t), 0.1F * beat};
            default -> new float[] {0, 0.8F * (t < 0.45F ? smooth(t / 0.45F) : 1 - out((t - 0.45F) / 0.25F))};
        };
    }
}
