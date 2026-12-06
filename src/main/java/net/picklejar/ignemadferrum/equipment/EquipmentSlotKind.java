package net.picklejar.ignemadferrum.equipment;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

/**
 * The places on the body something can be worn, in layers: for each zone (head, torso, hands, legs, feet) clothing,
 * under-armour and armour, plus a charm, a surcoat over everything and a bag. The armour layer of head, torso, legs and feet is the vanilla
 * armour slot; everything else is kept with the player ({@link PlayerEquipment}). An item fits a place if it is an
 * {@link EquipmentItem} made for it or is in the place's item tag ({@code iaf:equipment/<name>}).
 */
public enum EquipmentSlotKind {
    HAT(0, 0, null), COIF(0, 1, null), HELMET(0, 2, EquipmentSlot.HEAD),
    SHIRT(1, 0, null), CHAINMAIL(1, 1, null), CUIRASS(1, 2, EquipmentSlot.CHEST),
    GLOVES(2, 0, null), SLEEVE(2, 1, null), VAMBRACE(2, 2, null),
    TROUSERS(3, 0, null), CHAUSSES(3, 1, null), GREAVES(3, 2, EquipmentSlot.LEGS),
    SHOES(4, 0, null), SOCKS(4, 1, null), BOOTS(4, 2, EquipmentSlot.FEET),
    CHARM(5, 0, null), TABARD(5, 1, null), BAG(5, 2, null);

    /** Row (0 head .. 4 feet, 5 accessories) and column (0 clothing, 1 under-armour, 2 armour) on the screen. */
    public final int row;
    public final int column;
    /**
     * The layer it is worn in, from the skin out (0 clothing, 1 mail and padding, 2 plate, 3 a surcoat over it all),
     * and the zone of the body it covers (0 head .. 4 feet; 5 for the small things). Like the screen's row and
     * column, except for the surcoat: shown among the accessories, worn outermost on the torso.
     */
    public final int layer;
    public final int zone;
    /** The vanilla armour slot this place is, or null if the mod keeps it. */
    public final EquipmentSlot vanilla;
    public final TagKey<Item> tag;

    EquipmentSlotKind(int row, int column, EquipmentSlot vanilla) {
        this.row = row;
        this.column = column;
        this.layer = row == 5 && column == 1 ? 3 : column;
        this.zone = row == 5 && column == 1 ? 1 : row;
        this.vanilla = vanilla;
        String name = name().toLowerCase();
        this.tag = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "equipment/" + name));
    }

    /** The name of its empty-slot picture. */
    public String ghost() {
        return name().toLowerCase();
    }

    /** The places the mod keeps, in the order of {@link PlayerEquipment}'s container. */
    public static final EquipmentSlotKind[] KEPT = java.util.Arrays.stream(values())
            .filter(kind -> kind.vanilla == null).toArray(EquipmentSlotKind[]::new);

    public int keptIndex() {
        for (int i = 0; i < KEPT.length; i++) {
            if (KEPT[i] == this) {
                return i;
            }
        }
        return -1;
    }

    /** Whether the item may be worn in this place. */
    public boolean accepts(net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        if (stack.getItem() instanceof EquipmentItem item) {
            return item.kind() == this;
        }
        return stack.is(tag);
    }
}
