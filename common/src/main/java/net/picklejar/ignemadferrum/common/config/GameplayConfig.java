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

    @ConfigValue("vanilla_substitutes")
    @Comment("While vanilla_changes is on, other mods' recipes take these items instead of removed vanilla ones: from=to.")
    private java.util.List<String> vanillaSubstitutes = new java.util.ArrayList<>(java.util.List.of("minecraft:campfire=iaf:brushwood"));

    @ConfigValue("features")
    @Comment("""
            The mod's systems, each on (true) or off (false):
              stamina, wounds, soiling, carrying, skills, knowledge, smithing_aim, smithing_heat, combat,
              directional_combat, body_aim, layer_rules, map_fog, weapon_blood, guide, start_kit
            knowledge off = everything can be made without learning it; what players learnt is kept
            """)
    @Setter
    private Map<String, Boolean> features = new LinkedHashMap<>();
    @ConfigValue("block_stack_size")
    @Comment("How many full blocks (stone, planks, logs) make one stack: 16, 32 or 64. Needs a restart; keep it the same on server n clients.")
    private int blockStackSize = 32;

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

    @ConfigValue("hearth_cooked_tint")
    @Comment("Colour laid over cooked food, hex RRGGBB.")
    private String hearthCookedTint = "E6CFA8";

    @ConfigValue("hearth_burnt_tint")
    @Comment("Colour laid over burnt food, hex RRGGBB.")
    private String hearthBurntTint = "3E332B";

    @ConfigValue("hearth_light")
    @Comment("Light level of a burning hearth, 0-15.")
    private int hearthLight = 15;

    @ConfigValue("hearth_brushwood_burn_seconds")
    @Comment("How long one brushwood burns once the hearth is lit.")
    private int hearthBrushwoodBurnSeconds = 30;

    @ConfigValue("fire_drill_chance")
    @Comment("Chance each rub of a fire drill (every half second, after the first second) gets a flame.")
    private double fireDrillChance = 0.12;

    @ConfigValue("fire_drill_stamina")
    @Comment("Stamina each rub of a fire drill costs.")
    private double fireDrillStamina = 2.0;
}
