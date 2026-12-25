package net.picklejar.ignemadferrum.client;

import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

enum FightKeys implements IKeyConflictContext {
    FIGHT(true), PEACE(false);

    private final boolean fight;

    FightKeys(boolean fight) {
        this.fight = fight;
    }

    @Override
    public boolean isActive() {
        return KeyConflictContext.IN_GAME.isActive() && CombatRose.inFight() == fight;
    }

    @Override
    public boolean conflicts(IKeyConflictContext other) {
        return other == this || !(other instanceof FightKeys) && KeyConflictContext.IN_GAME.conflicts(other);
    }
}
