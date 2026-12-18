package net.picklejar.ignemadferrum.timing.crafting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.common.config.ModConfigs;
import net.picklejar.ignemadferrum.network.CraftS2C;
import net.picklejar.ignemadferrum.skills.Skill;
import net.picklejar.ignemadferrum.skills.Skills;

public final class TimedCrafting {
    private record Rule(String what, int ticks, boolean timed) {
    }

    private record Craft(int container, int slot, boolean quick, ItemStack result, long start, int ticks) {
    }

    private static final Map<UUID, Craft> CRAFTS = new HashMap<>();
    private static volatile List<Rule> rules = List.of();

    private TimedCrafting() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener((AddServerReloadListenersEvent event) ->
                event.addListener(Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "craft_rules"), new Loader()));
        NeoForge.EVENT_BUS.addListener(TimedCrafting::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> CRAFTS.remove(event.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.ItemCraftedEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                Skills.gain(player, Skill.CRAFTSMANSHIP, 0.2);
            }
        });
    }

    public static boolean enabled() {
        return ModConfigs.getTiming().isEnabled() && ModConfigs.getTiming().isCraftingEnabled();
    }

    private static Rule rule(ItemStack stack) {
        for (Rule rule : rules) {
            if (rule.what().startsWith("#")
                    ? stack.is(TagKey.create(Registries.ITEM, Identifier.parse(rule.what().substring(1))))
                    : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(rule.what())) {
                return rule;
            }
        }
        return null;
    }

    private static int ticks(ServerPlayer player, AbstractContainerMenu menu, ResultSlot slot) {
        var timing = ModConfigs.getTiming();
        Rule rule = rule(slot.getItem());
        double ticks;
        if (rule != null && rule.ticks() > 0) {
            ticks = rule.ticks();
        } else {
            int filled = 0;
            for (Slot other : menu.slots) {
                if (other != slot && other.container instanceof CraftingContainer && other.hasItem()) {
                    filled++;
                }
            }
            ticks = timing.getCraftBaseTicks() + filled * timing.getCraftTicksPerIngredient();
        }
        double skill = Math.min(0.6, Skills.level(player, Skill.CRAFTSMANSHIP) * timing.getCraftSkillPerLevel());
        return (int) Math.round(ticks * timing.getCraftingMultiplier() * (1 - skill));
    }

    private static Slot resultSlot(ServerPlayer player, int container, int index) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu.containerId != container || index < 0 || index >= menu.slots.size()) {
            return null;
        }
        Slot slot = menu.slots.get(index);
        return slot instanceof ResultSlot && slot.hasItem() ? slot : null;
    }

    private static void take(ServerPlayer player, Craft craft) {
        AbstractContainerMenu menu = player.containerMenu;
        menu.clicked(craft.slot(), 0, craft.quick() ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP, player);
        menu.broadcastChanges();
    }

    public static void start(ServerPlayer player, int container, int index, boolean quick) {
        Slot slot = resultSlot(player, container, index);
        if (slot == null) {
            PacketDistributor.sendToPlayer(player, new CraftS2C(0));
            return;
        }
        Rule rule = rule(slot.getItem());
        int ticks = !enabled() || player.isCreative() || rule != null && !rule.timed() ? 0 : ticks(player, player.containerMenu, (ResultSlot) slot);
        Craft craft = new Craft(container, index, quick, slot.getItem().copy(), player.level().getGameTime(), ticks);
        if (ticks <= 0) {
            take(player, craft);
            PacketDistributor.sendToPlayer(player, new CraftS2C(0));
            return;
        }
        CRAFTS.put(player.getUUID(), craft);
        PacketDistributor.sendToPlayer(player, new CraftS2C(ticks));
    }

    public static void stop(ServerPlayer player) {
        if (CRAFTS.remove(player.getUUID()) != null) {
            PacketDistributor.sendToPlayer(player, new CraftS2C(0));
        }
    }

    private static void onTick(ServerTickEvent.Post event) {
        if (CRAFTS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Craft>> iterator = CRAFTS.entrySet().iterator();
        List<Map.Entry<UUID, Craft>> again = new ArrayList<>();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(entry.getKey());
            Craft craft = entry.getValue();
            Slot slot = player == null ? null : resultSlot(player, craft.container(), craft.slot());
            if (slot == null || !ItemStack.isSameItemSameComponents(slot.getItem(), craft.result())) {
                iterator.remove();
                if (player != null) {
                    PacketDistributor.sendToPlayer(player, new CraftS2C(0));
                }
                continue;
            }
            if (player.level().getGameTime() - craft.start() < craft.ticks()) {
                continue;
            }
            iterator.remove();
            if (craft.quick() && !player.containerMenu.getCarried().isEmpty()) {
                PacketDistributor.sendToPlayer(player, new CraftS2C(0));
                continue;
            }
            if (craft.quick()) {
                ItemStack before = slot.getItem().copy();
                player.containerMenu.clicked(craft.slot(), 0, ContainerInput.PICKUP, player);
                ItemStack carried = player.containerMenu.getCarried();
                if (!player.getInventory().add(carried)) {
                    player.drop(carried, false);
                }
                player.containerMenu.setCarried(ItemStack.EMPTY);
                player.containerMenu.broadcastChanges();
                Slot next = resultSlot(player, craft.container(), craft.slot());
                if (next != null && ItemStack.isSameItemSameComponents(next.getItem(), before)) {
                    int ticks = ticks(player, player.containerMenu, (ResultSlot) next);
                    again.add(Map.entry(entry.getKey(), new Craft(craft.container(), craft.slot(), true, next.getItem().copy(),
                            player.level().getGameTime(), ticks)));
                    PacketDistributor.sendToPlayer(player, new CraftS2C(ticks));
                    continue;
                }
            } else {
                take(player, craft);
            }
            PacketDistributor.sendToPlayer(player, new CraftS2C(0));
        }
        again.forEach(entry -> CRAFTS.put(entry.getKey(), entry.getValue()));
    }

    static final class Loader extends SimplePreparableReloadListener<List<Rule>> {
        private static final String FOLDER = "iaf_timers/craft";

        @Override
        protected List<Rule> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Rule> found = new ArrayList<>();
            resources.listResources(FOLDER, path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    int ticks = json.has("ticks") ? json.get("ticks").getAsInt() : 0;
                    boolean timed = !json.has("timed") || json.get("timed").getAsBoolean();
                    JsonElement items = json.get("items");
                    if (items.isJsonArray()) {
                        items.getAsJsonArray().forEach(one -> found.add(new Rule(one.getAsString(), ticks, timed)));
                    } else {
                        found.add(new Rule(items.getAsString(), ticks, timed));
                    }
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad craft rule " + file + ": " + exception.getMessage());
                }
            });
            found.sort((a, b) -> Boolean.compare(a.what().startsWith("#"), b.what().startsWith("#")));
            return found;
        }

        @Override
        protected void apply(List<Rule> loaded, ResourceManager resources, ProfilerFiller profiler) {
            rules = List.copyOf(loaded);
        }
    }
}
