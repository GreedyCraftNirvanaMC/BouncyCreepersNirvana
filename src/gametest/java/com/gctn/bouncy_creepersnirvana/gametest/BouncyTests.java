package com.gctn.bouncy_creepersnirvana.gametest;

import static com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana.BOUNCY_CREEPER;
import static com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana.MODID;
import static com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana.SPAWN_EGG;

import com.gctn.bouncy_creepersnirvana.BouncyCreeper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(MODID)
@PrefixGameTestTemplate(false)
public final class BouncyTests {
    private static final String ARENA = "test_arena";
    private static final BlockPos CENTER = new BlockPos(5, 2, 5);

    @GameTest(template = ARENA)
    public static void normalCloud(GameTestHelper test) {
        verifyCloud(test, false);
    }

    @GameTest(template = ARENA)
    public static void chargedCloud(GameTestHelper test) {
        verifyCloud(test, true);
    }

    private static void verifyCloud(GameTestHelper test, boolean charged) {
        test.setBlock(CENTER.west(), Blocks.GLASS);
        BouncyCreeper mob = stationary(test);
        if (charged) {
            mob.thunderHit(test.getLevel(), EntityType.LIGHTNING_BOLT.create(test.getLevel()));
            mob.clearFire();
            test.assertTrue(mob.isPowered(), "Lightning failed to charge the mob");
        }
        // 原版苦力怕会把身上的效果转成另一朵云。这里必须只有本模组的一朵云。
        mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
        Pig near = pig(test, CENTER.east());
        Pig far = pig(test, CENTER.east(3));
        Player player = test.makeMockPlayer(GameType.SURVIVAL);
        ItemStack igniter = new ItemStack(charged ? Items.FIRE_CHARGE : Items.FLINT_AND_STEEL);
        player.setItemInHand(InteractionHand.MAIN_HAND, igniter);
        test.assertTrue(mob.interact(player, InteractionHand.MAIN_HAND).consumesAction(), "Igniter was rejected");
        test.assertTrue(mob.isIgnited(), "Manual ignition failed");
        test.assertTrue(charged ? igniter.isEmpty() : igniter.getDamageValue() == 1, "Wrong item cost");
        float radius = charged ? 5 : 2.5F;

        test.runAtTickTime(28, () -> test.assertTrue(mob.isAlive(), "Fuse ended early"));
        test.runAtTickTime(34, () -> {
            test.assertTrue(mob.isRemoved(), "Fuse failed to finish");
            test.assertBlockPresent(Blocks.GLASS, CENTER.west());
            AreaEffectCloud cloud = onlyCloud(test);
            test.assertTrue(cloud.getDuration() == 600 && cloud.getWaitTime() == 10, "Wrong cloud lifetime");
            test.assertTrue(cloud.getRadius() == radius && cloud.getRadiusOnUse() == -0.5F, "Wrong initial radius");
            test.assertTrue(Math.abs(cloud.getRadiusPerTick() + radius / 600) < 0.000001F, "Wrong shrink speed");
            test.assertTrue(!near.hasEffect(MobEffects.LEVITATION) && !near.hasEffect(MobEffects.CONFUSION),
                    "Effects applied before the wait elapsed");
        });
        test.runAtTickTime(44, () -> {
            test.assertTrue(near.getHealth() == near.getMaxHealth(), "Direct explosion damage");
            test.assertTrue(!near.hasEffect(MobEffects.MOVEMENT_SPEED), "Unexpected copied effect");
            checkEffect(test, near.getEffect(MobEffects.LEVITATION), charged ? 280 : 140);
            checkEffect(test, near.getEffect(MobEffects.CONFUSION), charged ? 400 : 200);
            test.assertTrue(far.hasEffect(MobEffects.LEVITATION) == charged, "Wrong reach at three blocks");
            float remaining = radius - (charged ? 1.0F : 0.5F);
            test.assertTrue(Math.abs(onlyCloud(test).getRadius() - remaining) < 0.1F, "Cloud did not shrink on contact");
            test.assertTrue(test.getEntities(EntityType.ITEM).isEmpty(), "Detonation dropped loot");
            test.succeed();
        });
    }

    private static void checkEffect(GameTestHelper test, MobEffectInstance effect, int ticks) {
        test.assertTrue(effect != null && effect.getAmplifier() == 0
                && effect.getDuration() >= ticks - 6 && effect.getDuration() <= ticks, "Unexpected effect: " + effect);
    }

    private static AreaEffectCloud onlyCloud(GameTestHelper test) {
        List<AreaEffectCloud> clouds = test.getEntities(EntityType.AREA_EFFECT_CLOUD);
        test.assertTrue(clouds.size() == 1, "Expected exactly one cloud, found " + clouds.size());
        return clouds.getFirst();
    }

    private static Pig pig(GameTestHelper test, BlockPos pos) {
        Pig pig = test.spawn(EntityType.PIG, pos);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        return pig;
    }

    private static BouncyCreeper stationary(GameTestHelper test) {
        BouncyCreeper mob = test.spawn(BOUNCY_CREEPER.get(), CENTER);
        mob.setNoGravity(true);
        mob.setNoAi(true);
        return mob;
    }

    @GameTest(template = ARENA)
    public static void vanillaCreeperStillExplodes(GameTestHelper test) {
        Pig victim = pig(test, CENTER.east());
        var vanilla = test.spawn(EntityType.CREEPER, CENTER);
        vanilla.setNoAi(true);
        vanilla.setNoGravity(true);
        vanilla.ignite();
        test.runAtTickTime(36, () -> {
            test.assertTrue(vanilla.isRemoved() && victim.getHealth() < victim.getMaxHealth(), "Vanilla explosion changed");
            test.assertTrue(test.getEntities(EntityType.AREA_EFFECT_CLOUD).isEmpty(), "Vanilla creeper emitted gas");
            test.succeed();
        });
    }

    @GameTest(template = ARENA)
    public static void proximityAndLineOfSight(GameTestHelper test) {
        Pig target = pig(test, CENTER.east(2));
        BouncyCreeper mob = test.spawn(BOUNCY_CREEPER.get(), CENTER);
        mob.setNoGravity(true);
        mob.setTarget(target);
        test.runAtTickTime(7, () -> {
            test.assertTrue(mob.getSwellDir() == 1, "Did not prime near a visible target");
            test.setBlock(CENTER.east(), Blocks.STONE);
            test.setBlock(CENTER.east().above(), Blocks.STONE);
        });
        test.runAtTickTime(38, () -> {
            test.assertTrue(mob.isAlive() && mob.getSwellDir() == -1, "Fuse did not stop behind a wall");
            test.setBlock(CENTER.east(), Blocks.AIR);
            test.setBlock(CENTER.east().above(), Blocks.AIR);
        });
        test.runAtTickTime(75, () -> {
            test.assertTrue(mob.isRemoved(), "Did not restart fuse after regaining sight");
            onlyCloud(test);
            test.succeed();
        });
    }

    @GameTest(template = ARENA, timeoutTicks = 135)
    public static void landsAndBouncesAgain(GameTestHelper test) {
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                test.setBlock(x, 1, z, Blocks.STONE);
            }
        }
        BouncyCreeper mob = test.spawn(BOUNCY_CREEPER.get(), CENTER.above(6));
        double ground = test.absolutePos(CENTER).getY();
        test.startSequence()
                .thenWaitUntil(() -> test.assertTrue(mob.onGround(), "Did not land"))
                .thenWaitUntil(() -> test.assertTrue(mob.getY() > ground + 1, "Did not jump"))
                .thenWaitUntil(() -> test.assertTrue(mob.onGround(), "Never returned to the ground"))
                .thenWaitUntil(() -> test.assertTrue(mob.getY() > ground + 1, "Did not jump a second time"))
                .thenExecute(() -> {
                    test.assertTrue(mob.getHealth() == mob.getMaxHealth(), "Took fall damage");
                    test.assertTrue(mob.getSwelling(1) == 0, "Bouncing shortened the fuse");
                })
                .thenSucceed();
    }

    @GameTest(template = ARENA)
    public static void ridingPausesFuse(GameTestHelper test) {
        Pig mount = pig(test, CENTER);
        BouncyCreeper mob = stationary(test);
        test.assertTrue(mob.startRiding(mount, true), "Could not mount test entity");
        mob.ignite();
        test.runAtTickTime(35, () -> {
            test.assertTrue(mob.isAlive() && mob.getSwelling(1) == 0, "Fuse advanced while mounted");
            mob.stopRiding();
        });
        test.runAtTickTime(69, () -> {
            test.assertTrue(mob.isRemoved(), "Fuse stalled after dismounting");
            onlyCloud(test);
            test.succeed();
        });
    }

    @GameTest(template = ARENA)
    public static void savedFuseAndPower(GameTestHelper test) {
        BouncyCreeper mob = stationary(test);
        CompoundTag tag = mob.saveWithoutId(new CompoundTag());
        tag.putBoolean("powered", true);
        tag.putBoolean("ignited", true);
        tag.putBoolean("wasOnGround", true);
        tag.putShort("Fuse", (short) 12);
        tag.putByte("ExplosionRadius", (byte) 10);
        mob.load(tag);
        CompoundTag saved = mob.saveWithoutId(new CompoundTag());
        test.assertTrue(mob.isPowered() && mob.isIgnited() && saved.getBoolean("wasOnGround"), "Lost entity state");
        test.assertTrue(saved.getShort("Fuse") == 12 && saved.getByte("ExplosionRadius") == 10, "Lost fuse data");
        test.runAtTickTime(15, () -> {
            test.assertTrue(onlyCloud(test).getRadius() == 5, "Configured gas radius was overridden by legacy NBT");
            test.succeed();
        });
    }

    @GameTest(template = ARENA)
    public static void skeletonLoot(GameTestHelper test) {
        BouncyCreeper mob = stationary(test);
        test.assertTrue(mob.getLootTable().equals(EntityType.CREEPER.getDefaultLootTable()), "Wrong loot table");
        var skeleton = test.spawn(EntityType.SKELETON, CENTER.east(2));
        mob.hurt(test.getLevel().damageSources().mobAttack(skeleton), 100);
        test.assertTrue(test.getEntities(EntityType.ITEM).stream()
                .anyMatch(item -> item.getItem().is(ItemTags.CREEPER_DROP_MUSIC_DISCS)), "Missing skeleton disc");
        test.succeed();
    }

    @GameTest(template = ARENA)
    public static void chargedHeadLimit(GameTestHelper test) {
        var killer = test.spawn(EntityType.CREEPER, CENTER.west(2));
        killer.thunderHit(test.getLevel(), EntityType.LIGHTNING_BOLT.create(test.getLevel()));
        for (int i = 0; i < 2; i++) {
            stationary(test).hurt(test.getLevel().damageSources().mobAttack(killer), 100);
        }
        long heads = test.getEntities(EntityType.ITEM).stream().filter(e -> e.getItem().is(Items.CREEPER_HEAD)).count();
        test.assertTrue(heads == 1, "A charged killer should grant a single head, got " + heads);
        test.succeed();
    }

    @GameTest(template = ARENA)
    public static void biomeSpawnsAndEgg(GameTestHelper test) {
        var registry = test.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        for (var key : List.of(Biomes.PLAINS, Biomes.FOREST, Biomes.OCEAN, Biomes.RIVER)) {
            var entries = registry.getOrThrow(key).getMobSettings().getMobs(MobCategory.MONSTER).unwrap()
                    .stream().filter(entry -> entry.type == BOUNCY_CREEPER.get()).toList();
            if (key == Biomes.OCEAN || key == Biomes.RIVER) {
                test.assertTrue(entries.isEmpty(), "Water biome should be excluded: " + key);
            } else {
                test.assertTrue(entries.size() == 1, "Missing or duplicated spawn in " + key);
                var entry = entries.getFirst();
                test.assertTrue(entry.getWeight().asInt() == 100 && entry.minCount == 1 && entry.maxCount == 4,
                        "Unexpected group weights");
            }
        }
        test.assertTrue(SpawnEggItem.byId(BOUNCY_CREEPER.get()) == SPAWN_EGG.get(), "Wrong spawn egg mapping");
        test.succeed();
    }
}
