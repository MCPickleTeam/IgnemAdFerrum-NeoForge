package net.picklejar.ignemadferrum.combat;

import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Not a check but a measure: how many blows of each weapon it takes to bring down a fighter in each kit, by the
 * game's own damage rule and the real combat data, for a fresh and a winded defender and for attackers of several
 * skills. Writes build/balance.txt.
 */
class BalanceReport {
    // where blows land (an attacker aiming mostly at the body)
    private static final Map<BodyPart, Double> AIM = new LinkedHashMap<>();
    static {
        AIM.put(BodyPart.CHEST, 0.25); AIM.put(BodyPart.ABDOMEN, 0.15); AIM.put(BodyPart.SHOULDER, 0.10);
        AIM.put(BodyPart.ARM, 0.12); AIM.put(BodyPart.CROWN, 0.06); AIM.put(BodyPart.SIDE_HEAD, 0.06);
        AIM.put(BodyPart.FACE, 0.04); AIM.put(BodyPart.NECK, 0.02); AIM.put(BodyPart.THIGH, 0.10);
        AIM.put(BodyPart.KNEE, 0.04); AIM.put(BodyPart.CALF, 0.04); AIM.put(BodyPart.HAND, 0.02);
    }

    private static JsonObject read(String path) throws Exception {
        try (var reader = new InputStreamReader(BalanceReport.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("items");
        }
    }

    // a kit: the things worn, each with its place (0 soft, 1 mail, 2 plate: what the rule lets through)
    private record Kit(String name, String[][] pieces) {
    }

    private static List<CombatDamage.WornLayer> layers(JsonObject armor, Kit kit) {
        List<CombatDamage.WornLayer> list = new ArrayList<>();
        // outermost first, as the game applies them
        for (int column = 2; column >= 0; column--) {
            for (String[] piece : kit.pieces()) {
                if (Integer.parseInt(piece[1]) == column) {
                    list.add(new CombatDamage.WornLayer(ArmorStats.read(armor.getAsJsonObject("iaf:" + piece[0])), column));
                }
            }
        }
        return list;
    }

    // the damage of one blow, averaged over the directions and where it lands
    private static double blow(double base, DamageProfile weapon, List<CombatDamage.WornLayer> worn, boolean winded) {
        double total = 0;
        for (AttackDirection direction : AttackDirection.values()) {
            DamageProfile panel = direction.panel(weapon);
            double b = base * direction.effectiveness(weapon);
            for (Map.Entry<BodyPart, Double> aim : AIM.entrySet()) {
                total += aim.getValue() * CombatDamage.resolveLayers(b, panel, aim.getKey(), worn, winded ? 0.65 : 1.0, winded).damage();
            }
        }
        return total / AttackDirection.values().length;
    }

    @Test
    @EnabledIfSystemProperty(named = "balance", matches = "true")  // gradlew test -Dbalance=true, not every build
    void report() throws Exception {
        JsonObject weapons = read("/data/iaf/combat/weapons/iaf.json");
        JsonObject armor = read("/data/iaf/combat/armor/iaf.json");
        Map<String, Double> damage = new LinkedHashMap<>();  // the item's attack damage + a fist's 1
        damage.put("rusty_hunting_sword", 4.5); damage.put("rusty_short_sword", 5.0); damage.put("rusty_mace", 6.0);
        damage.put("rusty_longsword", 6.5); damage.put("rusty_halberd", 7.0);
        List<Kit> kits = List.of(
                new Kit("clothes (linen)", new String[][] {{"linen_shirt", "0"}, {"linen_trousers", "0"}, {"leather_shoes", "0"}}),
                new Kit("padding (~50 %)", new String[][] {{"padded_coif", "0"}, {"gambeson", "0"}, {"padded_sleeves", "0"},
                        {"linen_trousers", "0"}, {"leather_shoes", "0"}, {"leather_gloves", "0"}}),
                new Kit("mail only", new String[][] {{"linen_shirt", "0"}, {"linen_trousers", "0"}, {"rusty_mail_coif", "1"},
                        {"rusty_mail_hauberk", "1"}, {"rusty_mail_chausses", "1"}}),
                new Kit("plate only", new String[][] {{"linen_shirt", "0"}, {"linen_trousers", "0"}, {"rusty_helmet", "2"},
                        {"rusty_cuirass", "2"}, {"rusty_vambraces", "2"}, {"rusty_greaves", "2"}}),
                new Kit("padding + mail", new String[][] {{"padded_coif", "0"}, {"gambeson", "0"}, {"linen_trousers", "0"},
                        {"rusty_mail_coif", "1"}, {"rusty_mail_hauberk", "1"}, {"rusty_mail_chausses", "1"}}),
                new Kit("full (pad+mail+plate)", new String[][] {{"padded_coif", "0"}, {"gambeson", "0"}, {"padded_sleeves", "0"},
                        {"linen_trousers", "0"}, {"rusty_mail_coif", "1"}, {"rusty_mail_hauberk", "1"}, {"rusty_mail_chausses", "1"},
                        {"rusty_helmet", "2"}, {"rusty_cuirass", "2"}, {"rusty_vambraces", "2"}, {"rusty_greaves", "2"}}));
        // attackers: players by skill (weapon skill and strength at the same level), a bandit (no skill multiplier)
        Map<String, Double> attackers = new LinkedHashMap<>();
        for (int level : new int[] {1, 10, 20}) {
            double p = (level - 1) / 19.0;
            attackers.put("player L" + level, (0.8 + 0.375 * p) * (0.95 + 0.2 * p));
        }
        attackers.put("bandit", 1.0);
        StringBuilder out = new StringBuilder("Blows to bring down 20 health (fresh defender / winded defender), average over directions and aim\n\n");
        for (Map.Entry<String, Double> attacker : attackers.entrySet()) {
            out.append("== ").append(attacker.getKey()).append(String.format(" (x%.2f)%n", attacker.getValue()));
            out.append(String.format("%-22s", "kit \\ weapon"));
            for (String weapon : damage.keySet()) {
                out.append(String.format("%-22s", weapon.replace("rusty_", "")));
            }
            out.append('\n');
            for (Kit kit : kits) {
                List<CombatDamage.WornLayer> worn = layers(armor, kit);
                out.append(String.format("%-22s", kit.name()));
                for (Map.Entry<String, Double> weapon : damage.entrySet()) {
                    DamageProfile panel = WeaponStats.read(weapons.getAsJsonObject("iaf:" + weapon.getKey())).panel();
                    double base = weapon.getValue() * attacker.getValue();
                    double fresh = blow(base, panel, worn, false);
                    double winded = blow(base, panel, worn, true);
                    out.append(String.format("%-22s", fmt(20 / fresh) + " / " + fmt(20 / winded)));
                }
                out.append('\n');
            }
            out.append('\n');
        }
        Files.createDirectories(Path.of("build"));
        Files.writeString(Path.of("build/balance.txt"), out.toString());
        System.out.println(out);
    }

    private static String fmt(double blows) {
        return blows > 99 ? ">99" : String.format("%.1f", blows);
    }
}
