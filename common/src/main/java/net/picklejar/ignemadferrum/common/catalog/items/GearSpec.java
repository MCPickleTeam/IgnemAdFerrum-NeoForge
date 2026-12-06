package net.picklejar.ignemadferrum.common.catalog.items;

/**
 * What the mod needs to know about a worn thing beyond the item itself: the place it is worn in (the name of an
 * equipment place: hat, coif, helmet, shirt, chainmail, cuirass, gloves, sleeve, vambrace, trousers, chausses, greaves,
 * shoes, socks, boots, charm, tabard, bag), how warm it keeps and what it weighs (kg). Its protection is in the combat
 * data ({@code data/<namespace>/combat/armor/}).
 */
public record GearSpec(String slot, double warmth, double weight) {
}
