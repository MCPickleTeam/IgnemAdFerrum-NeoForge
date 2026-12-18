package net.picklejar.ignemadferrum.combat;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;

public final class VanillaGearRemoval {
    public static final TagKey<Item> REMOVED =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "removed_vanilla_gear"));

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, IgnemAdFerrum.MODID);
    public static final Supplier<MapCodec<RemoveItems>> REMOVE_ITEMS =
            LOOT_MODIFIERS.register("remove_items", () -> RemoveItems.CODEC);

    private VanillaGearRemoval() {
    }

    public static boolean active() {
        var gameplay = ModConfigs.getGameplay();
        return gameplay == null || gameplay.isVanillaChanges();
    }

    public static void register(IEventBus modEventBus) {
        LOOT_MODIFIERS.register(modEventBus);
        modEventBus.addListener((AddPackFindersEvent event) -> {
            if (active()) {
                event.addPackFinders(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "packs/iaf_vanilla_changes"),
                        PackType.SERVER_DATA, Component.literal("IAF: vanilla changes"),
                        PackSource.BUILT_IN, true, Pack.Position.TOP);
            }
        });
        modEventBus.addListener((BuildCreativeModeTabContentsEvent event) -> { if (active()) event.removeIf(
                stack -> stack.is(REMOVED), CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS); });
        NeoForge.EVENT_BUS.addListener(VanillaGearRemoval::onJoin);
        NeoForge.EVENT_BUS.addListener(VanillaGearRemoval::onRecipes);
        NeoForge.EVENT_BUS.addListener(VanillaGearRemoval::onInteract);
    }

    private static void onRecipes(net.neoforged.neoforge.event.ModifyRecipeJsonsEvent event) {
        if (!active()) {
            return;
        }
        java.util.Map<String, String> swaps = new java.util.HashMap<>();
        for (String line : ModConfigs.getGameplay().getVanillaSubstitutes()) {
            String[] parts = line.split("=", 2);
            if (parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()) {
                swaps.put(parts[0].trim(), parts[1].trim());
            }
        }
        if (swaps.isEmpty()) {
            return;
        }
        event.getRecipeJsons().replaceAll((id, json) -> swap(json, swaps));
    }

    private static com.google.gson.JsonElement swap(com.google.gson.JsonElement json, java.util.Map<String, String> swaps) {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            String to = swaps.get(json.getAsString());
            return to == null ? json : new com.google.gson.JsonPrimitive(to);
        }
        if (json.isJsonArray()) {
            com.google.gson.JsonArray array = json.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                array.set(i, swap(array.get(i), swaps));
            }
        } else if (json.isJsonObject()) {
            for (var entry : json.getAsJsonObject().entrySet()) {
                if (!entry.getKey().equals("type")) {
                    entry.setValue(swap(entry.getValue(), swaps));
                }
            }
        }
        return json;
    }

    private static final double PLAYER_HEALTH = 20.0;

    private static void onJoin(EntityJoinLevelEvent event) {
        if (!active() || event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (mob.getItemBySlot(slot).is(REMOVED)) {
                mob.setItemSlot(slot, ItemStack.EMPTY);
            }
        }
        if (mob.typeHolder().is(CombatDamage.HUMANOID)) {
            var maxHealth = mob.getAttribute(Attributes.MAX_HEALTH);
            if (maxHealth != null && maxHealth.getBaseValue() != PLAYER_HEALTH) {
                maxHealth.setBaseValue(PLAYER_HEALTH);
                if (!event.loadedFromDisk() || mob.getHealth() > mob.getMaxHealth()) {
                    mob.setHealth(mob.getMaxHealth());
                }
            }
            if (!event.loadedFromDisk()) {
                MobGuard.arm(mob);
            }
            var attack = mob.getAttribute(Attributes.ATTACK_DAMAGE);
            if (attack != null && CombatData.isWeapon(mob.getMainHandItem()) && attack.getBaseValue() != 1.0) {
                attack.setBaseValue(1.0);
            }
        }
    }

    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (active() && !event.getLevel().isClientSide() && event.getTarget() instanceof AbstractVillager villager) {
            villager.getOffers().removeIf(offer -> offer.getResult().is(REMOVED));
        }
    }

    public static final class RemoveItems extends LootModifier {
        static final MapCodec<RemoveItems> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance)
                .and(TagKey.codec(Registries.ITEM).fieldOf("tag").forGetter(modifier -> modifier.tag))
                .apply(instance, RemoveItems::new));

        private final TagKey<Item> tag;

        RemoveItems(LootItemCondition[] conditions, int priority, TagKey<Item> tag) {
            super(conditions, priority);
            this.tag = tag;
        }

        @Override
        protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
            loot.removeIf(stack -> stack.is(tag));
            return loot;
        }

        @Override
        public MapCodec<? extends IGlobalLootModifier> codec() {
            return REMOVE_ITEMS.get();
        }
    }
}
