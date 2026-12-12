package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

@Getter
@ConfigFile("ignemadferrum/gameplay.yml")
public final class GameplayConfig {

    @ConfigValue("inventory")
    @Comment("""
            How much a body carries:
              hard     - 5 places in the hands and belt, a pouch opens 7 more
              standard - 9 places (the vanilla hotbar), a pouch opens 9 more
              casual   - 9 places and a row of 9 more always, a pouch opens 9 more
            """)
    @Setter
    private String inventory = "hard";

    @ConfigValue("vanilla_changes")
    @Comment("""
            IAF's changes to vanilla: vanilla tools, weapons n armour out of recipes, loot, trades n mobs' hands; ores not
            smelted in a furnace (metal only thru the bloomery); no crafting table (the assembly bench is it).
            false = leave vanilla alone (for modpacks that need vanilla iron tools). needs a world restart.
            """)
    @Setter
    private boolean vanillaChanges = true;

    @ConfigValue("features")
    @Comment("""
            The mod's systems, each on (true) or off (false):
              stamina, wounds, soiling, carrying, skills, smithing_aim, smithing_heat, weapon_blood
            """)
    @Setter
    private Map<String, Boolean> features = new LinkedHashMap<>();
}
