package net.picklejar.ignemadferrum.equipment;

import java.util.Arrays;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

public enum EquipmentSlotKind {
    HAT(0, 0, null), COIF(0, 1, null), HELMET(0, 2, EquipmentSlot.HEAD),
    SHIRT(1, 0, null), CHAINMAIL(1, 1, null), CUIRASS(1, 2, EquipmentSlot.CHEST),
    GLOVES(2, 0, null), SLEEVE(2, 1, null), VAMBRACE(2, 2, null),
    TROUSERS(3, 0, null), CHAUSSES(3, 1, null), GREAVES(3, 2, EquipmentSlot.LEGS),
    SHOES(4, 0, null), SOCKS(4, 1, null), BOOTS(4, 2, EquipmentSlot.FEET),
    CHARM(5, 0, null), TABARD(5, 1, null), BAG(5, 2, null);

    public final int row;
    public final int column;
    public final int layer;
    public final int zone;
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

    public String ghost() {
        return name().toLowerCase();
    }

    public static final EquipmentSlotKind[] KEPT = Arrays.stream(values())
            .filter(kind -> kind.vanilla == null).toArray(EquipmentSlotKind[]::new);

    public int keptIndex() {
        for (int i = 0; i < KEPT.length; i++) {
            if (KEPT[i] == this) {
                return i;
            }
        }
        return -1;
    }

    public boolean accepts(ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        if (stack.getItem() instanceof EquipmentItem item) {
            return item.kind() == this;
        }
        return stack.is(tag) && !net.picklejar.ignemadferrum.smithing.TongsItem.loaded(stack);
    }
}
