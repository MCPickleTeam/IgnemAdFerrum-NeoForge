package net.picklejar.ignemadferrum.worldgen.settlement;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.picklejar.ignemadferrum.furniture.SignItem;

import java.util.List;

public record Signs(BlockStateProvider post, BlockStateProvider entrance, BlockStateProvider trade) {
    static final Codec<Signs> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockStateProvider.CODEC.fieldOf("post").forGetter(Signs::post),
            BlockStateProvider.CODEC.fieldOf("entrance").forGetter(Signs::entrance),
            BlockStateProvider.CODEC.fieldOf("trade").forGetter(Signs::trade)
    ).apply(instance, Signs::new));

    record Post(int x, int z, Direction facing) {
    }

    void hang(WorldGenLevel level, RandomSource random, BlockPos pos, Direction out, Holder<BuildingType> building) {
        put(level, pos, trade.getState(level, random, pos).trySetValue(BlockStateProperties.HORIZONTAL_FACING, out.getClockWise()),
                SignText.LINES - 1, List.of(Component.translatable(building.unwrapKey().orElseThrow().identifier().toLanguageKey("building"))),
                building.value().icon().map(ItemStack::new).orElse(ItemStack.EMPTY));
    }

    private static void put(WorldGenLevel level, BlockPos pos, BlockState board, int line, List<Component> words, ItemStack shown) {
        level.setBlock(pos, board, 2);
        if (!(level.getBlockEntity(pos) instanceof SignBlockEntity sign)) {
            return;
        }
        SignText text = new SignText();
        for (int i = 0; i < words.size(); i++) {
            text = text.setMessage(line + i, words.get(i));
        }
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        output.store("front_text", SignText.DIRECT_CODEC, text);
        output.store("back_text", SignText.DIRECT_CODEC, text);
        output.putBoolean("is_waxed", true);
        sign.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), output.buildResult()));
        if (!shown.isEmpty()) {
            SignItem.fix(sign, shown);
        }
    }

    void raise(WorldGenLevel level, Terrain terrain, BoundingBox area, List<Post> posts, List<Component> words) {
        for (Post place : posts) {
            if (place.x() < area.minX() || place.x() > area.maxX() || place.z() < area.minZ() || place.z() > area.maxZ()) {
                continue;
            }
            RandomSource random = RandomSource.create(BlockPos.asLong(place.x(), 0, place.z()));
            BlockPos top = new BlockPos(place.x(), terrain.found(level, place.x(), place.z()), place.z());
            boolean fenced = level.getBlockState(top).is(post.getState(level, random, top).getBlock());
            BlockPos pos = top.above(fenced ? 1 : 2);
            if (!fenced) {
                Fence.put(level, random, post, pos.below());
            }
            put(level, pos, entrance.getState(level, random, pos).trySetValue(BlockStateProperties.ROTATION_16,
                    RotationSegment.convertToSegment(place.facing())), (SignText.LINES - words.size()) / 2, words, ItemStack.EMPTY);
        }
    }
}
