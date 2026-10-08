package net.puffish.skillsenhanced.mixin;

import net.puffish.skillsmod.client.config.skill.ClientSkillConfig;
import net.puffish.skillsmod.client.config.skill.ClientSkillDefinitionConfig;
import net.puffish.skillsmod.client.data.ClientCategoryData;
import net.puffish.skillsmod.client.gui.SkillsScreen;
import net.puffish.skillsenhanced.client.PuffishNodeHitTest;
import net.puffish.skillsenhanced.client.SkillHitBoxSettings;
import org.joml.Vector2i;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Narrows Pufferfish's stock skill tree hit boxes to the pixels a node actually paints.
 *
 * <p>{@code SkillsScreen.isInsideSkill} is a plain rectangle test, and it is used both for the hover highlight
 * and for the release handler that sends a {@code SkillClickOutPacket} for <em>every</em> node whose box
 * contains the cursor. With tightly packed nodes that means one click can trigger several skills at once, and
 * a node whose box is covered by a neighbour's transparent corner cannot be reached at all.
 *
 * <p>Only narrowing is applied here: Pufferfish loops over the skills independently, so there is no second
 * pass that could fall back to the rectangle the way the editor canvas does. Clicking empty space still pans
 * the view because that path goes through {@code isInsideContent}, not this method.
 *
 * <p>{@code remap = false} throughout: the target class and method belong to Pufferfish's own jar and keep their
 * names at runtime, so no refmap entry is required for the selector.
 */
@Mixin(value = SkillsScreen.class, remap = false)
public class SkillsScreenMixin {
	private static boolean announced;

	@Shadow(remap = false)
	private Optional<ClientCategoryData> optActiveCategoryData;

	@Inject(method = "isInsideSkill(Lorg/joml/Vector2i;Lnet/puffish/skillsmod/client/config/skill/ClientSkillConfig;"
			+ "Lnet/puffish/skillsmod/client/config/skill/ClientSkillDefinitionConfig;)Z",
			at = @At("HEAD"), cancellable = true, remap = false)
	private void skillsEnhanced$shrinkToPaintedPixels(Vector2i mousePos, ClientSkillConfig skill,
			ClientSkillDefinitionConfig definition, CallbackInfoReturnable<Boolean> info) {
		if (!SkillHitBoxSettings.skillScreenEnabled()) {
			return;
		}
		if (!announced) {
			announced = true;
			LoggerFactory.getLogger("PufferfishSkillsEnhanced")
					.info("Skill tree hit boxes are narrowed to painted pixels.");
		}
		var half = Math.round(13f * definition.size());
		if (mousePos.x < skill.x() - half || mousePos.y < skill.y() - half
				|| mousePos.x >= skill.x() + half || mousePos.y >= skill.y() + half) {
			info.setReturnValue(false);
			return;
		}
		var state = optActiveCategoryData.map(category -> category.getSkillState(skill)).orElse(null);
		if (PuffishNodeHitTest.outsidePaintedPixels(skill, definition, state, mousePos.x, mousePos.y)) {
			info.setReturnValue(false);
		}
	}

}
