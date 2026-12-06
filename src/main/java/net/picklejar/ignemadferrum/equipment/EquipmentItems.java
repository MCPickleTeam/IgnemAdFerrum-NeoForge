package net.picklejar.ignemadferrum.equipment;

import dev.theroer.datacraft.neoforge.registry.ItemFactories;
import java.util.Locale;
import net.neoforged.bus.api.IEventBus;
import net.picklejar.ignemadferrum.common.catalog.items.GearItems;
import net.picklejar.ignemadferrum.common.catalog.items.GearSpec;

/**
 * What is worn, layer by layer. The things themselves are listed in the catalog ({@link GearItems}, one line each),
 * and DataCraft registers them, their models, recipes, dye recipes and names; here is only the factory that makes each
 * of them an {@link EquipmentItem} for its place, warmth and weight. An addon's clothing and armour go through the same
 * factory: a catalog line with {@code GearItems.entry(...)} is all it takes.
 */
public final class EquipmentItems {
    private EquipmentItems() {
    }

    public static void register(IEventBus modEventBus) {
        ItemFactories.register(GearItems.FACTORY, (entry, properties) -> {
            GearSpec gear = (GearSpec) entry.extras().payload();
            EquipmentSlotKind kind = EquipmentSlotKind.valueOf(gear.slot().toUpperCase(Locale.ROOT));
            return new EquipmentItem(properties, kind, new EquipmentItem.Stats(gear.warmth(), gear.weight()));
        });
    }
}
