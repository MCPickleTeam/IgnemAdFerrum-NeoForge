package net.picklejar.ignemadferrum.smithing;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;
import net.picklejar.ignemadferrum.IgnemAdFerrum;
import net.picklejar.ignemadferrum.combat.Stamina;

public final class Drawing {
    private static final int PASS = 20;

    public record Draw(String input, String result, int count, int countMax, int passes, Map<String, Float> max) {
    }

    private static volatile List<Draw> draws = List.of();

    private Drawing() {
    }

    public static Draw of(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return draws.stream().filter(draw -> draw.input().equals(id)).findFirst().orElse(null);
    }

    static boolean thin(ItemStack rod, Draw draw) {
        Map<String, Float> shape = Shaping.shape(rod);
        if (shape == null) {
            return true;
        }
        for (var limit : draw.max().entrySet()) {
            if (shape.getOrDefault(limit.getKey(), 0F) > limit.getValue()) {
                return false;
            }
        }
        return true;
    }

    public static final class Plate extends Item {
        public Plate(Properties properties) {
            super(properties);
        }

        private static InteractionHand other(InteractionHand hand) {
            return hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            ItemStack rod = player.getItemInHand(other(hand));
            Draw draw = of(rod);
            if (draw == null) {
                return InteractionResult.PASS;
            }
            if (!thin(rod, draw)) {
                if (!level.isClientSide()) {
                    player.sendOverlayMessage(Component.translatable("smithing.iaf.rod_too_thick"));
                }
                return InteractionResult.FAIL;
            }
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }

        @Override
        public ItemUseAnimation getUseAnimation(ItemStack stack) {
            return ItemUseAnimation.BOW;
        }

        @Override
        public int getUseDuration(ItemStack stack, LivingEntity user) {
            return 72000;
        }

        @Override
        public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int ticksRemaining) {
            if (!(entity instanceof ServerPlayer player)) {
                return;
            }
            InteractionHand hand = player.getUsedItemHand();
            ItemStack rod = player.getItemInHand(other(hand));
            Draw draw = of(rod);
            if (draw == null || !thin(rod, draw)) {
                entity.releaseUsingItem();
                return;
            }
            if ((getUseDuration(stack, entity) - ticksRemaining) % PASS != PASS - 1) {
                return;
            }
            if (!Stamina.spend(player, 4)) {
                entity.releaseUsingItem();
                return;
            }
            level.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.6F, 1.3F + level.getRandom().nextFloat() * 0.3F);
            stack.hurtAndBreak(1, player, hand == InteractionHand.MAIN_HAND ? net.minecraft.world.entity.EquipmentSlot.MAINHAND : net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            float passes = rod.getOrDefault(Smithing.WORK.get(), 0F) + 1;
            if (passes < draw.passes()) {
                rod.set(Smithing.WORK.get(), passes);
                player.sendOverlayMessage(Component.translatable("smithing.iaf.drawing"));
                return;
            }
            int quality = Quality.of(rod);
            ItemStack one = rod.split(1);
            one.remove(Smithing.WORK.get());
            ItemStack wire = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(draw.result())),
                    draw.count() + level.getRandom().nextInt(draw.countMax() - draw.count() + 1));
            Quality.set(wire, quality);
            Making.teach(player, List.of(wire));
            player.getInventory().placeItemBackInInventory(wire);
            entity.releaseUsingItem();
        }
    }

    public static final class Loader extends SimplePreparableReloadListener<List<Draw>> {
        public static final Identifier ID = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "smithing_drawing");

        @Override
        protected List<Draw> prepare(ResourceManager resources, ProfilerFiller profiler) {
            List<Draw> found = new ArrayList<>();
            resources.listResources("smithing/drawing", path -> path.getPath().endsWith(".json")).forEach((file, resource) -> {
                try (Reader reader = resource.openAsReader()) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    int count;
                    int countMax;
                    if (json.get("count").isJsonArray()) {
                        count = json.getAsJsonArray("count").get(0).getAsInt();
                        countMax = json.getAsJsonArray("count").get(1).getAsInt();
                    } else {
                        count = json.get("count").getAsInt();
                        countMax = count;
                    }
                    Map<String, Float> max = new java.util.HashMap<>();
                    if (json.has("max")) {
                        json.getAsJsonObject("max").entrySet().forEach(entry -> max.put(entry.getKey(), entry.getValue().getAsFloat()));
                    }
                    found.add(new Draw(json.get("input").getAsString(), json.get("result").getAsString(), count, countMax,
                            json.has("passes") ? json.get("passes").getAsInt() : 4, Map.copyOf(max)));
                } catch (Exception exception) {
                    IgnemAdFerrum.LOGGER.warn("Bad drawing data " + file + ": " + exception.getMessage());
                }
            });
            return found;
        }

        @Override
        protected void apply(List<Draw> loaded, ResourceManager resources, ProfilerFiller profiler) {
            draws = List.copyOf(loaded);
        }
    }
}
