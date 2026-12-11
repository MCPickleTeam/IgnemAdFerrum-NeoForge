package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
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

    @ConfigValue("features")
    @Comment("""
            The mod's systems, each on (true) or off (false):
              stamina, wounds, soiling, carrying, skills, smithing_aim, smithing_heat, weapon_blood
            """)
    @Setter
    private java.util.Map<String, Boolean> features = new java.util.LinkedHashMap<>();
}
