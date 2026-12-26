package com.gctn.bouncy_creepersnirvana;

import static com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana.BOUNCY_CREEPER;
import static com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana.MODID;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.ModifiableBiomeInfo;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(MODID)
@PrefixGameTestTemplate(false)
public final class BouncyConfigTests {
    private static final String ARENA = "test_arena";
    private static final BlockPos CENTER = new BlockPos(5, 2, 5);

    @GameTest(template = ARENA)
    public static void jumpSoundSwitch(GameTestHelper test) {
        var mob = test.spawn(BOUNCY_CREEPER.get(), CENTER);
        List<SoundEvent> sounds = new ArrayList<>();
        Consumer<PlayLevelSoundEvent.AtPosition> listener = event -> {
            if (event.getPosition().equals(mob.position()) && event.getSound() != null) {
                sounds.add(event.getSound().value());
            }
        };
        boolean previous = BouncyConfig.JUMP_SOUND.get();
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listener);
        try {
            BouncyConfig.JUMP_SOUND.set(false);
            mob.jumpFromGround();
            test.assertTrue(mob.getDeltaMovement().y == 0.5 && sounds.isEmpty(), "Muted jump changed motion or emitted audio");
            BouncyConfig.JUMP_SOUND.set(true);
            mob.jumpFromGround();
            test.assertTrue(sounds.equals(List.of(BouncyCreepersNirvana.BOING.get())), "Missing or duplicate jump sound");
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
            BouncyConfig.JUMP_SOUND.set(previous);
        }
        test.succeed();
    }

    @GameTest(template = ARENA)
    public static void zeroSpawnValuesAndInvertedGroup(GameTestHelper test) {
        // 仅在当前服务端刻内改动内存，清除需重启选项的缓存以模拟下一次载入生成表。
        int weight = BouncyConfig.WEIGHT.get();
        int min = BouncyConfig.MIN_GROUP.get();
        int max = BouncyConfig.MAX_GROUP.get();
        try {
            test.assertTrue(spawns(test, 0, 1, 4).isEmpty(), "Zero weight did not disable spawning");
            test.assertTrue(spawns(test, 100, 0, 4).isEmpty(), "Zero minimum did not disable spawning");
            test.assertTrue(spawns(test, 100, 1, 0).isEmpty(), "Zero maximum did not disable spawning");
            var group = spawns(test, 73, 3, 2).getFirst();
            test.assertTrue(group.minCount == 2 && group.maxCount == 3 && group.getWeight().asInt() == 73,
                    "Inverted group range was not normalized");
            spawnSettings(100, 2, 8);
            test.assertTrue(test.spawn(BOUNCY_CREEPER.get(), CENTER).getMaxSpawnClusterSize() == 8,
                    "A large group is still capped at four mobs");
        } finally {
            spawnSettings(weight, min, max);
        }
        test.succeed();
    }

    private static void spawnSettings(int weight, int min, int max) {
        BouncyConfig.WEIGHT.set(weight);
        BouncyConfig.MIN_GROUP.set(min);
        BouncyConfig.MAX_GROUP.set(max);
        BouncyConfig.WEIGHT.clearCache();
        BouncyConfig.MIN_GROUP.clearCache();
        BouncyConfig.MAX_GROUP.clearCache();
    }

    private static List<MobSpawnSettings.SpawnerData> spawns(GameTestHelper test, int weight, int min, int max) {
        spawnSettings(weight, min, max);
        var plains = test.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.PLAINS);
        var original = plains.value().modifiableBiomeInfo().getOriginalBiomeInfo();
        var builder = ModifiableBiomeInfo.BiomeInfo.Builder.copyOf(original);
        new BouncySpawns().modify(plains, BiomeModifier.Phase.ADD, builder);
        return builder.getMobSpawnSettings().getSpawner(MobCategory.MONSTER).stream()
                .filter(entry -> entry.type == BOUNCY_CREEPER.get()).toList();
    }

    @GameTest(template = ARENA)
    public static void dimensionFilter(GameTestHelper test) {
        // 三个维度使用同一个候选列表，确认不会修改共享的群系数据或减少其他实体的权重。
        var original = test.getLevel().registryAccess().registryOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS)
                .getMobSettings().getMobs(MobCategory.MONSTER);
        var before = List.copyOf(original.unwrap());
        for (var key : List.of(Level.NETHER, Level.END, Level.OVERWORLD)) {
            var level = test.getLevel().getServer().getLevel(key);
            test.assertTrue(level != null, "Dimension not loaded: " + key);
            var filtered = EventHooks.getPotentialSpawns(level, MobCategory.MONSTER, BlockPos.ZERO, original).unwrap();
            var expected = before.stream().filter(e -> key == Level.OVERWORLD || e.type != BOUNCY_CREEPER.get()).toList();
            test.assertTrue(filtered.equals(expected) && original.unwrap().equals(before), "Wrong spawn list in " + key);
        }
        var blocked = BouncyConfig.BLOCKED_DIMENSIONS.get();
        try {
            BouncyConfig.BLOCKED_DIMENSIONS.set(List.of());
            var nether = test.getLevel().getServer().getLevel(Level.NETHER);
            test.assertTrue(EventHooks.getPotentialSpawns(nether, MobCategory.MONSTER, BlockPos.ZERO, original)
                    .unwrap().equals(before), "Empty blacklist did not re-enable the Nether");
        } finally {
            BouncyConfig.BLOCKED_DIMENSIONS.set(blocked);
        }
        test.succeed();
    }

    @GameTest(template = ARENA)
    public static void disabledCloud(GameTestHelper test) {
        int duration = BouncyConfig.NORMAL.duration.get();
        try {
            BouncyConfig.NORMAL.duration.set(0);
            var mob = test.spawn(BOUNCY_CREEPER.get(), CENTER);
            mob.explodeCreeper();
            test.assertTrue(mob.isRemoved() && test.getEntities(EntityType.AREA_EFFECT_CLOUD).isEmpty(),
                    "Disabled cloud should leave no entity");
        } finally {
            BouncyConfig.NORMAL.duration.set(duration);
        }
        test.succeed();
    }

    @GameTest(template = ARENA)
    public static void customCloud(GameTestHelper test) {
        var config = BouncyConfig.CHARGED;
        int nausea = config.nausea.get();
        int duration = config.duration.get();
        double radius = config.radius.get();
        var target = test.spawn(EntityType.PIG, CENTER.east(3));
        target.setNoAi(true);
        target.setNoGravity(true);
        try {
            config.nausea.set(0);
            config.duration.set(100);
            config.radius.set(4.0);
            var mob = test.spawn(BOUNCY_CREEPER.get(), CENTER);
            mob.thunderHit(test.getLevel(), EntityType.LIGHTNING_BOLT.create(test.getLevel()));
            mob.explodeCreeper();
            var cloud = test.getEntities(EntityType.AREA_EFFECT_CLOUD).getFirst();
            test.assertTrue(cloud.getRadius() == 4 && cloud.getDuration() == 100, "Custom settings ignored");
        } finally {
            config.nausea.set(nausea);
            config.duration.set(duration);
            config.radius.set(radius);
        }
        test.runAtTickTime(14, () -> {
            test.assertTrue(!target.hasEffect(MobEffects.CONFUSION) && target.hasEffect(MobEffects.LEVITATION),
                    "Disabling one effect should leave the other intact");
            test.succeed();
        });
    }
}
