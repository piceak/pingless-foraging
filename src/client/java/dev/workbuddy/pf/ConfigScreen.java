package dev.workbuddy.pf;

import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorInfoText;
import io.github.notenoughupdates.moulconfig.managed.ManagedConfig;
import kotlin.Unit;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.nio.file.Path;

/**
 * MoulConfig 界面与 {@link PfConfig} 的桥。
 *
 * <p>界面里的字段只是视图，真正生效的是 {@link PfConfig}。
 * 所以每 tick 比一次：界面变了就写回配置，命令改了配置就同步回界面。
 * 界面自己的 JSON（{@code pingless-foraging-ui.json}）只当缓存，不参与逻辑。
 */
public final class ConfigScreen {
	private static final Path FILE = FabricLoader.getInstance().getConfigDir()
			.resolve("pingless-foraging-ui.json");

	private static ManagedConfig<GuiConfig> managed;

	// 上一次同步时的快照，用来判断是哪边动的手
	private static boolean snapEnabled;
	private static int snapSweep;
	private static int snapPing;
	private static int snapPingFree;
	private static int snapLatency;
	private static int snapRadius;
	private static int snapMaxBlocks;
	private static float snapTimeout;

	private ConfigScreen() {
	}

	/** /pinglessforaging 打开这一页。 */
	public static void open() {
		ManagedConfig<GuiConfig> config = managed();
		if (config == null) {
			return;
		}
		GuiText.refreshIfNeeded(config);
		GuiConfig gui = config.getInstance();
		pullFromConfig(gui);
		takeSnapshot(gui);
		Minecraft.getInstance().execute(config::openConfigGui);
	}

	private static ManagedConfig<GuiConfig> managed() {
		if (managed == null) {
			try {
				// InfoText 默认那个编辑器只认一行，换成自己排版的分段正文。
				// 走 Companion 而不是静态 create()，否则和 ManagedDataFile.create 撞重载。
				managed = ManagedConfig.Companion.create(FILE.toFile(), GuiConfig.class, builder -> {
					builder.customProcessor(ConfigEditorInfoText.class,
							(option, annotation) -> new ParagraphEditor(option));
					return Unit.INSTANCE;
				});
				GuiText.applyAll(managed);
			} catch (Throwable t) {
				PinglessForaging.LOGGER.error("[pingless-foraging] MoulConfig 初始化失败", t);
				return null;
			}
		}
		return managed;
	}

	/** 每 tick 调一次，双向对齐。 */
	public static void tick() {
		if (managed == null) {
			return;
		}
		GuiText.refreshIfNeeded(managed);
		GuiConfig gui = managed.getInstance();
		PfConfig cfg = PfConfig.get();

		if (guiChanged(gui)) {
			applyToConfig(gui, cfg);
			cfg.save();
			takeSnapshot(gui);
			return;
		}
		if (configChanged(cfg)) {
			pullFromConfig(gui);
			takeSnapshot(gui);
		}
	}

	/** Sweep / ping 都是文本框，解析失败就当没改（删改重输时很常见）。 */
	private static int parseNumber(String text) {
		if (text == null) {
			return -1;
		}
		String cleaned = text.trim().replace(",", "").replace("_", "");
		if (cleaned.isEmpty()) {
			return -1;
		}
		try {
			return (int) Math.round(Double.parseDouble(cleaned));
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private static boolean guiChanged(GuiConfig g) {
		GuiConfig.AnimationPage a = g.animation;
		GuiConfig.AdvancedPage adv = a.advanced;
		int sweep = parseNumber(a.sweep);
		int ping = parseNumber(a.ping);
		return a.enabled != snapEnabled
				|| (sweep >= 0 && sweep != snapSweep)
				|| (ping >= 0 && ping != snapPing)
				|| adv.pingFree != snapPingFree
				|| adv.latencyOffsetMs != snapLatency
				|| adv.searchRadius != snapRadius
				|| adv.maxHideBlocks != snapMaxBlocks
				|| Math.abs(adv.timeoutMultiplier - snapTimeout) > 1.0e-4;
	}

	private static boolean configChanged(PfConfig c) {
		return c.enabled != snapEnabled
				|| Math.round(c.sweep) != snapSweep
				|| c.pingOverrideMs != snapPing
				|| c.pingFreeMs != snapPingFree
				|| Math.round(c.latencyOffsetMs) != snapLatency
				|| c.searchRadius != snapRadius
				|| c.maxHideBlocks != snapMaxBlocks
				|| Math.abs((float) c.timeoutMultiplier - snapTimeout) > 1.0e-4;
	}

	private static void applyToConfig(GuiConfig g, PfConfig c) {
		GuiConfig.AnimationPage a = g.animation;
		GuiConfig.AdvancedPage adv = a.advanced;
		c.enabled = a.enabled;
		int sweep = parseNumber(a.sweep);
		if (sweep >= 0) {
			c.sweep = sweep;
		}
		int ping = parseNumber(a.ping);
		if (ping >= 0) {
			c.pingOverrideMs = Math.min(ping, 3000);
		}
		c.pingFreeMs = adv.pingFree;
		c.latencyOffsetMs = adv.latencyOffsetMs;
		c.timeoutMultiplier = adv.timeoutMultiplier;
		c.searchRadius = adv.searchRadius;
		c.maxHideBlocks = adv.maxHideBlocks;
	}

	private static void pullFromConfig(GuiConfig g) {
		PfConfig c = PfConfig.get();
		GuiConfig.AnimationPage a = g.animation;
		GuiConfig.AdvancedPage adv = a.advanced;
		a.enabled = c.enabled;
		a.sweep = String.valueOf(Math.round(c.sweep));
		a.ping = String.valueOf(c.pingOverrideMs);
		adv.pingFree = c.pingFreeMs;
		adv.latencyOffsetMs = (int) Math.round(c.latencyOffsetMs);
		adv.timeoutMultiplier = (float) c.timeoutMultiplier;
		adv.searchRadius = c.searchRadius;
		adv.maxHideBlocks = c.maxHideBlocks;
	}

	private static void takeSnapshot(GuiConfig g) {
		GuiConfig.AnimationPage a = g.animation;
		GuiConfig.AdvancedPage adv = a.advanced;
		int sweep = parseNumber(a.sweep);
		if (sweep >= 0) {
			snapSweep = sweep;
		}
		int ping = parseNumber(a.ping);
		if (ping >= 0) {
			snapPing = Math.min(ping, 3000);
		}
		snapEnabled = a.enabled;
		snapPingFree = adv.pingFree;
		snapLatency = adv.latencyOffsetMs;
		snapRadius = adv.searchRadius;
		snapMaxBlocks = adv.maxHideBlocks;
		snapTimeout = adv.timeoutMultiplier;
	}
}
