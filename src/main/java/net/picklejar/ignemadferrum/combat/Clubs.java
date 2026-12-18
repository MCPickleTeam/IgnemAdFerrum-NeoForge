package net.picklejar.ignemadferrum.combat;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

final class Clubs {
    static final List<Item> CLUBS = List.of(Items.STICK, Items.BONE, Items.BLAZE_ROD, Items.BREEZE_ROD);
    private static final Identifier DAMAGE = Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "club_damage");

    private Clubs() {
    }

    static void register(IEventBus modEventBus) {
        modEventBus.addListener((ModifyDefaultComponentsEvent event) -> {
            for (Item club : CLUBS) {
                event.modify(club, (builder, context, item) -> builder.set(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.builder()
                        .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(DAMAGE, 1.0, AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .build()));
            }
        });
    }
}
