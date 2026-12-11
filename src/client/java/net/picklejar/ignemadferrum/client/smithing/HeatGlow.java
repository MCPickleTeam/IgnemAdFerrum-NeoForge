package net.picklejar.ignemadferrum.client.smithing;

/** An item render state that can glow with the heat of its item, or show the grade it was made in (see ItemStackRenderStateMixin). */
public interface HeatGlow {
    /** Tints every layer of the item with this ARGB colour and draws it at full brightness. */
    void iaf$glow(int colour);

    /**
     * Shows how well it was made: low grades dulled and grimy (every layer tinted by this colour, -1 none), the high
     * ones with a sheen over them (foil), the highest also lit from within (bright).
     */
    void iaf$grade(int colour, boolean foil, boolean bright);
}
