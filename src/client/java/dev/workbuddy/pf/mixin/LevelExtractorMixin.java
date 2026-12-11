package dev.workbuddy.pf.mixin;

import dev.workbuddy.pf.BreakingTracker;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 原版收集「正在被挖的方块」时，顺带把我们预测中的方块也塞进去。
 * 后续渲染完全复用原版逻辑（方块模型 + 裂纹纹理），没有自定义绘制。
 */
@Mixin(LevelExtractor.class)
public class LevelExtractorMixin {
	@Inject(method = "extractBlockDestroyAnimation", at = @At("TAIL"))
	private void pf$appendBreakingBlocks(Camera camera, LevelRenderState state, CallbackInfo ci) {
		BreakingTracker.fill(state);
	}
}
