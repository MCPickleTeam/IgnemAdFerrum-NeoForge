package net.picklejar.ignemadferrum.entity;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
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

/**
 * A bandit: a man of the roads, built like a player, who falls on travellers. Who he is comes from his recipe
 * ({@code data/iaf/npc/bandit.json}, see {@link NpcRecipes}): one of many faces, his own height, dressed in what he
 * could get in dull colours, often in rusty mail or plate taken from the dead (the only way to come by rusty armour),
 * a rusty weapon in hand. He fights by the same rules as the player, and when he falls some of what he wore and
 * carried falls with him, worn as it was. Other human-shaped folk can be made the same way, from other recipes.
 */
public class Bandit extends Monster {
    // the skin he wears (a face from his recipe), told to clients
    private static final EntityDataAccessor<String> FACE = SynchedEntityData.defineId(Bandit.class, EntityDataSerializers.STRING);
    private static final String DEFAULT_FACE = IgnemAdFerrum.MODID + ":textures/entity/npc/face_00.png";

    // what he wears in the places vanilla has no slot for (in the order of EquipmentSlotKind.KEPT)
    private final NonNullList<ItemStack> kept = NonNullList.withSize(EquipmentSlotKind.KEPT.length, ItemStack.EMPTY);

    public Bandit(EntityType<? extends Bandit> type, Level level) {
        super(type, level);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            setDropChance(slot, 0.0F);  // his drops are his own (see dropCustomDeathLoot)
        }
    }

    // the recipe he is made from
    protected Identifier recipe() {
        return Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "bandit");
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACE, DEFAULT_FACE);
    }

    // the skin he wears
    public Identifier face() {
        Identifier face = Identifier.tryParse(entityData.get(FACE));
        return face != null ? face : Identifier.parse(DEFAULT_FACE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 1.0)  // a fist, as a player's: the weapon does the rest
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
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    // where bandits may appear: on open ground under the sky (not in caves), by day or night, never in peace, and
    // never more than a few in one stretch of land - a band, not a swarm
    public static boolean checkSpawnRules(EntityType<? extends Monster> type, LevelAccessor level,
            EntitySpawnReason reason, BlockPos pos, RandomSource random) {
        if (!Monster.checkAnyLightMonsterSpawnRules(type, level, reason, pos, random)) {
            return false;
        }
        if (reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION) {
            return true;
        }
        return level.canSeeSky(pos)
                && level.getEntitiesOfClass(Bandit.class, new AABB(pos).inflate(48)).size() < 4;
    }

    // what he wears in a place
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

    @Override
    @SuppressWarnings("deprecation") // нео каже override-only а супер звідси кликать можна
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason,
            SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        NpcRecipes.Recipe recipe = NpcRecipes.get(recipe());
        if (recipe == null) {
            IgnemAdFerrum.LOGGER.warn("No npc recipe " + recipe() + ": the bandit comes as he is");
            return result;
        }
        NpcRecipes.Person person = recipe.roll(getRandom());
        if (person.face() != null) {
            entityData.set(FACE, person.face().toString());
        }
        var scale = getAttribute(Attributes.SCALE);
        if (scale != null) {
            scale.setBaseValue(person.height());
        }
        person.worn().forEach(this::wear);
        setItemSlot(EquipmentSlot.MAINHAND, person.weapon());
        // a shield goes with a one-handed weapon only
        if (!person.offhand().isEmpty() && !Shields.twoHanded(person.weapon())) {
            setItemSlot(EquipmentSlot.OFFHAND, person.offhand());
        }
        return result;
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        // dressed from the recipe in finalizeSpawn instead
    }

    // when he falls, some of what he wore and carried falls with him, by the chances of his recipe
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        NpcRecipes.Recipe recipe = NpcRecipes.get(recipe());
        float[] layers = recipe != null ? recipe.layerDrops() : new float[] {0.22F, 0.16F, 0.12F, 0.2F};
        for (EquipmentSlotKind kind : EquipmentSlotKind.values()) {
            ItemStack stack = worn(kind);
            if (!stack.isEmpty() && getRandom().nextFloat() < layers[Math.clamp(kind.layer, 0, 3)]) {
                spawnAtLocation(level, stack.copy());
            }
        }
        ItemStack weapon = getMainHandItem();
        if (!weapon.isEmpty() && getRandom().nextFloat() < (recipe != null ? recipe.weaponDrop() : 0.3F)) {
            spawnAtLocation(level, weapon.copy());
        }
        ItemStack shield = getOffhandItem();
        if (!shield.isEmpty() && getRandom().nextFloat() < (recipe != null ? recipe.weaponDrop() : 0.3F)) {
            spawnAtLocation(level, shield.copy());
        }
    }

    // what he wears, place by place, as sent to clients (like a player's)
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
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        input.read("iaf_worn", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(list -> {
            for (int i = 0; i < Math.min(list.size(), kept.size()); i++) {
                kept.set(i, list.get(i));
            }
        });
        input.getString("iaf_face").ifPresent(face -> entityData.set(FACE, face));
    }
}
