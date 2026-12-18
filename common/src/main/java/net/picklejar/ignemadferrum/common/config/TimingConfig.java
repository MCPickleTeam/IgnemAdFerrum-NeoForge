package net.picklejar.ignemadferrum.common.config;

import dev.ua.theroer.magicutils.config.annotations.Comment;
import dev.ua.theroer.magicutils.config.annotations.ConfigFile;
import dev.ua.theroer.magicutils.config.annotations.ConfigValue;
import lombok.Getter;
import lombok.Setter;

import java.util.Map;

@Getter
@ConfigFile("ignemadferrum/timing.yml")
public final class TimingConfig {

    @ConfigValue("enabled")
    @Comment("Enable the interaction timing system. When false, all interactions are instant.")
    @Setter
    private boolean enabled = true;

    @ConfigValue("holdToUse")
    @Comment("Require holding right-click to progress. If false, progress starts on click and continues without holding.")
    @Setter
    private boolean holdToUse = true;

    @ConfigValue("skipInCreative")
    @Comment("Skip timing for players in creative mode.")
    @Setter
    private boolean skipInCreative = true;

    @ConfigValue("globalMultiplier")
    @Comment("Multiplier for interaction times (1.0 = normal, 0.5 = half time, 2.0 = double time)")
    @Setter
    private double globalMultiplier = 1.0;

    @ConfigValue("timedItems")
    @Comment("""
            Items without a universal interface that should be timed on any useOn interaction.
            Key = item ID (e.g. "minecraft:armor_stand"), Value = timer class ID (e.g. "iaf:hang").
            This allows timing items from any mod that don't have a detectable interface.
            Example:
              minecraft:armor_stand: iaf:hang
              some_mod:custom_item: iaf:place_block
            """)
    private Map<String, String> timedItems = Map.of(
            "minecraft:armor_stand", "iaf:hang",
            "minecraft:bone_meal", "iaf:bone_meal"
    );

    @ConfigValue("breakingEnabled")
    @Comment("Break blocks by blows: hold attack, the ring fills, the blow takes some of the block's health. When false, vanilla mining.")
    @Setter
    private boolean breakingEnabled = true;

    @ConfigValue("breakingMultiplier")
    @Comment("Duration of blows (1.0 = normal, 2.0 = twice as long). globalMultiplier is for interactions only.")
    @Setter
    private double breakingMultiplier = 1.0;

    @ConfigValue("breakingStaminaPerPlace")
    @Comment("Stamina placing a block costs. Winded players can neither break nor place.")
    private double breakStaminaPerPlace = 2.0;

    @ConfigValue("breakingBareHandHurts")
    @Comment("Bare fists on wood or stone (block tag iaf:hurts_bare_hand) hurt the player a little.")
    @Setter
    private boolean breakingBareHandHurts = true;

    @ConfigValue("breakingBareHandDamage")
    @Comment("Damage of a full blow with a bare fist (cactus = 1.0).")
    private double breakBareHandDamage = 0.5;

    @ConfigValue("breakingBareHandBruiseChance")
    @Comment("Chance a full blow with a bare fist bruises the arms (0..1).")
    private double breakBareHandBruiseChance = 0.15;

    @ConfigValue("breakingSwingTicks")
    @Comment("Ticks of one blow before strength and tools.")
    private int breakSwingTicks = 16;

    @ConfigValue("breakingHealthPerHardness")
    @Comment("Block health = vanilla hardness x this. Datapacks can set health per block in data/<ns>/iaf_timers/break/*.json.")
    private double breakHealthPerHardness = 20.0;

    @ConfigValue("breakingPowerPerSpeed")
    @Comment("Damage of a full blow = tool mining speed (1 by hand) x this.")
    private double breakPowerPerSpeed = 1.0;

    @ConfigValue("breakingWrongToolFactor")
    @Comment("Blow damage factor when the block needs another tool to drop.")
    private double breakWrongToolFactor = 0.3;

    @ConfigValue("breakingMinPartial")
    @Comment("A blow let go before this part of the ring does no damage.")
    private double breakMinPartial = 0.5;

    @ConfigValue("breakingStaminaPerBlow")
    @Comment("Stamina a full blow costs.")
    private double breakStaminaPerBlow = 7.0;

    @ConfigValue("breakingHealSeconds")
    @Comment("A damaged block heals after this many seconds without blows. Damage lives only in memory, never in the save.")
    private int breakHealSeconds = 30;

    @ConfigValue("breakingStrengthPerLevel")
    @Comment("Each strength level adds this part to blow damage and takes it from blow time.")
    private double breakStrengthPerLevel = 0.02;

    @ConfigValue("craftingEnabled")
    @Comment("Crafting takes time: the arrow fills, closing the screen cancels. When false, vanilla crafting.")
    @Setter
    private boolean craftingEnabled = true;

    @ConfigValue("craftingMultiplier")
    @Comment("Duration of crafts (1.0 = normal, 2.0 = twice as long).")
    @Setter
    private double craftingMultiplier = 1.0;

    @ConfigValue("craftingBaseTicks")
    @Comment("Ticks of a craft before ingredients and skill.")
    private int craftBaseTicks = 20;

    @ConfigValue("craftingTicksPerIngredient")
    @Comment("Ticks each filled grid slot adds. Datapacks can set ticks per item in data/<ns>/iaf_timers/craft/*.json.")
    private int craftTicksPerIngredient = 8;

    @ConfigValue("craftingSkillPerLevel")
    @Comment("Each craftsmanship level takes this part from craft time.")
    private double craftSkillPerLevel = 0.02;

}
