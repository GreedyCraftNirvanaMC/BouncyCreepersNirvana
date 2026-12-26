package com.gctn.bouncy_creepersnirvana;

import com.gctn.bouncy_creepersnirvana.data.ModData;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(BouncyCreepersNirvana.MODID)
public final class BouncyCreepersNirvana {
    public static final String MODID = "bouncy_creepersnirvana";
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    private static final DeferredRegister<MapCodec<? extends BiomeModifier>> MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<BouncyCreeper>> BOUNCY_CREEPER =
            ENTITIES.register("bouncy_creeper", id -> EntityType.Builder.of(BouncyCreeper::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.7F).eyeHeight(1.0625F).clientTrackingRange(8).updateInterval(1)
                    .build(id.toString()));
    public static final DeferredItem<DeferredSpawnEggItem> SPAWN_EGG = ITEMS.register("bouncy_creeper_spawn_egg",
            () -> new DeferredSpawnEggItem(BOUNCY_CREEPER, 0x0DA70B, 0x000000, new Item.Properties()));

    static final DeferredHolder<SoundEvent, SoundEvent> BOING = sound("boing");
    static final DeferredHolder<SoundEvent, SoundEvent> HURT = sound("hurt");
    static final DeferredHolder<SoundEvent, SoundEvent> DEATH = sound("death");
    static final DeferredHolder<SoundEvent, SoundEvent> INFLATE = sound("inflate");
    static final DeferredHolder<SoundEvent, SoundEvent> POPPING = sound("popping");

    public BouncyCreepersNirvana(IEventBus bus, ModContainer container) {
        MODIFIERS.register("add_spawns", () -> BouncySpawns.CODEC);
        MODIFIERS.register(bus);
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        container.registerConfig(ModConfig.Type.COMMON, BouncyConfig.SPEC);
        bus.addListener(this::attributes);
        bus.addListener(this::placements);
        bus.addListener(this::creativeTab);
        bus.addListener(ModData::gather);
        NeoForge.EVENT_BUS.addListener(BouncySpawns::filterBlockedDimensions);
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String action) {
        return SOUNDS.register("bouncy_creeper_" + action, SoundEvent::createVariableRangeEvent);
    }

    private void attributes(EntityAttributeCreationEvent event) {
        event.put(BOUNCY_CREEPER.get(), Monster.createMonsterAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.JUMP_STRENGTH, 0.5).build());
    }

    private void placements(RegisterSpawnPlacementsEvent event) {
        event.register(BOUNCY_CREEPER.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                BouncySpawns::canSpawn, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(SPAWN_EGG);
        }
    }
}
