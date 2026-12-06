package net.picklejar.ignemadferrum.client.anim;

/** The id of the entity a humanoid render state was made from (vanilla keeps it only for players). */
public interface EntityIdHolder {
    int iaf$entityId();

    void iaf$setEntityId(int id);
}
