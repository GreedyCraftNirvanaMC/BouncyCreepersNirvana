package com.gctn.bouncy_creepersnirvana.data;

import static com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana.BOUNCY_CREEPER;
import static com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana.MODID;
import static com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana.SOUNDS;
import static com.gctn.bouncy_creepersnirvana.BouncyCreepersNirvana.SPAWN_EGG;

import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.structures.SnbtToNbt;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

public final class ModData {
    private static final String SUBTITLES = "subtitles." + MODID + ".";
    private static final String CONFIG = MODID + ".configuration.";

    public static void gather(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        generator.addProvider(event.includeServer(), new SnbtToNbt(output, event.getInputs()));
        generator.addProvider(event.includeClient(), new Names(output, false));
        generator.addProvider(event.includeClient(), new Names(output, true));
        generator.addProvider(event.includeClient(), new ItemModelProvider(output, MODID, event.getExistingFileHelper()) {
            @Override
            protected void registerModels() {
                spawnEggItem(SPAWN_EGG.get());
            }
        });
        generator.addProvider(event.includeClient(), new SoundDefinitionsProvider(output, MODID, event.getExistingFileHelper()) {
            @Override
            public void registerSounds() {
                for (var entry : SOUNDS.getEntries()) {
                    var id = entry.getId();
                    add(id, definition().subtitle(SUBTITLES + id.getPath()).with(sound(id)));
                }
            }
        });
    }

    private static final class Names extends LanguageProvider {
        private final boolean chinese;

        Names(PackOutput output, boolean chinese) {
            super(output, MODID, chinese ? "zh_cn" : "en_us");
            this.chinese = chinese;
        }

        @Override
        protected void addTranslations() {
            addEntityType(BOUNCY_CREEPER, chinese ? "弹跳苦力怕" : "Bouncy Creeper");
            addItem(SPAWN_EGG, chinese ? "弹跳苦力怕刷怪蛋" : "Bouncy Creeper Spawn Egg");
            text(SUBTITLES + "bouncy_creeper_boing", "Bouncy Creeper springs", "弹跳苦力怕起跳");
            text(SUBTITLES + "bouncy_creeper_hurt", "Bouncy Creeper squishes", "弹跳苦力怕受到挤压");
            text(SUBTITLES + "bouncy_creeper_death", "Bouncy Creeper dies", "弹跳苦力怕死亡");
            text(SUBTITLES + "bouncy_creeper_inflate", "Bouncy Creeper inflates", "弹跳苦力怕膨胀");
            text(SUBTITLES + "bouncy_creeper_popping", "Bouncy Creeper pops", "弹跳苦力怕爆开");
            text(CONFIG + "title", "Bouncy Creepers", "弹跳苦力怕");
            text(CONFIG + "section.bouncy.creepersnirvana.common.toml", "Gameplay", "玩法设置");
            text(CONFIG + "section.bouncy.creepersnirvana.common.toml.title", "Bouncy Creepers", "弹跳苦力怕");
            section("spawning", "Natural spawning", "自然生成");
            section("normal", "Normal cloud", "普通气云");
            section("charged", "Charged cloud", "高压气云");
            text(CONFIG + "weight", "Spawn weight", "生成权重");
            text(CONFIG + "minGroup", "Minimum group size", "每组最少数量");
            text(CONFIG + "maxGroup", "Maximum group size", "每组最多数量");
            for (String key : new String[]{"weight", "minGroup", "maxGroup"}) {
                text(CONFIG + key + ".tooltip", "A zero in any of these three settings disables natural spawning.",
                        "权重、最少数量、最多数量中任意一项为零时，禁用自然生成。");
            }
            text(CONFIG + "blockedDimensions", "Blocked dimensions", "维度黑名单");
            text(CONFIG + "blockedDimensions.tooltip", "Use namespaced IDs. Leave empty to allow all dimensions.",
                    "填写带命名空间的维度 ID。清空列表后允许在所有维度生成。");
            text(CONFIG + "jumpSound", "Jump sound", "起跳音效");
            text(CONFIG + "jumpSound.tooltip", "Play a spring sound on takeoff.", "起跳时播放弹簧声。");
            text(CONFIG + "radius", "Radius (blocks)", "半径（格）");
            text(CONFIG + "radius.tooltip", "The cloud shrinks by an extra half block per hit.", "每命中一次，半径额外缩小半格。");
            text(CONFIG + "duration", "Shrink time (ticks)", "收缩时间（刻）");
            text(CONFIG + "duration.tooltip", "20 ticks per second. Set to 0 to disable the cloud.", "每秒 20 刻。设为 0 可禁用气云。");
            text(CONFIG + "nausea", "Nausea (ticks)", "反胃时间（刻）");
            text(CONFIG + "levitation", "Levitation (ticks)", "飘浮时间（刻）");
            for (String key : new String[]{"nausea", "levitation"}) {
                text(CONFIG + key + ".tooltip", "20 ticks per second. Set to 0 to disable this effect.",
                        "每秒 20 刻。设为 0 可禁用此效果。");
            }
        }

        private void section(String key, String english, String chinese) {
            text(CONFIG + key, english, chinese);
            text(CONFIG + key + ".button", "Edit", "编辑");
        }

        private void text(String key, String english, String translation) {
            add(key, chinese ? translation : english);
        }
    }
}
