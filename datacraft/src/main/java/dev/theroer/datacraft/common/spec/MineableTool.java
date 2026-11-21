package dev.theroer.datacraft.common.spec;

/**
 * Tool types that Minecraft treats as efficient (used in mineable/* tags).
 */
public enum MineableTool {
    PICKAXE("mineable/pickaxe"),
    SHOVEL("mineable/shovel"),
    AXE("mineable/axe"),
    HOE("mineable/hoe"),
    SHEARS("mineable/shears");

    private final String tagPath;

    MineableTool(String tagPath) {
        this.tagPath = tagPath;
    }

    public String tagPath() {
        return tagPath;
    }
}
