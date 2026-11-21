package dev.theroer.datacraft.common.spec;

/**
 * Describes loot behavior: drop the block itself or a raw item.
 */
public record LootSpec(LootType type, String drop, boolean fortune, int bonusMultiplier, boolean explosionDecay) {
    public static LootSpec dropSelf() {
        return new LootSpec(LootType.SELF, null, false, 0, true);
    }

    public static LootSpec drop(String dropItem, boolean fortune) {
        return new LootSpec(LootType.ORE, dropItem, fortune, 1, true);
    }

    public enum LootType {
        SELF,
        ORE
    }
}
