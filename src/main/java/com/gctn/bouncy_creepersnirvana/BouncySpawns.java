package com.gctn.bouncy_creepersnirvana;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.event.level.LevelEvent;

public record BouncySpawns() implements BiomeModifier {
    static final MapCodec<BouncySpawns> CODEC = MapCodec.unit(new BouncySpawns());

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.ADD || biome.is(Tags.Biomes.IS_AQUATIC)) {
            return;
        }
        int weight = BouncyConfig.WEIGHT.get();
        int min = BouncyConfig.MIN_GROUP.get();
        int max = BouncyConfig.MAX_GROUP.get();
        if (weight > 0 && min > 0 && max > 0) {
            // 颠倒的上下限会使原版随机数生成器收到非法区间，在构建生成表时统一排序。
            builder.getMobSpawnSettings().addSpawn(MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(
                    BouncyCreepersNirvana.BOUNCY_CREEPER.get(), weight, Math.min(min, max), Math.max(min, max)));
        }
    }

    static boolean canSpawn(EntityType<BouncyCreeper> type, ServerLevelAccessor level, MobSpawnType reason,
                            BlockPos pos, RandomSource random) {
        // 不同维度可以共享群系，必须在已知实际世界时再检查维度。
        return !blocked(level) && Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    static void filterBlockedDimensions(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER
                || !(event.getLevel() instanceof ServerLevelAccessor level) || !blocked(level)) {
            return;
        }
        // 若仅在落点检查时拒绝，黑名单维度仍会抽到本实体并浪费其他怪物的生成机会。
        // 事件在首次删除时才复制原列表，倒序读取当前视图也兼容前序监听器已经修改过列表的情况。
        for (int i = event.getSpawnerDataList().size() - 1; i >= 0; i--) {
            var candidate = event.getSpawnerDataList().get(i);
            if (candidate.type == BouncyCreepersNirvana.BOUNCY_CREEPER.get()) {
                event.removeSpawnerData(candidate);
            }
        }
    }

    private static boolean blocked(ServerLevelAccessor level) {
        return BouncyConfig.BLOCKED_DIMENSIONS.get().contains(level.getLevel().dimension().location().toString());
    }

    @Override
    public MapCodec<BouncySpawns> codec() {
        return CODEC;
    }
}
