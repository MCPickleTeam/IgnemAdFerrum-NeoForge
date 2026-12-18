package net.picklejar.ignemadferrum.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.Shields;
import net.picklejar.ignemadferrum.equipment.EquipmentSlotKind;

public class Person extends Monster {
    private static final EntityDataAccessor<String> FACE = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(Person.class, EntityDataSerializers.STRING);
    private static final String DEFAULT_FACE = IgnemAdFerrum.MODID + ":textures/entity/npc/face_00.png";

    private final NonNullList<ItemStack> kept = NonNullList.withSize(EquipmentSlotKind.KEPT.length, ItemStack.EMPTY);
    private boolean hunting;
    private boolean rolled;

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

    public boolean novice() {
        NpcRecipes.Recipe recipe = recipe();
        return recipe != null && recipe.novice();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACE, DEFAULT_FACE);
        builder.define(KIND, "");
    }

    public Identifier face() {
        Identifier face = Identifier.tryParse(entityData.get(FACE));
        return face != null ? face : Identifier.parse(DEFAULT_FACE);
    }

    @Override
    protected Component getTypeName() {
        Identifier kind = kind();
        return kind == null ? super.getTypeName() : Component.translatable("entity." + kind.getNamespace() + "." + kind.getPath());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1.0)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.85));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    private void behave() {
        NpcRecipes.Recipe recipe = recipe();
        if (recipe == null) {
            return;
        }
        AttributeInstance health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.getBaseValue() != recipe.health()) {
            health.setBaseValue(recipe.health());
            setHealth(getMaxHealth());
        }
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(recipe.speed());
        }
        if (recipe.hostile() && !hunting) {
            hunting = true;
            targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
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

    private void dress() {
        NpcRecipes.Recipe recipe = recipe();
        if (recipe == null) {
            IgnemAdFerrum.LOGGER.warn("No npc recipe " + entityData.get(KIND));
            return;
        }
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            wear(kind, ItemStack.EMPTY);
        }
        NpcRecipes.Person person = recipe.roll(getRandom());
        if (person.face() != null) {
            entityData.set(FACE, person.face().toString());
        }
        AttributeInstance scale = getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.setBaseValue(person.height());
        }
        person.worn().forEach(this::wear);
        setItemSlot(EquipmentSlot.MAINHAND, person.weapon());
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
        float held = recipe != null ? recipe.weaponDrop() : 0;
        for (ItemStack stack : List.of(getMainHandItem(), getOffhandItem())) {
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
        output.store("iaf_worn", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(kept));
        output.putString("iaf_face", entityData.get(FACE));
        output.putString("iaf_kind", entityData.get(KIND));
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        String before = entityData.get(KIND);
        input.read("iaf_worn", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(list -> {
            for (int i = 0; i < Math.min(list.size(), kept.size()); i++) {
                kept.set(i, list.get(i));
            }
        });
        input.getString("iaf_face").ifPresent(face -> entityData.set(FACE, face));
        String kind = input.getStringOr("iaf_kind", "iaf:bandit");
        entityData.set(KIND, kind);
        if (rolled && !kind.equals(before) && !level().isClientSide()) {
            dress();
        } else {
            behave();
        }
    }
}
