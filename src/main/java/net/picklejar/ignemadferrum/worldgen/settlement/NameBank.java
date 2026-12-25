package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.entity.SignText;
import net.picklejar.ignemadferrum.IgnemAdFerrum;

import java.util.ArrayList;
import java.util.List;

public record NameBank(String title, List<String> sign, WeightedList<List<List<String>>> patterns) {
    public static final ResourceKey<Registry<NameBank>> REGISTRY = ResourceKey.createRegistryKey(
            Identifier.fromNamespaceAndPath(IgnemAdFerrum.MODID, "names"));
    public static final Codec<NameBank> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("title").forGetter(NameBank::title),
            Codec.STRING.listOf(1, SignText.LINES).optionalFieldOf("sign", List.of()).forGetter(NameBank::sign),
            WeightedList.nonEmptyCodec(ExtraCodecs.nonEmptyList(ExtraCodecs.nonEmptyList(Codec.STRING.listOf()).listOf()))
                    .fieldOf("patterns").forGetter(NameBank::patterns)
    ).apply(instance, NameBank::new));

    List<String> pick(RandomSource random) {
        List<String> parts = new ArrayList<>();
        for (List<String> choices : patterns.getRandomOrThrow(random)) {
            parts.add(choices.get(random.nextInt(choices.size())));
        }
        return List.copyOf(parts);
    }

    private static Component name(List<String> parts) {
        MutableComponent name = Component.empty();
        parts.forEach(part -> name.append(Component.translatable(part)));
        return name;
    }

    Component spell(List<String> parts) {
        return Component.translatable(title, name(parts));
    }

    List<Component> board(List<String> parts) {
        return sign.isEmpty() ? List.of(spell(parts)) : sign.stream().<Component>map(line -> Component.translatable(line, name(parts))).toList();
    }
}
