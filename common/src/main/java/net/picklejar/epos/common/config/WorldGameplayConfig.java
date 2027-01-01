package net.picklejar.epos.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;

@Getter
@ConfigFile("epos/gameplay.yml")
public class WorldGameplayConfig {

    @ConfigValue("play_style")
    @Comment("""
            The style picked in the main menu: casual, standard or realistic. Picking one writes the settings it needs into
            these files for new worlds. Changing the word here changes nothing else.
            """)
    @Setter
    private String playStyle = "standard";

    @ConfigValue("inventory")
    @Comment("""
            How much a body carries:
              hard     - 5 places in the hands and belt, a pouch adds its own places: 3, 6 or 9
              standard - 9 places (the vanilla hotbar), a pouch adds its own
              casual   - 9 places and a row of 9 more always, a pouch adds its own
            """)
    @Setter
    private String inventory = "standard";

    @ConfigValue("roads")
    @Comment("""
            Whether Terrumbra has roads between its settlements, with the camps, towers and patrols along them.
            Chosen when a world is created. Read when a world is opened, changes only new chunks.
            """)
    @Setter
    private boolean roads = true;

    @ConfigValue("features")
    @Comment("""
            The mod's systems, each on (true) or off (false):
              stamina, wounds, soiling, carrying, skills, knowledge, smithing_aim, smithing_heat, combat,
              directional_combat, mobs_directional, body_aim, layer_rules, map_fog, guide, start_kit,
              simple_crafts (leather, cloth, clay and small metal parts straight in the crafting grid; off unless set),
              simple_smithing (half the blows on the anvil and the assembly bench, a miss spoils no part, a head and a handle make a whole weapon; off unless set),
              hide_detail (a hide is soaked in water and lye, scraped on both sides in small patches, tanned, dried on the frame and kneaded; its quality depends on the work; off unless set),
              lying_items (dropped things lie on the ground instead of turning above it; they still vanish after a while),
              pick_by_hand (dropped things are taken with the use key and not by walking over them),
              no_damage_rules (rock and walls give way only to a pickaxe, planks and doors only to an axe; the rules are data: data/<ns>/epos_timers/no_damage)
            knowledge off = everything can be made without learning it; what players learnt is kept
            """)
    @Setter
    private Map<String, Boolean> features = new LinkedHashMap<>();

    @ConfigValue("hearth_capacity")
    @Comment("How much fuel a hearth holds: a stick takes 1, a split log 2 (fuel sizes are data: data/<ns>/epos_hearth/fuel).")
    private int hearthCapacity = 16;

    @ConfigValue("hearth_smolder_seconds")
    @Comment("How long a freshly lit hearth smoulders before it catches or goes out.")
    private int hearthSmolderSeconds = 20;

    @ConfigValue("hearth_go_out_chance")
    @Comment("Chance a smouldering hearth goes out, by how much brushwood it has (1, 2, 3, 4).")
    @Setter
    private java.util.List<Double> hearthGoOutChance = new java.util.ArrayList<>(java.util.List.of(0.75, 0.5, 0.25, 0.0));

    @ConfigValue("hearth_cooking_multiplier")
    @Comment("How many times longer food cooks on a hearth than on a vanilla campfire.")
    @Setter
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

    @ConfigValue("fire_spread")
    @Comment("""
            How fire behaves in the world:
              embers  - things smoke, glow, burn down to ash, pass heat to what they touch and fall;
                        flame blocks cannot exist, whatever tries to make them
              vanilla - as in the plain game
            Making charcoal works the same either way.
            """)
    @Setter
    private String fireSpread = "embers";

    @ConfigValue("fire_reach")
    @Comment("How many blocks away from where it began a fire can spread (fire_spread: embers).")
    private int fireReach = 32;

    @ConfigValue("wood_kindle_seconds")
    @Comment("How long heated wood (logs, boards, doors) only smokes before it catches (fire_spread: embers).")
    private int woodKindleSeconds = 10;

    @ConfigValue("wood_catch_chance")
    @Comment("Chance from 0 to 1 that bare wood lit by hand, with nothing burning beside it, catches at all (fire_spread: embers).")
    private double woodCatchChance = 0.2;

    @ConfigValue("log_catch_chance")
    @Comment("The same for logs, beams and daub walls. A fire beside them also takes twice as long to heat them (fire_spread: embers).")
    private double logCatchChance = 0.1;

    @ConfigValue("exposure_strength")
    @Comment("How much cold and heat weaken a player: slower stamina, walking and work. 1 as the mod means it, 0.5 half of that, 0 only the icons.")
    @Setter
    private double exposureStrength = 1.0;

    @ConfigValue("living_catch_chance")
    @Comment("How readily a growing tree catches from a fire beside it, compared to cut wood: 1 as readily, 0 never. Low values let a forest fire die out by itself (fire_spread: embers).")
    private double livingCatchChance = 0.03;

    @ConfigValue("smoulder_seconds")
    @Comment("How long wood that has caught only smoulders, with small glowing cracks, before it burns.")
    private int smoulderSeconds = 15;

    @ConfigValue("smoulder_die_chance")
    @Comment("Chance from 0 to 1 that smouldering wood still dies out instead of burning. Covered wood never does.")
    private double smoulderDieChance = 0.1;

    @ConfigValue("cooling_seconds")
    @Comment("How long burnt-out wood that stayed as charred wood still glows. It no longer sets anything alight.")
    private int coolingSeconds = 180;

    @ConfigValue("heat_seconds")
    @Comment("How long wood has to burn before it starts to set fire to what it touches (fire_spread: embers).")
    private int heatSeconds = 15;

    @ConfigValue("wood_burn_seconds")
    @Comment("How long wood burns before only ash is left (fire_spread: embers).")
    private int woodBurnSeconds = 240;

    @ConfigValue("flare_burn_seconds")
    @Comment("How long light things (leaves, wool, straw) burn: they flare at once, without smoking first (fire_spread: embers).")
    private int flareBurnSeconds = 20;

    @ConfigValue("fire_rain_blocks")
    @Comment("How many blocks have to burn, smoulder or glow on in one place for the sky to answer with rain. Firewood, charcoal heaps and hearths don't count. 0 turns it off (fire_spread: embers).")
    private int fireRainBlocks = 250;

    @ConfigValue("fire_storm_blocks")
    @Comment("The same for a thunderstorm, which puts fire out faster than rain. 0 turns it off (fire_spread: embers).")
    private int fireStormBlocks = 600;

    @ConfigValue("fire_clouds_seconds")
    @Comment("How long a fire has to stay that large before the rain comes. A storm gathers twice as fast.")
    private int fireCloudsSeconds = 120;

    @ConfigValue("fire_rain_rest_minutes")
    @Comment("How long after such rain has ended no fire can bring another one, so nobody can keep it raining for ever.")
    private int fireRainRestMinutes = 15;

    @ConfigValue("firewood_kindle_seconds")
    @Comment("How long a lit pile of split logs only smokes: time to cover it, or to beat or pour the fire out.")
    private int firewoodKindleSeconds = 60;

    @ConfigValue("firewood_die_chance")
    @Comment("Chance from 0 to 1 that smoking split logs, or wood next to something burning, die out instead of catching. Covered ones never do.")
    private double firewoodDieChance = 0.3;

    @ConfigValue("firewood_burn_seconds")
    @Comment("How long a pile of split logs burns in the open before only ash is left.")
    private int firewoodBurnSeconds = 600;

    @ConfigValue("charcoal_seconds")
    @Comment("How long covered split logs smoulder before they are charcoal. A game day is 1200.")
    @Setter
    private int charcoalSeconds = 1200;

    @ConfigValue("firewood_per_charcoal")
    @Comment("How many split logs give one charcoal.")
    private int firewoodPerCharcoal = 2;

    @ConfigValue("reputation_kill_share")
    @Comment("How much reputation with their faction a killed person costs. 1 is the whole worth of that person (worth in their npc file), 0 turns it off.")
    private double reputationKillShare = 1.0;

    @ConfigValue("reputation_ally_share")
    @Comment("How much of the worth of a killed person their allies take away as well.")
    private double reputationAllyShare = 0.5;

    @ConfigValue("reputation_enemy_share")
    @Comment("How much of the worth of a killed person their enemies give. Full at the heart of the enemy's sphere, less towards its edge.")
    private double reputationEnemyShare = 0.1;

    @ConfigValue("reputation_witness_share")
    @Comment("What part of that reward counts outside the sphere when one of the enemy's own people is close by.")
    private double reputationWitnessShare = 0.5;

    @ConfigValue("reputation_witness_blocks")
    @Comment("How close that person has to be, in blocks.")
    private int reputationWitnessBlocks = 24;

    @ConfigValue("road_band_share")
    @Comment("How often robbers turn up on the roads. 1 is as usual, 0.5 half as often, 0 turns them off. Camps are not affected.")
    private double roadBandShare = 1.0;

    @ConfigValue("patrol_share")
    @Comment("How often patrols of the land turn up on its roads. 1 is as usual, 0.5 half as often, 0 turns them off.")
    private double patrolShare = 1.0;

    @ConfigValue("raw_hides")
    @Comment("Animals drop raw hides instead of ready leather. The hide is scraped on a hide frame and tanned in a vat.")
    private boolean rawHides = true;

    @ConfigValue("blindling_share")
    @Comment("How often packs of blindlings turn up at night. 1 is the full night of the blindlings, 0.5 half as often, 0 turns them off.")
    private double blindlingShare = 0.4;

    @ConfigValue("blindling_lure_blocks")
    @Comment("How far away, in blocks, a blindling senses the wounded, the bleeding and a fight. Without such a lure it attacks nobody. 0 = nothing lures it.")
    private int blindlingLureBlocks = 40;

    @ConfigValue("blindling_lure_health")
    @Comment("Below what share of health someone lures blindlings even without bleeding, 0-1.")
    private double blindlingLureHealth = 0.6;

    @ConfigValue("blindling_fight_seconds")
    @Comment("How long after a fight both sides still lure blindlings, in seconds.")
    private int blindlingFightSeconds = 60;

    @ConfigValue("blindling_courage")
    @Comment("How many times stronger than the prey and the people beside it a pack has to be to attack. It gives up a fight at half of that. Higher = more careful.")
    private double blindlingCourage = 1.2;

    @ConfigValue("blindling_patience_seconds")
    @Comment("How long a blindling follows prey it does not dare to attack, in seconds.")
    private int blindlingPatienceSeconds = 120;

    @ConfigValue("vat_buckets")
    @Comment("How many buckets a vat holds.")
    private int vatBuckets = 4;

    @ConfigValue("kettle_buckets")
    @Comment("How many buckets a kettle holds.")
    private int kettleBuckets = 2;

    @ConfigValue("vat_time")
    @Comment("Multiplies the time of everything that waits in a vat or boils in a kettle.")
    @Setter
    private double vatTime = 1.0;

    @ConfigValue("tar_yield")
    @Comment("Multiplies the resin and tar that run out of covered smouldering wood and bark.")
    private double tarYield = 1.0;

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
