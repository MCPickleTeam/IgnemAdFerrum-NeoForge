package net.picklejar.epos.trade;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.picklejar.epos.Epos;
import net.picklejar.epos.entity.NpcRecipes;
import net.picklejar.epos.entity.Person;
import net.picklejar.epos.entity.Theft;
import net.picklejar.epos.equipment.TooHeavyTho;
import net.picklejar.epos.faction.Deed;
import net.picklejar.epos.faction.Factions;
import net.picklejar.epos.faction.Reputation;
import net.picklejar.epos.faction.ReputationRank;
import net.picklejar.epos.skills.Perk;
import net.picklejar.epos.skills.Skill;
import net.picklejar.epos.skills.Skills;

public final class Shop {
    public static final Codec<Shop> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("day").forGetter(shop -> shop.day),
            Codec.INT.fieldOf("purse").forGetter(shop -> shop.purse),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("left").forGetter(shop -> Map.copyOf(shop.left))
    ).apply(instance, Shop::new));

    private static final Identifier TRADED = Identifier.fromNamespaceAndPath(Epos.MODID, "traded");
    private static final float LIKING = 0.15F;
    private static final float CHEAPEST = 0.75F;
    private static final float BEST_PAID = 1.1F;
    private static final float DEED_VALUE = 20;
    private static final float INSULT = -4;
    private static final float GENEROUS = 30;
    private static final float MOST_GENEROUS = 8;
    private static final int HAGGLED_XP = 15;
    private static final int SAVED_XP = 4;
    private static final int MOST_SAVED_XP = 60;

    private final Map<String, Integer> left;
    private final Map<UUID, Integer> patience = new HashMap<>();
    private final Set<UUID> lastWords = new HashSet<>();
    private long calmed;
    private long day;
    private int purse;

    public record Lot(ItemStack stack, int tenths, int most, String key) {
    }

    public record Deal(Map<Lot, Integer> takes, Map<Lot, Integer> gives) {
        int bought() {
            return Math.ceilDiv(sum(takes), Coin.TENTHS);
        }

        int sold() {
            return sum(gives) / Coin.TENTHS;
        }

        int volume() {
            return bought() + sold();
        }

        public int asked() {
            return bought() - sold();
        }

        private static int sum(Map<Lot, Integer> lots) {
            return lots.entrySet().stream().mapToInt(entry -> entry.getKey().tenths() * entry.getValue()).sum();
        }
    }

    public Shop() {
        this(-1, 0, Map.of());
    }

    private static final float STOLEN_PAYS = 0.6F;

    private Shop(long day, int purse, Map<String, Integer> left) {
        this.day = day;
        this.purse = purse;
        this.left = new HashMap<>(left);
    }

    public int purse() {
        return purse;
    }

    private static String key(Wares.Sells one) {
        return "sells " + one.item().getRegisteredName();
    }

    public void restock(Wares wares, NpcRecipes.Mastery mastery, long today, RandomSource random) {
        if (calmed != today) {
            calmed = today;
            patience.clear();
            lastWords.clear();
        }
        if (day >= 0 && today - day < wares.restockDays()) {
            return;
        }
        day = today;
        left.clear();
        purse = Math.round(mastery.purse() * (wares.purseMin() + random.nextInt(Math.max(1, wares.purseMax() - wares.purseMin() + 1))));
        for (Wares.Sells one : wares.sells()) {
            if (random.nextFloat() < one.chance() && mastery.rank() >= one.rank()) {
                left.put(key(one), one.count() * (1 + random.nextInt(one.stock())));
            }
        }
        for (int i = 0; i < wares.buys().size(); i++) {
            left.put("buys " + i, wares.buys().get(i).count() * wares.buys().get(i).limit());
        }
    }

    public void made(Wares wares, NpcRecipes.Mastery mastery, RandomSource random) {
        List<Wares.Sells> some = wares.sells().stream().filter(one -> mastery.rank() >= one.rank()
                && left.getOrDefault(key(one), 0) + one.count() <= one.count() * one.stock()).toList();
        if (!some.isEmpty()) {
            Wares.Sells one = some.get(random.nextInt(some.size()));
            left.merge(key(one), one.count(), Integer::sum);
        }
    }

    public static float rate(Player player, Person person) {
        float rank = Reputation.rank(player, person.faction()).map(ReputationRank::price).orElse(1.0F);
        return rate(rank, person.attitude(player));
    }

    static float rate(float rank, float attitude) {
        return Math.max(CHEAPEST, rank * (1 - LIKING * attitude / 100));
    }

    static int asks(int price, int count, float rate) {
        return Math.max(1, Math.round(price * rate * Coin.TENTHS / count));
    }

    static int pays(int price, int count, float rate) {
        return Math.max(1, (int) (price * Math.min(BEST_PAID, 2 - rate) * Coin.TENTHS / count));
    }

    private static int pays(int price, int count, float rate, boolean stolen) {
        int pays = pays(price, count, rate);
        return stolen ? Math.max(1, Math.round(pays * STOLEN_PAYS)) : pays;
    }

    public List<Lot> goods(Player player, Person person, Wares wares) {
        float rate = rate(player, person);
        float reputation = Reputation.of(player, person.faction());
        List<Lot> lots = new ArrayList<>();
        for (Wares.Sells one : wares.sells()) {
            int count = left.getOrDefault(key(one), 0);
            if (count > 0 && reputation >= one.reputation()) {
                lots.add(new Lot(new ItemStack(one.item(), 1), asks(one.price(), one.count(), rate), count, key(one)));
            }
        }
        return lots;
    }

    public List<Lot> belongings(Player player, Person person, Wares wares) {
        float rate = rate(player, person);
        List<Lot> lots = new ArrayList<>();
        for (ItemStack stack : carried(player)) {
            if (stack.isEmpty() || Coin.of(stack) != null || lots.stream().anyMatch(lot -> ItemStack.isSameItemSameComponents(lot.stack(), stack))) {
                continue;
            }
            int held = held(player, stack);
            Lot lot = new Lot(stack.copyWithCount(1), 0, held, "");
            Theft.Stolen stolen = Theft.stolen(stack);
            boolean known = stolen != null && stolen.village().equals(person.village());
            for (int i = 0; i < wares.buys().size() && !stack.isDamaged() && !known; i++) {
                Wares.Buys one = wares.buys().get(i);
                if (one.items().contains(stack.typeHolder())) {
                    lot = new Lot(lot.stack(), pays(one.price(), one.count(), rate, stolen != null), Math.min(held, left.getOrDefault("buys " + i, 0)), "buys " + i);
                    break;
                }
            }
            lots.add(lot);
        }
        return lots;
    }

    private static int held(Player player, ItemStack kind) {
        return carried(player).stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, kind)).mapToInt(ItemStack::getCount).sum();
    }

    private static List<ItemStack> carried(Player player) {
        return player.getInventory().getNonEquipmentItems();
    }

    private boolean fits(Map<Lot, Integer> lots) {
        Map<String, Integer> moved = new HashMap<>();
        lots.forEach((lot, count) -> moved.merge(lot.key(), count, Integer::sum));
        return moved.entrySet().stream().allMatch(entry -> entry.getValue() <= left.getOrDefault(entry.getKey(), 0));
    }

    private static boolean roomFor(Player player, Deal deal, List<ItemStack> coins) {
        List<ItemStack> slots = new ArrayList<>();
        List<Integer> places = new ArrayList<>();
        List<ItemStack> carried = carried(player);
        Map<Lot, Integer> goes = new HashMap<>(deal.gives);
        for (int i = 0; i < carried.size(); i++) {
            ItemStack stack = carried.get(i).copy();
            goes.replaceAll((lot, count) -> {
                int some = ItemStack.isSameItemSameComponents(stack, lot.stack()) ? Math.min(count, stack.getCount()) : 0;
                stack.shrink(some);
                return count - some;
            });
            if (TooHeavyTho.open(player, i)) {
                slots.add(stack);
                places.add(i);
            }
        }
        List<ItemStack> comes = new ArrayList<>(coins);
        deal.takes.forEach((lot, count) -> comes.addAll(stacks(lot.stack(), count)));
        for (ItemStack stack : comes) {
            int rest = stack.getCount();
            for (int i = 0; i < slots.size() && rest > 0; i++) {
                ItemStack there = slots.get(i);
                int some = !TooHeavyTho.takes(player, places.get(i), stack) ? 0 : there.isEmpty() ? rest : ItemStack.isSameItemSameComponents(there, stack) ? Math.min(rest, there.getMaxStackSize() - there.getCount()) : 0;
                if (some > 0) {
                    slots.set(i, stack.copyWithCount(there.getCount() + some));
                    rest -= some;
                }
            }
            if (rest > 0) {
                return false;
            }
        }
        return true;
    }

    private static List<ItemStack> stacks(ItemStack kind, int count) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int rest = count; rest > 0; rest -= kind.getMaxStackSize()) {
            stacks.add(kind.copyWithCount(Math.min(rest, kind.getMaxStackSize())));
        }
        return stacks;
    }

    public static int money(Player player, Person person) {
        var worth = Coin.worth(Factions.of(player.registryAccess()), person.faction());
        int sum = 0;
        for (ItemStack stack : player.getInventory()) {
            sum += worth.applyAsInt(stack) * stack.getCount();
        }
        return sum / Coin.TENTHS;
    }

    public String deal(ServerPlayer player, Person person, Deal deal, int stands, int offered) {
        if (deal.takes.isEmpty() && deal.gives.isEmpty() || !fits(deal.takes)
                || deal.gives.entrySet().stream().anyMatch(entry -> held(player, entry.getKey().stack()) < entry.getValue())) {
            return "gone";
        }
        if (!fits(deal.gives)) {
            return "enough";
        }
        int price = Math.min(offered, deal.asked() + Haggle.reach(deal.volume()));
        if (price > money(player, person)) {
            return "too_poor";
        }
        if (-price > purse) {
            return "empty_purse";
        }
        if (!roomFor(player, deal, Coin.minted(person.faction(), Math.max(0, -price)))) {
            return "no_room";
        }
        if (price < stands) {
            if (patience(player) <= 0) {
                return "tired";
            }
            int limit = limit(player, person, deal);
            if (price < limit) {
                return refused(player, person, Haggle.costs(limit, price, deal.volume()));
            }
        }
        if (price > 0 && !Coin.take(player, Coin.worth(Factions.of(player.registryAccess()), person.faction()), price, person.faction())) {
            return "too_poor";
        }
        deal.gives.forEach((lot, count) -> {
            int takes = count;
            for (ItemStack stack : carried(player)) {
                if (takes > 0 && ItemStack.isSameItemSameComponents(stack, lot.stack())) {
                    int some = Math.min(takes, stack.getCount());
                    stack.shrink(some);
                    takes -= some;
                }
            }
            left.merge(lot.key(), -count, Integer::sum);
        });
        deal.takes.forEach((lot, count) -> {
            Coin.give(player, stacks(lot.stack(), count));
            left.merge(lot.key(), -count, Integer::sum);
        });
        if (price < 0) {
            Coin.give(player, Coin.minted(person.faction(), -price));
        }
        purse += price;
        Deed.did(player, person.faction(), TRADED, deal.volume() / DEED_VALUE);
        if (price > deal.asked()) {
            person.think(player, Math.min(MOST_GENEROUS, GENEROUS * (price - deal.asked()) / deal.volume()));
        } else if (price < deal.asked()) {
            Skills.gain(player, Skill.SPEECH, HAGGLED_XP + Math.min(MOST_SAVED_XP, SAVED_XP * (deal.asked() - price)));
        }
        patience.remove(player.getUUID());
        lastWords.remove(player.getUUID());
        if (person.once(player, "traded")) {
            person.think(player, 2);
        }
        return "done";
    }

    private String refused(ServerPlayer player, Person person, int costs) {
        int rest = patience(player) - costs;
        if (rest <= 0 && Skills.has(player, Perk.Kind.FINAL_OFFER) && lastWords.add(player.getUUID())) {
            rest = 1;
        }
        patience.put(player.getUUID(), Math.max(0, rest));
        if (rest > 0) {
            return "more";
        }
        person.think(player, INSULT);
        return "insulted";
    }

    private static int limit(Player player, Person person, Deal deal) {
        return Haggle.limit(deal.asked(), deal.volume(), Haggle.yields(person.attitude(player), person.character().yields(), Skills.level(player, Skill.SPEECH)));
    }

    public static int counter(Player player, Person person, Deal deal, int stands) {
        return Haggle.counter(stands, limit(player, person, deal));
    }

    public int patience(Player player) {
        return patience.getOrDefault(player.getUUID(), Haggle.CALM);
    }
}
