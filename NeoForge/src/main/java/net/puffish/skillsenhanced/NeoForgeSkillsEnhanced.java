package net.puffish.skillsenhanced;

import net.minecraft.commands.synchronization.ArgumentTypeInfos;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.commands.synchronization.SingletonArgumentInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.puffish.skillsenhanced.client.PuffishNodeHitTest;
import net.puffish.skillsenhanced.client.SkillHitBoxSettings;
import net.puffish.skillsenhanced.client.SkillsEditorScreen;
import net.puffish.skillsenhanced.network.SkillsEditorNetwork;
import net.puffish.skillsenhanced.server.CategoryIdArgumentType;
import net.puffish.skillsenhanced.server.EditorCommands;

@Mod(NeoForgeSkillsEnhanced.MOD_ID)
public final class NeoForgeSkillsEnhanced {
	public static final String MOD_ID = "puffish_skills_enhanced";
	private static final DeferredRegister<ArgumentTypeInfo<?, ?>> ARGUMENT_SERIALIZERS =
			DeferredRegister.create(BuiltInRegistries.COMMAND_ARGUMENT_TYPE, MOD_ID);
	private static final DeferredHolder<ArgumentTypeInfo<?, ?>, SingletonArgumentInfo<CategoryIdArgumentType>>
			CATEGORY_ID_SERIALIZER = ARGUMENT_SERIALIZERS.register("category_id",
					() -> ArgumentTypeInfos.registerByClass(CategoryIdArgumentType.class,
							SingletonArgumentInfo.contextFree(CategoryIdArgumentType::categoryId)));

	public NeoForgeSkillsEnhanced(IEventBus modEventBus, ModContainer modContainer) {
		modContainer.registerConfig(ModConfig.Type.CLIENT, NeoForgeClientConfig.SPEC);
		SkillHitBoxSettings.setEditorEnabled(NeoForgeClientConfig.PIXEL_ACCURATE_HITBOXES_EDITOR::get);
		SkillHitBoxSettings.setSkillScreenEnabled(NeoForgeClientConfig.PIXEL_ACCURATE_HITBOXES_SKILL_SCREEN::get);
		SkillHitBoxSettings.setEditorOverlayEnabled(NeoForgeClientConfig.SHOW_HIT_BOXES::get);
		ARGUMENT_SERIALIZERS.register(modEventBus);
		modEventBus.addListener(SkillsEditorNetwork::register);
		if (FMLEnvironment.getDist() == Dist.CLIENT) {
			modEventBus.addListener(AddClientReloadListenersEvent.class, event -> event.addListener(
					Identifier.fromNamespaceAndPath(MOD_ID, "node_hit_masks"),
					new SimplePreparableReloadListener<Void>() {
						@Override
						protected Void prepare(ResourceManager manager, ProfilerFiller profiler) {
							return null;
						}

						@Override
						protected void apply(Void ignored, ResourceManager manager, ProfilerFiller profiler) {
							PuffishNodeHitTest.clearMasks();
							SkillsEditorScreen.clearHitMasks();
						}
					}));
		}
		NeoForge.EVENT_BUS.addListener(EditorCommands::register);
	}
}
