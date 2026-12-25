package net.picklejar.ignemadferrum.furniture;

public interface Sittable {
    double HEIGHT = 0.5;

    default boolean backed() {
        return false;
    }
}
