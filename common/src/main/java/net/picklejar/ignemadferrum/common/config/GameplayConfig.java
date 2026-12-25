package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import lombok.Getter;

@Getter
@ConfigFile("ignemadferrum/gameplay.yml")
public final class GameplayConfig extends WorldGameplayConfig {

    @ConfigValue("vanilla_changes")
    @Comment("""
            IAF's changes to vanilla: vanilla tools, weapons n armour out of recipes, loot, trades n mobs' hands; ores not
            smelted in a furnace (metal only thru the bloomery); no crafting table (the assembly bench is it); trees n saplings grow in IAF's shapes.
            false = leave vanilla alone (for modpacks that need vanilla iron tools). needs a world restart.
            """)
    private boolean vanillaChanges = true;

    @ConfigValue("vanilla_substitutes")
    @Comment("While vanilla_changes is on, other mods' recipes take these items instead of removed vanilla ones: from=to.")
    private java.util.List<String> vanillaSubstitutes = new java.util.ArrayList<>(java.util.List.of("minecraft:campfire=iaf:brushwood"));

    @ConfigValue("block_stack_size")
    @Comment("How many full blocks (stone, planks, logs) make one stack: 16, 32 or 64. Needs a restart; keep it the same on server n clients.")
    private int blockStackSize = 32;

    @ConfigValue("hearth_cooked_tint")
    @Comment("Colour laid over cooked food, hex RRGGBB.")
    private String hearthCookedTint = "E6CFA8";

    @ConfigValue("hearth_burnt_tint")
    @Comment("Colour laid over burnt food, hex RRGGBB.")
    private String hearthBurntTint = "3E332B";

    @ConfigValue("hearth_light")
    @Comment("Light level of a burning hearth, 0-15.")
    private int hearthLight = 15;
}
