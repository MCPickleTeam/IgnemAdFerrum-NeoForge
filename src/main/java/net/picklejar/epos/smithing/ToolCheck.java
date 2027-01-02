package net.picklejar.epos.smithing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.resources.Identifier;

final class ToolCheck {
    private ToolCheck() {
    }

    static List<String> problems(Collection<ModularTools.Module> modules, Map<String, Identifier> files,
            Set<String> slots, Collection<HeadKinds.Kind> kinds, Set<String> materials) {
        Set<String> kindIds = new TreeSet<>();
        kinds.forEach(kind -> kindIds.add(kind.id()));
        Set<String> heads = new TreeSet<>(Set.of("any", "eye", "pair", "tang"));
        kinds.forEach(kind -> heads.add(kind.holds()));
        Set<String> parts = new TreeSet<>(Set.of("eye", "stock", "tang"));
        modules.forEach(module -> parts.add(module.holds()));
        List<String> found = new ArrayList<>();
        for (ModularTools.Module module : modules) {
            String where = files.containsKey(module.item()) ? files.get(module.item()).toString() : module.item();
            unknown(found, where, "slot", module.slot(), slots);
            unknown(found, where, "holds", module.holds(), heads);
            if (module.slot().equals(ToolSlots.HEAD)) {
                unknown(found, where, "kind", module.kind(), kindIds);
                unknown(found, where, "material", module.material(), materials);
            }
        }
        Set<String> lengths = new TreeSet<>();
        modules.stream().filter(module -> module.slot().equals(ToolSlots.HANDLE)).forEach(module -> lengths.add(module.length()));
        for (HeadKinds.Kind kind : kinds) {
            String where = "smithing/kinds/" + kind.id() + ".json";
            unknown(found, where, "holds", kind.holds(), parts);
            if (!lengths.isEmpty() && !kind.bare()) {
                unknown(found, where, "handle", kind.handle(), lengths);
            }
        }
        found.sort(null);
        return found;
    }

    private static void unknown(List<String> found, String where, String field, String value, Set<String> known) {
        if (!known.contains(value)) {
            found.add(where + ": unknown " + field + " \"" + value + "\", known: " + String.join(", ", new TreeSet<>(known)));
        }
    }
}
