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
public class WorldGameplayConfig {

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
              stamina, wounds, soiling, carrying, skills, knowledge, smithing_aim, smithing_heat, combat,
              directional_combat, body_aim, layer_rules, map_fog, weapon_blood, guide, start_kit
            knowledge off = everything can be made without learning it; what players learnt is kept
            """)
    @Setter
    private Map<String, Boolean> features = new LinkedHashMap<>();

    @ConfigValue("hearth_capacity")
    @Comment("How much fuel a hearth holds: a stick takes 1, a split log 2 (fuel sizes are data: data/<ns>/iaf_hearth/fuel).")
    private int hearthCapacity = 16;

    @ConfigValue("hearth_smolder_seconds")
    @Comment("How long a freshly lit hearth smoulders before it catches or goes out.")
    private int hearthSmolderSeconds = 20;

    @ConfigValue("hearth_go_out_chance")
    @Comment("Chance a smouldering hearth goes out, by how much brushwood it has (1, 2, 3, 4).")
    private java.util.List<Double> hearthGoOutChance = new java.util.ArrayList<>(java.util.List.of(0.75, 0.5, 0.25, 0.0));

    @ConfigValue("hearth_cooking_multiplier")
    @Comment("How many times longer food cooks on a hearth than on a vanilla campfire.")
    private double hearthCookingMultiplier = 3.5;

    @ConfigValue("hearth_food_seconds")
    @Comment("Base cooking time for food that has no campfire recipe, before the cooking multiplier.")
    private int hearthFoodSeconds = 30;

    @ConfigValue("hearth_burn_after")
    @Comment("After food is cooked it burns in this share of its cooking time.")
    private double hearthBurnAfter = 0.5;

    @ConfigValue("hearth_cooked_bonus")
    @Comment("Extra saturation of food cooked on a hearth without a recipe.")
    private double hearthCookedBonus = 0.075;

    @ConfigValue("hearth_burnt_left")
    @Comment("Share of nutrition and saturation left in burnt food.")
    private double hearthBurntLeft = 0.1;

    @ConfigValue("hearth_brushwood_burn_seconds")
    @Comment("How long one brushwood burns once the hearth is lit.")
    private int hearthBrushwoodBurnSeconds = 30;

    @ConfigValue("hearth_embers_seconds")
    @Comment("How long embers glow after the fuel is spent, 0 = straight to ash. Fuel laid on embers catches by itself.")
    private int hearthEmbersSeconds = 600;

    @ConfigValue("village_fire_hours")
    @Comment("Hours of the day when stoves in settlements burn; the rest of the time they glow. Nobody has to feed them.")
    private java.util.List<String> villageFireHours = new java.util.ArrayList<>(java.util.List.of("5-9", "12-14", "17-23"));

    @ConfigValue("fire_drill_chance")
    @Comment("Chance each rub of a fire drill (every half second, after the first second) gets a flame.")
    private double fireDrillChance = 0.12;

    @ConfigValue("fire_drill_stamina")
    @Comment("Stamina each rub of a fire drill costs.")
    private double fireDrillStamina = 2.0;

    @ConfigValue("station_enter_ticks")
    @Comment("How long stepping up to an anvil or an assembly bench takes, in ticks (20 = a second), 0-100. 0 = at once.")
    @Setter
    private int stationEnterTicks = 10;
}
