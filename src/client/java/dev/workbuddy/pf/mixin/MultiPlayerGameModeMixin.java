package dev.workbuddy.pf.mixin;

import dev.workbuddy.pf.PredictionEngine;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 抓「玩家开始左键砍某一块」这个瞬间。
 * 三个注入点都只是「读一下参数」，然后原样放行，不改返回值、不改发包。
 */
@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {
	@Inject(method = "startDestroyBlock", at = @At("HEAD"))
	private void pf$onStartDestroy(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
		PredictionEngine.onStart(pos);
	}

	@Inject(method = "continueDestroyBlock", at = @At("HEAD"))
	private void pf$onContinueDestroy(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
		PredictionEngine.onContinue(pos);
	}

	@Inject(method = "stopDestroyBlock", at = @At("HEAD"))
	private void pf$onStopDestroy(CallbackInfo ci) {
		PredictionEngine.onStop();
	}
}
