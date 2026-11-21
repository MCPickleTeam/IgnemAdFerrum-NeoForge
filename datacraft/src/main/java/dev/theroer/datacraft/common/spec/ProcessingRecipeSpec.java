package dev.theroer.datacraft.common.spec;

import java.util.List;
import java.util.Map;

/**
 * Generic description of processing recipes (custom furnaces, machines, etc.).
 * Stores processor id, inputs/outputs, and arbitrary configuration parameters.
 */
public record ProcessingRecipeSpec(
        String processorId,
        List<ItemStackSpec> inputs,
        List<ItemStackSpec> outputs,
        Map<String, Object> properties) {

    public record ItemStackSpec(String item, int count) {
        public ItemStackSpec {
            count = Math.max(1, count);
        }

        public static ItemStackSpec of(String item) {
            return new ItemStackSpec(item, 1);
        }
    }
}
