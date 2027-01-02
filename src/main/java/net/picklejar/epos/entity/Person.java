package net.picklejar.epos.entity;

import net.picklejar.epos.network.SwingS2C;
import net.picklejar.epos.equipment.TooHeavyTho;
import net.picklejar.epos.equipment.Carried;
import com.mojang.serialization.Codec;
import net.minecraft.world.entity.Pose;
import net.picklejar.epos.entity.behavior.Acts;
import net.picklejar.epos.faction.Villages;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.picklejar.epos.Epos;
import net.picklejar.epos.combat.Shields;
import net.picklejar.epos.entity.behavior.Behavior;
import net.picklejar.epos.entity.behavior.Sleep;
import net.picklejar.epos.equipment.EquipmentSlotKind;
import net.picklejar.epos.equipment.Layering;
import net.picklejar.epos.equipment.Looks;
import net.picklejar.epos.equipment.WornSync;
import net.picklejar.epos.faction.Faction;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.faction.Reputation;
import net.picklejar.epos.furniture.GearLoot;
import net.picklejar.epos.furniture.Seat;
import net.picklejar.epos.network.WornS2C;
import net.picklejar.epos.skills.Build;
import net.picklejar.epos.talk.Conversing;
import net.picklejar.epos.talk.Dialogue;
import net.picklejar.epos.talk.FolkNames;
import net.picklejar.epos.talk.Memories;
import net.picklejar.epos.talk.Nature;
import net.picklejar.epos.talk.Talks;
import net.picklejar.epos.talk.Voice;
import net.picklejar.epos.trade.Coin;
import net.picklejar.epos.trade.Shop;
import net.picklejar.epos.trade.Wares;
import org.jspecify.annotations.Nullable;

public class Person extends Monster {
    private static final EntityDataAccessor<String> FACE = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> NATURE = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TITLE = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final float REPUTE_WEIGHS = 0.2F;
    private static final float NEIGHBOURS_WEIGH = 0.5F;
    private static final int TELLS_EVERY = 100;
    private static final long DAY = 24000;
    private static final ResourceKey<LootTable> POCKETS = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(Epos.MODID, "people/pockets"));
    private static final String DEFAULT_FACE = Epos.MODID + ":textures/entity/npc/face_00.png";

    private final NonNullList<ItemStack> kept = NonNullList.withSize(EquipmentSlotKind.KEPT.length, ItemStack.EMPTY);
    private boolean rolled;
    private ItemStack stowed = ItemStack.EMPTY;
    private @Nullable List<ItemStack> pockets;
    private boolean called;
    private Behavior.Whole behavior = Behavior.Whole.NONE;
    private @Nullable Voice voice;
    private static final float LOOKS_WEIGH = 0.75F;

    private Build build = Build.COMMON;
    private Memories memories = new Memories();
    private Shop shop = new Shop();
    private @Nullable Quarrel quarrel;
    private @Nullable String village;
    private boolean asking;
    private boolean lay;
    private boolean dozes;

    public Person(EntityType<? extends Person> type, Level level) {
        super(type, level);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0F);
        }
    }

    public Identifier kind() {
        String kind = entityData.get(KIND);
        return kind.isEmpty() ? null : Identifier.tryParse(kind);
    }

    private NpcRecipes.Recipe recipe() {
        Identifier kind = kind();
        return kind == null ? null : NpcRecipes.get(kind);
    }

    NpcRecipes.@Nullable Fear fear() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe == null ? null : recipe.fear();
    }

    public @Nullable Identifier faction() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe == null ? null : recipe.faction();
    }

    public float worth() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe == null ? 0 : recipe.worth();
    }

    public @Nullable Voice voice() {
        return voice;
    }

    public Identifier dialogue() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe == null ? Dialogue.COMMON : recipe.dialogue();
    }

    public boolean outlaw() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe != null && recipe.outlaw();
    }

    public Faction.Relation relation(LivingEntity other) {
        if (other instanceof Person person && outlaw() != person.outlaw()) {
            return Faction.Relation.ENEMY;
        }
        return faction() == null || !(other instanceof Person person) || person.faction() == null ? Faction.Relation.NEUTRAL
                : faction().equals(person.faction()) ? Faction.Relation.ALLY
                : Factions.of(level().registryAccess()).relation(faction(), person.faction());
    }

    @Override
    public boolean canAttack(LivingEntity other) {
        return super.canAttack(other) && !Downed.is(other) && !Captivity.bound(other) && !Surrender.spares(this, other) && (!hasHome() || getHomePosition().closerToCenterThan(other.position(), behavior.chases()));
    }

    public void draw() {
        if (!stowed.isEmpty() && getMainHandItem().isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, stowed);
            stowed = ItemStack.EMPTY;
            carried(SwingS2C.DRAW);
        }
    }

    public void putAway() {
        if (stowed.isEmpty()) {
            stowed = getMainHandItem();
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            carried(stowed.isEmpty() ? SwingS2C.STANCE : SwingS2C.SHEATHE);
        }
    }

    public ItemStack stowed() {
        return stowed;
    }

    private void carried(int movement) {
        if (level().isClientSide()) {
            return;
        }
        Carried.send(this, Carried.of(this));
        for (EquipmentSlotKind kind : TooHeavyTho.BELT) {
            TooHeavyTho.Holds holds = TooHeavyTho.holds(worn(kind));
            if (movement != SwingS2C.STANCE && holds != null && holds.sheath() && holds.takes(movement == SwingS2C.DRAW ? getMainHandItem() : stowed)) {
                PacketDistributor.sendToPlayersTrackingEntity(this, new SwingS2C(getId(), movement, 0, holds.ticks(), holds.ticks()));
                return;
            }
        }
    }

    public boolean asleep() {
        return isSleeping() || dozes;
    }

    public void dozes(boolean dozes) {
        this.dozes = dozes;
    }

    public @Nullable String village() {
        return village;
    }

    @Nullable Quarrel quarrel() {
        return quarrel;
    }

    void quarrel(@Nullable Quarrel quarrel) {
        this.quarrel = quarrel;
    }

    boolean fights() {
        return behavior.acts().stream().anyMatch(entry -> entry.act() instanceof Acts.Fight);
    }

    public boolean brawls(LivingEntity other) {
        return quarrel != null && quarrel.foe.equals(other.getUUID()) && quarrel.serious() && quarrel.bold() && !quarrel.deadly();
    }

    public boolean brawling() {
        return getTarget() != null && brawls(getTarget());
    }

    public boolean attackedWithWeapon() {
        return quarrel != null && quarrel.deadly();
    }

    public boolean afraid() {
        return quarrel != null && quarrel.serious() && !fights() && (quarrel.deadly() || !quarrel.bold());
    }

    public boolean strikesBack(LivingEntity other) {
        return !(other instanceof Player) || faction() == null || outlaw() || quarrel != null && quarrel.serious() && !afraid();
    }

    public void pickQuarrel(ServerPlayer player) {
        quarrel = Quarrel.pick(this, player);
        setTarget(player);
        if (voice != null) {
            voice.bark("quarrel");
        }
    }

    public void calmDown() {
        quarrel = null;
        setTarget(null);
        setLastHurtByMob(null);
        getNavigation().stop();
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || Downed.is(this) || Captivity.helpless(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        Captivity.tick(this);
        boolean lies = Downed.is(this) && isAlive();
        if (lies != lay) {
            lay = lies;
            setPose(lies ? Pose.SLEEPING : Pose.STANDING);
            if (!lies && isAlive()) {
                setHealth(Math.max(getHealth(), getMaxHealth() / 2));
                if (voice != null) {
                    voice.bark("lost");
                }
            }
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (faction() == null || outlaw()) {
            return;
        }
        if (quarrel != null && quarrel.over(level)) {
            calmDown();
        }
        if (village == null && hasHome() && !asking) {
            asking = true;
            Villages.around(level, getHomePosition(), faction()).thenAcceptAsync(found -> {
                village = found;
                Villages.of(level).lives(found, this);
            }, level.getServer());
        }
        if (village != null && tickCount % TELLS_EVERY == 0) {
            level.players().stream().filter(player -> memories.met(player.getUUID()) > 0 || opinion(player) != 0).forEach(this::tell);
        }
    }

    private float opinion(Player player) {
        return memories.opinion(player.getUUID(), day(), character());
    }

    private void tell(ServerPlayer player) {
        if (village != null) {
            Villages.of(player.level()).thinks(village, this, player, opinion(player));
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (village != null && level() instanceof ServerLevel level) {
            Villages.of(level).dies(village, this, (source.getEntity() == null ? getKillCredit() : source.getEntity()) instanceof ServerPlayer player ? player : null);
        }
    }

    public static void settle(ServerLevelAccessor level, Identifier kind, BlockPos home) {
        Person person = ModEntities.PERSON.get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
        if (person == null || NpcRecipes.get(kind) == null) {
            Epos.LOGGER.warn("Nobody to settle: " + kind);
            return;
        }
        person.entityData.set(KIND, kind.toString());
        person.snapTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
        person.setHomeTo(home, Behavior.Whole.NONE.roams());
        person.setPersistenceRequired();
        person.finalizeSpawn(level, level.getCurrentDifficultyAt(home), EntitySpawnReason.STRUCTURE, null);
        level.addFreshEntityWithPassengers(person);
    }

    public static @Nullable Person arrive(ServerLevel level, Identifier kind, BlockPos pos, EntitySpawnReason reason) {
        Person person = ModEntities.PERSON.get().create(level, reason);
        if (person == null || NpcRecipes.get(kind) == null) {
            Epos.LOGGER.warn("Nobody to come: " + kind);
            return null;
        }
        person.entityData.set(KIND, kind.toString());
        person.snapTo(pos.getX() + 0.2 + level.getRandom().nextDouble() * 0.6, pos.getY(), pos.getZ() + 0.2 + level.getRandom().nextDouble() * 0.6,
                level.getRandom().nextFloat() * 360.0F, 0.0F);
        person.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), reason, null);
        level.addFreshEntityWithPassengers(person);
        return person;
    }

    public boolean called() {
        return called;
    }

    public void call() {
        called = true;
    }

    public Build build() {
        return build;
    }

    public boolean novice() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe != null && recipe.novice();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACE, DEFAULT_FACE);
        builder.define(KIND, "");
        builder.define(NAME, "");
        builder.define(NATURE, "");
        builder.define(TITLE, "");
    }

    public Identifier face() {
        Identifier face = Identifier.tryParse(entityData.get(FACE));
        return face != null ? face : Identifier.parse(DEFAULT_FACE);
    }

    public boolean named() {
        return !entityData.get(NAME).isEmpty();
    }

    public Component trade() {
        return getTypeName();
    }

    public @Nullable Wares wares() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe == null || recipe.trade() == null ? null : registryAccess().lookupOrThrow(Wares.REGISTRY).getValue(recipe.trade());
    }

    public Shop shop() {
        Wares wares = wares();
        if (wares != null) {
            shop.restock(wares, recipe().mastery(), day(), getRandom());
        }
        return shop;
    }

    public void makes() {
        Wares wares = wares();
        if (wares != null) {
            shop().made(wares, recipe().mastery(), getRandom());
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return getVehicle() instanceof Seat ? getRemovalReason() == null || getRemovalReason().shouldSave() : super.shouldBeSaved();
    }

    @Override
    public boolean save(ValueOutput output) {
        return getVehicle() instanceof Seat ? saveAsPassenger(output) : super.save(output);
    }

    private void setNature(@Nullable Identifier nature) {
        entityData.set(NATURE, nature == null ? "" : nature.toString());
    }

    public @Nullable Identifier nature() {
        String nature = entityData.get(NATURE);
        return nature.isEmpty() ? null : Identifier.tryParse(nature);
    }

    public Nature character() {
        return Nature.of(registryAccess(), nature());
    }

    private long day() {
        return level().getGameTime() / DAY;
    }

    public float attitude(Player player) {
        float repute = faction() == null ? 0 : Reputation.of(player, faction()) * REPUTE_WEIGHS;
        float neighbours = player instanceof ServerPlayer known && village != null ? Villages.of(known.level()).standing(village, known) * NEIGHBOURS_WEIGH : 0;
        return Math.clamp(opinion(player) + character().trust() + impression(player) + neighbours + Math.clamp(repute, -40, 40), -Memories.MOST, Memories.MOST);
    }

    private float impression(Player player) {
        return Looks.of(player) * (outlaw() ? -LOOKS_WEIGH : LOOKS_WEIGH);
    }

    public int met(Player player) {
        return memories.met(player.getUUID());
    }

    public void meet(Player player) {
        memories.met(player.getUUID(), day(), character());
    }

    public boolean once(Player player, String what) {
        return memories.once(player.getUUID(), what, day(), character());
    }

    public void think(Player player, float by) {
        if (by != 0) {
            memories.think(player.getUUID(), by, day(), character());
            if (player instanceof ServerPlayer known) {
                tell(known);
            }
        }
    }

    private void become() {
        if (!named()) {
            entityData.set(NAME, FolkNames.roll(registryAccess(), faction(), getRandom()));
        }
        if (nature() == null) {
            setNature(Nature.roll(registryAccess(), getRandom()));
        }
    }

    @Override
    public Component getName() {
        return hasCustomName() || !named() ? super.getName() : FolkNames.shown(entityData.get(NAME));
    }

    @Override
    protected Component getTypeName() {
        Identifier kind = kind();
        if (kind == null) {
            return super.getTypeName();
        }
        String title = entityData.get(TITLE);
        Language words = Language.getInstance();
        int grade = title.lastIndexOf('.');
        return Component.translatable(title.isEmpty() ? kind.toLanguageKey("entity") : words.has(title) || !words.has(title.substring(0, grade)) ? title : title.substring(0, grade));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || faction() == null || level().isClientSide() || !behavior.talks() || getTarget() != null || Downed.is(this) || Captivity.helpless(this)) {
            return super.mobInteract(player, hand);
        }
        if (asleep()) {
            Sleep.rouse(this, player);
        } else if (player instanceof ServerPlayer speaker) {
            Talks.open(speaker, this);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean isPreventingPlayerRest(ServerLevel level, Player player) {
        return behavior.acts().stream().anyMatch(entry -> entry.act().threatens(this, player));
    }

    private void behave() {
        NpcRecipes.Recipe recipe = recipe();
        if (recipe == null) {
            return;
        }
        entityData.set(TITLE, recipe.title() == null ? "" : recipe.title());
        recipe.attributes().forEach((id, value) -> BuiltInRegistries.ATTRIBUTE.get(id).map(this::getAttribute).ifPresent(own -> own.setBaseValue(value)));
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getBaseValue() != recipe.health()) {
            health.setBaseValue(recipe.health());
            setHealth(getMaxHealth());
        }
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(recipe.speed());
        }
        if (!level().isClientSide()) {
            become();
            act(recipe.behavior());
        }
    }

    private void act(Identifier id) {
        behavior = Behavior.of(level().registryAccess(), id);
        goalSelector.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
        getNavigation().setCanOpenDoors(false);
        if (hasHome()) {
            setHomeTo(getHomePosition(), behavior.roams());
        }
        voice = new Voice(this, behavior.talks() && faction() != null);
        goalSelector.addGoal(Voice.PRIORITY, voice);
        if (behavior.talks()) {
            goalSelector.addGoal(Conversing.PRIORITY, new Conversing(this));
        }
        for (Behavior.Entry entry : behavior.acts()) {
            Goal goal = entry.act().goal(this);
            if (goal != null) {
                (entry.act().targeting() ? targetSelector : goalSelector).addGoal(entry.priority(), goal);
            }
        }
    }

    private static boolean fits(NpcRecipes.Spawn spawn, LevelAccessor level, BlockPos pos, Identifier kind) {
        if (!level.getBiome(pos).is(spawn.biomes())) {
            return false;
        }
        if (spawn.sky() && !level.canSeeSky(pos)) {
            return false;
        }
        String id = kind.toString();
        return level.getEntitiesOfClass(Person.class, new AABB(pos).inflate(spawn.radius()), p -> id.equals(p.entityData.get(KIND))).size()
                < spawn.maxNearby();
    }

    private static Identifier spawnKind(LevelAccessor level, BlockPos pos, RandomSource random) {
        List<Map.Entry<Identifier, NpcRecipes.Recipe>> fitting = new ArrayList<>();
        int total = 0;
        for (Map.Entry<Identifier, NpcRecipes.Recipe> entry : NpcRecipes.all().entrySet()) {
            NpcRecipes.Spawn spawn = entry.getValue().spawn();
            if (spawn != null && fits(spawn, level, pos, entry.getKey())) {
                fitting.add(entry);
                total += spawn.weight();
            }
        }
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (Map.Entry<Identifier, NpcRecipes.Recipe> entry : fitting) {
            roll -= entry.getValue().spawn().weight();
            if (roll < 0) {
                return entry.getKey();
            }
        }
        return null;
    }

    public static boolean checkSpawnRules(EntityType<? extends Monster> type, LevelAccessor level,
            EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION) {
            return true;
        }
        return spawnKind(level, pos, random) != null;
    }

    public ItemStack worn(EquipmentSlotKind kind) {
        return kind.vanilla != null ? getItemBySlot(kind.vanilla) : kept.get(kind.keptIndex());
    }

    private void wear(EquipmentSlotKind kind, ItemStack stack) {
        if (kind.vanilla != null) {
            setItemSlot(kind.vanilla, stack);
        } else {
            kept.set(kind.keptIndex(), stack);
        }
    }

    List<Search.Place> places() {
        if (pockets == null && level() instanceof ServerLevel level) {
            NpcRecipes.Recipe recipe = recipe();
            pockets = new ArrayList<>(Coin.minted(faction(), getRandom().nextInt(1 + Math.round((recipe == null ? 0 : recipe.worth()) / 2))));
            pockets.addAll(level.getServer().reloadableRegistries().getLootTable(POCKETS)
                    .getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, position()).create(GearLoot.HOUSE), getRandom().nextLong()));
        }
        List<Search.Place> places = new ArrayList<>();
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            places.add(new Search.Place(() -> worn(kind), stack -> {
                wear(kind, stack);
                PacketDistributor.sendToPlayersTrackingEntity(this, new WornS2C(getId(), WornSync.entries(wornList())));
                carried(SwingS2C.STANCE);
            }, () -> Layering.wornOver(this::worn, kind) != null));
        }
        places.add(new Search.Place(this::getMainHandItem, stack -> setItemSlot(EquipmentSlot.MAINHAND, stack)));
        places.add(new Search.Place(this::getOffhandItem, stack -> setItemSlot(EquipmentSlot.OFFHAND, stack)));
        places.add(new Search.Place(() -> stowed, stack -> {
            stowed = stack;
            carried(SwingS2C.STANCE);
        }));
        for (int i = 0; pockets != null && i < pockets.size(); i++) {
            int pocket = i;
            places.add(new Search.Place(() -> pockets.get(pocket), stack -> pockets.set(pocket, stack)));
        }
        return places;
    }

    private void dress() {
        NpcRecipes.Recipe recipe = recipe();
        if (recipe == null) {
            Epos.LOGGER.warn("No npc recipe " + entityData.get(KIND));
            return;
        }
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            wear(kind, ItemStack.EMPTY);
        }
        NpcRecipes.Person person = recipe.roll(getRandom());
        build = person.build();
        if (person.face() != null) {
            entityData.set(FACE, person.face().toString());
        }
        AttributeInstance scale = getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.setBaseValue(person.height() * build.size());
        }
        person.worn().forEach(this::wear);
        stowed = ItemStack.EMPTY;
        setItemSlot(EquipmentSlot.MAINHAND, person.weapon());
        if (worn(EquipmentSlotKind.BELT).isEmpty()) {
            wear(EquipmentSlotKind.BELT, TooHeavyTho.sheathFor(person.weapon()));
        }
        setItemSlot(EquipmentSlot.OFFHAND, !person.offhand().isEmpty() && !Shields.twoHanded(person.weapon()) ? person.offhand() : ItemStack.EMPTY);
        behave();
    }

    @Override
    @SuppressWarnings("deprecation")
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        rolled = true;
        if (kind() == null) {
            Identifier kind = spawnKind(level, blockPosition(), getRandom());
            if (kind == null) {
                kind = NpcRecipes.all().entrySet().stream().filter(entry -> entry.getValue().spawn() != null).map(Map.Entry::getKey).findFirst().orElse(null);
            }
            if (kind == null) {
                setSpawnCancelled(true);
                return result;
            }
            entityData.set(KIND, kind.toString());
        }
        entityData.set(KIND, NpcRecipes.graded(kind(), getRandom()).toString());
        dress();
        return result;
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        NpcRecipes.Recipe recipe = recipe();
        float[] layers = recipe != null ? recipe.layerDrops() : new float[] {0, 0, 0, 0};
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            ItemStack stack = worn(kind);
            if (!stack.isEmpty() && getRandom().nextFloat() < layers[Math.clamp(kind.layer, 0, 3)]) {
                spawnAtLocation(level, stack.copy());
            }
        }
        if (pockets != null) {
            pockets.stream().filter(stack -> !stack.isEmpty()).forEach(stack -> spawnAtLocation(level, stack.copy()));
        } else if (killedByPlayer && recipe != null) {
            Coin.minted(faction(), getRandom().nextInt(1 + Math.round(recipe.worth() / 2))).forEach(coins -> spawnAtLocation(level, coins));
        }
        float held = recipe != null ? recipe.weaponDrop() : 0;
        for (ItemStack stack : List.of(getMainHandItem(), getOffhandItem(), stowed)) {
            if (!stack.isEmpty() && getRandom().nextFloat() < held) {
                spawnAtLocation(level, stack.copy());
            }
        }
    }

    public List<ItemStack> wornList() {
        List<ItemStack> list = new ArrayList<>();
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            list.add(worn(kind));
        }
        return list;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("epos_worn", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(kept));
        output.store("epos_stowed", ItemStack.OPTIONAL_CODEC, stowed);
        output.storeNullable("epos_pockets", ItemStack.OPTIONAL_CODEC.listOf(), pockets);
        output.putBoolean("epos_called", called);
        output.storeNullable("epos_village", Codec.STRING, village);
        output.putString("epos_name", entityData.get(NAME));
        output.storeNullable("epos_nature", Identifier.CODEC, nature());
        output.store("epos_memories", Memories.CODEC, memories);
        output.store("epos_shop", Shop.CODEC, shop);
        output.store("epos_build", Build.CODEC, build);
        output.putString("epos_face", entityData.get(FACE));
        output.putString("epos_kind", entityData.get(KIND));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String before = entityData.get(KIND);
        Optional<List<ItemStack>> dressed = input.read("epos_worn", ItemStack.OPTIONAL_CODEC.listOf());
        dressed.ifPresent(list -> {
            for (int i = 0; i < Math.min(list.size(), kept.size()); i++) {
                kept.set(i, list.get(i));
            }
        });
        stowed = input.read("epos_stowed", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        pockets = input.read("epos_pockets", ItemStack.OPTIONAL_CODEC.listOf()).<List<ItemStack>>map(ArrayList::new).orElse(null);
        if (getMainHandItem().has(DataComponents.FOOD)) {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        called = input.getBooleanOr("epos_called", false);
        village = input.read("epos_village", Codec.STRING).orElse(null);
        entityData.set(NAME, input.getStringOr("epos_name", ""));
        setNature(input.read("epos_nature", Identifier.CODEC).orElse(null));
        shop = input.read("epos_shop", Shop.CODEC).orElseGet(Shop::new);
        build = input.read("epos_build", Build.CODEC).orElse(Build.COMMON);
        memories = input.read("epos_memories", Memories.CODEC).orElseGet(Memories::new);
        input.getString("epos_face").ifPresent(face -> entityData.set(FACE, face));
        String kind = input.getStringOr("epos_kind", "epos:bandit");
        entityData.set(KIND, kind);
        if ((dressed.isEmpty() || rolled && !kind.equals(before)) && !level().isClientSide()) {
            dress();
        } else {
            behave();
        }
    }
}
