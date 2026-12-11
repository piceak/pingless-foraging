package dev.workbuddy.pf;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Pingless Foraging —— Hypixel Galatea 伐木的纯客户端进度预测。
 *
 * <p>这个 mod 只做三件事：
 * <ol>
 *   <li>用 Sweep + Toughness 公式算出「这一下多久砍完」；</li>
 *   <li>按 ping 补偿后的时间给那几块木头画破坏裂纹，走完就撤；</li>
 *   <li>第一次进世界时弹一次 Sweep 提示。</li>
 * </ol>
 * 不改方块、不改渲染、不发包、不碰碰撞箱、不自动化任何操作。
 */
public class PinglessForaging implements ClientModInitializer {
	public static final String MOD_ID = "pingless_foraging";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** 进世界后延迟 3 秒再弹引导，避开加载界面的刷屏。 */
	private static int tipCountdown = -1;

	@Override
	public void onInitializeClient() {
		PfConfig.get();
		LOGGER.info("[pingless-foraging] 已加载（纯客户端视觉预测）");

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			PredictionEngine.tick();
			ConfigScreen.tick();

			if (tipCountdown > 0) {
				tipCountdown--;
				if (tipCountdown == 0) {
					maybeShowFirstRunTip(client);
				}
			}
		});

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> tipCountdown = 60);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			PredictionEngine.reset();
			tipCountdown = -1;
		});

		PfCommand.register();
	}

	private static void maybeShowFirstRunTip(net.minecraft.client.Minecraft client) {
		PfConfig cfg = PfConfig.get();
		if (!cfg.firstRunTip || client.player == null) {
			return;
		}
		cfg.firstRunTip = false;
		cfg.save();
		Guide.showFirstRun(client.player);
	}
}
