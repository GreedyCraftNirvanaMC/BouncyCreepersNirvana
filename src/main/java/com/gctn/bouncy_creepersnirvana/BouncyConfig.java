package com.gctn.bouncy_creepersnirvana;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

final class BouncyConfig {
    static final ModConfigSpec SPEC;
    static final ModConfigSpec.IntValue WEIGHT;
    static final ModConfigSpec.IntValue MIN_GROUP;
    static final ModConfigSpec.IntValue MAX_GROUP;
    static final ModConfigSpec.ConfigValue<List<? extends String>> BLOCKED_DIMENSIONS;
    static final ModConfigSpec.BooleanValue JUMP_SOUND;
    static final Cloud NORMAL;
    static final Cloud CHARGED;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("spawning");
        // 群系的生成表在开服时构建，三个数值中的任意一个为零即不加入生成表。
        WEIGHT = builder.comment("Relative monster spawn weight. Zero disables natural spawning.").worldRestart()
                .defineInRange("weight", 100, 0, 10000);
        MIN_GROUP = builder.comment("Minimum group size. Zero disables natural spawning.").worldRestart()
                .defineInRange("minGroup", 1, 0, 64);
        MAX_GROUP = builder.comment("Maximum group size. Zero disables natural spawning.").worldRestart()
                .defineInRange("maxGroup", 4, 0, 64);
        BLOCKED_DIMENSIONS = builder.comment("Dimension IDs excluded from natural spawning. An empty list allows all dimensions.")
                .defineListAllowEmpty("blockedDimensions", List.of("minecraft:the_end", "minecraft:the_nether"),
                        () -> "minecraft:overworld", BouncyConfig::validDimension);
        builder.pop();
        JUMP_SOUND = builder.comment("Play the spring sound on takeoff.").define("jumpSound", true);
        NORMAL = new Cloud(builder, "normal", 2.5, 200, 140);
        CHARGED = new Cloud(builder, "charged", 5.0, 400, 280);
        SPEC = builder.build();
    }

    private static boolean validDimension(Object value) {
        if (!(value instanceof String name) || name.indexOf(':') <= 0 || name.endsWith(":")) {
            return false;
        }
        return ResourceLocation.tryParse(name) != null;
    }

    static final class Cloud {
        final ModConfigSpec.DoubleValue radius;
        final ModConfigSpec.IntValue duration;
        final ModConfigSpec.IntValue nausea;
        final ModConfigSpec.IntValue levitation;

        Cloud(ModConfigSpec.Builder builder, String section, double size, int nauseaTicks, int levitationTicks) {
            builder.push(section);
            radius = builder.comment("Initial cloud radius in blocks.").defineInRange("radius", size, 1.0, 32.0);
            duration = builder.comment("Shrink time in ticks. Zero disables the cloud.")
                    .defineInRange("duration", 600, 0, Integer.MAX_VALUE - 10);
            nausea = builder.comment("Nausea in ticks. Zero disables this effect.")
                    .defineInRange("nausea", nauseaTicks, 0, Integer.MAX_VALUE);
            levitation = builder.comment("Levitation in ticks. Zero disables this effect.")
                    .defineInRange("levitation", levitationTicks, 0, Integer.MAX_VALUE);
            builder.pop();
        }
    }
}
