package net.picklejar.epos.smithing;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class AssemblyBenchBlockEntity extends BlockEntity {
    public static final int SLOTS = 1;
    private final NonNullList<ItemStack> parts = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

    public AssemblyBenchBlockEntity(BlockPos pos, BlockState state) {
        super(Smithing.BENCH_ENTITY.get(), pos, state);
    }

    public NonNullList<ItemStack> parts() {
        return parts;
    }

    public boolean lay(ItemStack part) {
        for (int i = 0; i < SLOTS; i++) {
            if (parts.get(i).isEmpty()) {
                parts.set(i, part);
                changed();
                return true;
            }
        }
        return false;
    }

    public boolean layAt(int place, ItemStack part) {
        if (place < 0 || place >= SLOTS || !parts.get(place).isEmpty()) {
            return false;
        }
        parts.set(place, part);
        this.slot = "";
        this.part = "";
        reset();
        changed();
        return true;
    }

    public ItemStack takeAt(int place) {
        if (place < 0 || place >= SLOTS || parts.get(place).isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack part = parts.get(place);
        parts.set(place, ItemStack.EMPTY);
        this.slot = "";
        this.part = "";
        reset();
        changed();
        return part;
    }

    public ItemStack takeLast() {
        for (int i = SLOTS - 1; i >= 0; i--) {
            if (!parts.get(i).isEmpty()) {
                ItemStack part = parts.get(i);
                parts.set(i, ItemStack.EMPTY);
                changed();
                return part;
            }
        }
        return ItemStack.EMPTY;
    }

    public static final String DISASSEMBLE = "disassemble";
    private String slot = "";
    private String part = "";

    public ItemStack piece() {
        return parts.get(0);
    }

    public String plannedSlot() {
        return slot;
    }

    public String plannedPart() {
        return part;
    }

    public void plan(Player player, String slot, String part) {
        boolean same = this.slot.equals(slot) && this.part.equals(part);
        this.slot = same ? "" : slot;
        this.part = same ? "" : part;
        prepare(player);
        if (player instanceof ServerPlayer server && act() != null && act().motion().hammered()) {
            Hammers.take(server);
        }
        changed();
    }

    public static boolean workable(ItemStack stack) {
        return ModularTools.workable(stack) || MailWork.workable(stack);
    }

    private boolean mailPlan() {
        return slot.equals("work") && MailWork.workable(piece());
    }

    public String planned() {
        if (slot.isEmpty() || piece().isEmpty()) {
            return null;
        }
        if (mailPlan()) {
            MailWork.Option option = MailWork.option(piece(), part);
            return option == null ? null : option.kind();
        }
        if (slot.equals(DISASSEMBLE)) {
            return ModularTools.isTool(piece()) ? DISASSEMBLE : null;
        }
        if (!ModularTools.workable(piece()) || slot.equals("work")) {
            return null;
        }
        if (part.isEmpty()) {
            return ModularTools.in(ModularTools.asTool(piece()), slot) != null ? "remove" : null;
        }
        return slot;
    }

    private ItemStack findPart(Stock stock) {
        return stock.find(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(part)
                && ModularTools.fits(ModularTools.asTool(piece()), slot, stack));
    }

    public boolean canWork(Player player) {
        String kind = planned();
        if (kind == null) {
            return false;
        }
        if (kind.equals(DISASSEMBLE)) {
            return ModularTools.takesApart(player, piece());
        }
        if (!ModularTools.knowsKind(player, ModularTools.asTool(piece()))) {
            return false;
        }
        Stock stock = Stock.of(player, this);
        if (mailPlan()) {
            MailWork.Option option = MailWork.option(piece(), part);
            return MailWork.can(stock, piece(), part) && option != null && MailWork.allowed(player, piece(), option);
        }
        if (ModularTools.byHand(slot) || !part.isEmpty() && !ModularTools.open(ModularTools.asTool(piece()), slot)) {
            return false;
        }
        ItemStack found = kind.equals("remove") ? ItemStack.EMPTY : findPart(stock);
        return kind.equals("remove") || found != null && !found.isEmpty() && ModularTools.offers(player, ModularTools.asTool(piece()), slot, found);
    }

    public boolean work(Player player) {
        if (!canWork(player)) {
            return false;
        }
        if (slot.equals(DISASSEMBLE)) {
            ItemStack piece = piece();
            if (player instanceof net.minecraft.server.level.ServerPlayer server) {
                Disassembly.takeApart(server, piece, this::harmed);
            }
            parts.set(0, ItemStack.EMPTY);
            slot = "";
            part = "";
            reset();
            changed();
            return true;
        }
        Stock stock = Stock.of(player, this);
        if (mailPlan()) {
            ItemStack after = harmed(MailWork.perform(player, stock, piece(), part));
            parts.set(0, after);
            if (!(part.equals("row") && MailWork.isSheet(after) && MailWork.woven(after) < MailWork.ROWS) && !part.equals("begin")) {
                slot = "";
                part = "";
            } else {
                part = "row";
            }
            prepare(player);
            changed();
            return true;
        }
        ItemStack tool = ModularTools.asTool(piece());
        Consumer<ItemStack> back = player instanceof net.minecraft.server.level.ServerPlayer server
                ? Disassembly.handOff(server, piece()) : player.getInventory()::placeItemBackInInventory;
        if (part.isEmpty()) {
            tool = ModularTools.remove(tool, slot, off -> back.accept(harmed(off)));
        } else {
            ItemStack found = findPart(stock);
            ItemStack used = harmed(found.split(1));
            stock.changed();
            tool = ModularTools.install(tool, slot, used, back);
        }
        parts.set(0, ModularTools.collapse(tool));
        slot = "";
        part = "";
        reset();
        changed();
        return true;
    }

    private static final float SPREAD = 0.26F;
    private final Target target = new Target();
    private long readyAt;
    private int strokes;
    private int strokeMotion;
    private boolean strokeHit;
    public long struckAt;

    private static final int HARM = 3;
    private int spoilt;

    public int spoilt() {
        return spoilt;
    }

    public static int forgiven(BenchWork.Act act) {
        return Math.max(2, act.target().points());
    }

    private void reset() {
        target.clear();
        spoilt = 0;
    }

    private ItemStack harmed(ItemStack made) {
        if (spoilt > 0 && !made.isEmpty()) {
            Quality.add(made, -HARM * spoilt);
        }
        return made;
    }

    private boolean ruined(ServerPlayer player, BenchWork.Act act) {
        if (SimpleSmithing.on()) {
            return false;
        }
        spoilt++;
        if (act.motion() == BenchWork.Motion.PULL || spoilt <= forgiven(act)) {
            spoilt = Math.min(spoilt, forgiven(act));
            return false;
        }
        Stock stock = Stock.of(player, this);
        if (!mailPlan()) {
            findPart(stock).shrink(1);
            stock.changed();
        } else if (Carving.byOption(part) != null) {
            parts.set(0, ItemStack.EMPTY);
            slot = "";
            part = "";
        } else {
            MailWork.waste(stock, piece(), part);
        }
        prepare(player);
        level.playSound(null, worldPosition, SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 0.8F, 0.9F);
        Smithing.tell(player, "smithing.epos.bench_ruined");
        return true;
    }

    public Target target() {
        return target;
    }

    public long readyAt() {
        return readyAt;
    }

    public boolean struckHit() {
        return strokeHit;
    }

    public BenchWork.Motion struckMotion() {
        return BenchWork.Motion.values()[Math.clamp(strokeMotion, 0, BenchWork.Motion.values().length - 1)];
    }

    public BenchWork.Act act() {
        return BenchWork.of(planned(), MailWork.plain(part));
    }

    private void prepare(Player player) {
        BenchWork.Act act = act();
        reset();
        if (act != null && level != null) {
            RandomSource random = level.getRandom();
            target.roll(act.target(), () -> {
                double turn = random.nextDouble() * Math.PI * 2;
                double far = Math.sqrt(random.nextDouble()) * SPREAD;
                return new Target.Point((float) (Math.cos(turn) * far), (float) (Math.sin(turn) * far));
            });
            readyAt = level.getGameTime() + SmithingTimers.ticks(player, act.pause());
        }
    }

    public void stroke(ServerPlayer player, float x, float z) {
        BenchWork.Act act = act();
        long now = level.getGameTime();
        if (act == null || now < readyAt || !canWork(player)) {
            return;
        }
        if (act.motion().hammered() && !Hammers.is(player.getMainHandItem())) {
            Smithing.tell(player, "smithing.epos.bench_hammer");
            return;
        }
        if (target.empty()) {
            prepare(player);
            changed();
            return;
        }
        readyAt = now + SmithingTimers.ticks(player, act.pause());
        strokes++;
        strokeMotion = act.motion().ordinal();
        strokeHit = target.accuracy(x, z) > 0;
        if (!strokeHit && ruined(player, act)) {
            changed();
            return;
        }
        if (strokeHit && !target.next()) {
            AssemblyBenchBlock.finish(level, this, player);
        } else {
            level.playSound(null, worldPosition, !strokeHit ? SoundEvents.WOOD_STEP : switch (act.motion()) {
                case HEW -> Carving.byOption(part) instanceof Carving.Carve carve
                        ? SoundEvent.createVariableRangeEvent(Identifier.parse(carve.sound())) : SoundEvents.WOOD_HIT;
                case SCRAPE -> SoundEvents.AXE_STRIP;
                case JOIN, PULL -> SoundEvents.WOOD_PLACE;
                case WRAP, SEW -> SoundEvents.WOOL_PLACE;
                case DRIVE -> SoundEvents.WOOD_HIT;
                case RIVET -> SoundEvents.CHAIN_HIT;
            }, SoundSource.BLOCKS, strokeHit ? 0.8F : 0.5F, strokeHit ? 1.0F + 0.06F * (target.spec().points() - target.left()) : 0.7F);
        }
        changed();
    }

    public static final int SHELF = 12;
    public static final int SHELF_STACK = 8;
    private final NonNullList<ItemStack> shelf = NonNullList.withSize(SHELF, ItemStack.EMPTY);
    public final long[] shelvedAt = new long[SHELF];

    public NonNullList<ItemStack> shelf() {
        return shelf;
    }

    public boolean shelve(int place, ItemStack stack) {
        if (place < 0 || place >= SHELF || stack.isEmpty() || TongsItem.loaded(stack)) {
            return false;
        }
        ItemStack there = shelf.get(place);
        if (!there.isEmpty() && !ItemStack.isSameItemSameComponents(there, stack)) {
            return false;
        }
        int room = Math.min(SHELF_STACK, stack.getMaxStackSize()) - there.getCount();
        int moved = Math.min(room, stack.getCount());
        if (moved <= 0) {
            return false;
        }
        if (there.isEmpty()) {
            shelf.set(place, stack.split(moved));
        } else {
            there.grow(moved);
            stack.shrink(moved);
        }
        changed();
        return true;
    }

    public ItemStack unshelve(int place) {
        if (place < 0 || place >= SHELF) {
            return ItemStack.EMPTY;
        }
        ItemStack there = shelf.get(place);
        shelf.set(place, ItemStack.EMPTY);
        changed();
        return there;
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public final long[] laidAt = new long[SLOTS];
    private boolean synced;

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        boolean[] wasEmpty = new boolean[SLOTS];
        for (int i = 0; i < SLOTS; i++) {
            wasEmpty[i] = parts.get(i).isEmpty();
        }
        parts.clear();
        ContainerHelper.loadAllItems(input, parts);
        boolean[] shelfEmpty = new boolean[SHELF];
        for (int i = 0; i < SHELF; i++) {
            shelfEmpty[i] = shelf.get(i).isEmpty();
        }
        shelf.clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("Shelf"), shelf);
        for (int i = 0; i < SHELF; i++) {
            if (synced && shelfEmpty[i] && !shelf.get(i).isEmpty()) {
                shelvedAt[i] = System.currentTimeMillis();
            }
        }
        slot = input.getStringOr("plan_slot", "");
        part = input.getStringOr("plan_part", "");
        target.load(input);
        readyAt = input.getLongOr("ReadyAt", 0);
        spoilt = input.getIntOr("Spoilt", 0);
        int before = strokes;
        strokes = input.getIntOr("Strokes", strokes);
        strokeMotion = input.getIntOr("StrokeMotion", 0);
        strokeHit = input.getBooleanOr("StrokeHit", false);
        if (synced && strokes != before) {
            struckAt = System.currentTimeMillis();
        }
        for (int i = 0; i < SLOTS; i++) {
            if (synced && wasEmpty[i] && !parts.get(i).isEmpty()) {
                laidAt[i] = System.currentTimeMillis();
            }
        }
        synced = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, parts, true);
        ContainerHelper.saveAllItems(output.child("Shelf"), shelf, true);
        output.putString("plan_slot", slot);
        output.putString("plan_part", part);
        target.save(output);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(output);
        output.putLong("ReadyAt", readyAt);
        output.putInt("Spoilt", spoilt);
        output.putInt("Strokes", strokes);
        output.putInt("StrokeMotion", strokeMotion);
        output.putBoolean("StrokeHit", strokeHit);
        return output.buildResult();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, parts);
            Containers.dropContents(level, pos, shelf);
        }
    }
}
