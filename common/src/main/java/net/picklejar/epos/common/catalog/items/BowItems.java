package net.picklejar.epos.common.catalog.items;

import dev.theroer.datacraft.common.catalog.items.ItemDefinition;
import dev.theroer.datacraft.common.spec.ItemEntry;
import java.util.ArrayList;
import java.util.List;

public final class BowItems {
    private static final String[][] WOODS = {
            {"maple", "Maple", "Кленові", "Кленове"}, {"hornbeam", "Hornbeam", "Грабові", "Грабове"}, {"beech", "Beech", "Букові", "Букове"},
            {"larch", "Larch", "Модринові", "Модринове"}, {"cedar", "Cedar", "Кедрові", "Кедрове"}, {"cypress", "Cypress", "Кипарисові", "Кипарисове"}};

    private BowItems() {
    }

    private static ItemEntry.Builder named(String id, String english, String ukrainian) {
        return ItemEntry.builder(id).name("en_us", english).name("uk_ua", ukrainian);
    }

    public static ItemDefinition[] definitions() {
        List<ItemDefinition> all = new ArrayList<>();
        all.add(() -> named("bow", "Bow", "Лук").factory("epos:bow").stack(1).durability(300).ownItemModel().build());
        all.add(() -> named("crossbow", "Crossbow", "Арбалет").factory("epos:crossbow").stack(1).durability(420).ownItemModel().build());
        for (String[] wood : WOODS) {
            all.add(() -> named(wood[0] + "_bow_limbs", wood[1] + " Bow Limbs", wood[2] + " плечі лука").build());
        }
        all.add(() -> named("recurved_bow_limbs", "Recurved Bow Limbs", "Вигнуті плечі лука").build());
        all.add(() -> named("wooden_crossbow_prod", "Wooden Crossbow Prod", "Дерев'яні плечі арбалета").build());
        all.add(() -> named("horn_crossbow_prod", "Horn Crossbow Prod", "Рогові плечі арбалета").build());
        for (String[] wood : WOODS) {
            all.add(() -> named(wood[0] + "_crossbow_stock", wood[1] + " Crossbow Stock", wood[3] + " ложе арбалета").build());
        }
        all.add(() -> named("bowstring", "Bowstring", "Тетива").build());
        all.add(() -> named("fibre_bowstring", "Fibre Bowstring", "Волокняна тетива").build());
        all.add(() -> named("sinew_bowstring", "Sinew Bowstring", "Тетива з жил").build());
        all.add(() -> named("rawhide_bowstring", "Rawhide Bowstring", "Сирицева тетива").build());
        all.add(() -> named("rawhide_backing", "Rawhide Bow Backing", "Сирицева підклейка лука").build());
        all.add(() -> named("horn_backing", "Horn Bow Plates", "Рогові накладки лука").build());
        all.add(() -> named("horn_tips", "Horn Bow Tips", "Рогові кінчики лука").build());
        all.add(() -> named("bone_tips", "Bone Bow Tips", "Кістяні кінчики лука").build());
        all.add(() -> named("sinew", "Sinew", "Жили").build());
        all.add(() -> named("horn", "Horn", "Ріг").tag("epos:raw_materials").build());
        return all.toArray(ItemDefinition[]::new);
    }
}
