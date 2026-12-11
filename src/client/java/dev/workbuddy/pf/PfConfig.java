package dev.workbuddy.pf;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 配置文件：config/pingless-foraging.json
 *
 * <p>blockMap 是「方块 ID → 树种:部位」，例如：
 * <pre>
 *   "minecraft:fig_log": "FIG:TRUNK",
 *   "minecraft:fig_leaves_log": "FIG:BRANCH",
 *   "minecraft:mangrove_log": "MANGROVE:TRUNK",
 *   "minecraft:helix_log": "HELIX:TRUNK"
 * </pre>
 * 之所以不预填，是因为 Galatea 的木头用的是 Hypixel 自己的方块/材质，
 * 客户端注册名必须用 /pf dump 实测，猜错了整个 mod 就不工作。
 */
public final class PfConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path PATH = FabricLoader.getInstance().getConfigDir().resolve("pingless-foraging.json");

	private static PfConfig instance;

	// ---- 运行开关 ----
	public boolean enabled = true;

	// ---- Sweep ----
	/** 玩家设定的 Sweep（面板真值）。视觉上用「计算值」= 设定值 - 扣除值，见 Compensation。 */
	public double sweep = 100.0;

	// ---- Ping ----
	/** 固定 ping（毫秒）。视觉时长会按它补偿，默认 60。 */
	public int pingOverrideMs = 60;
	/** 减去多少 ping 不补偿（免额）。数字越大，挖掘动画越快，默认 60。 */
	public int pingFreeMs = 60;

	// ---- 时间校准 ----
	/** 在 ping 补偿之外再额外加的毫秒数。 */
	public double latencyOffsetMs = 0.0;
	/** 预测超时倍率：超过 seconds * 这个倍数还没被服务器确认，就回滚显示。 */
	public double timeoutMultiplier = 3.0;
	/** 最短/最长预测时间（毫秒），防止公式在极端 Sweep 下给出离谱值。 */
	public double minPredictMs = 50.0;
	public double maxPredictMs = 3000.0;

	// ---- 范围 ----
	/** 从命中点向周围找同种木头的最大半径（格）。 */
	public int searchRadius = 6;
	/** 单次最多给多少块显示挖掘进度，防止一刀刷出一大片裂纹。 */
	public int maxHideBlocks = 32;

	// ---- 方块映射 ----
	/**
	 * 内置方块表：方块 ID → 树种:部位。
	 *
	 * <p>顺序就是砍伐顺序（Helix 白色在前、红色在后）。这些 ID 是 2026-11 在 Galatea 实测
	 * 用 /pinglessforaging dump 抓到的，所以不需要再手动 bind。
	 */
	private static final String[][] BUILTIN = {
			{"minecraft:stripped_spruce_wood", "FIG:TRUNK"},
			{"minecraft:mangrove_wood", "MANGROVE:TRUNK"},
			{"minecraft:stripped_birch_wood", "HELIX:TRUNK"},
			{"minecraft:stripped_mangrove_wood", "HELIX:TRUNK"},
	};

	public Map<String, String> blockMap = new LinkedHashMap<>();

	// ---- 首次引导 ----
	/** 第一次进世界时弹一次绑定提示。 */
	public boolean firstRunTip = true;

	// ---- 调试 ----
	public boolean debug = false;

	public static PfConfig get() {
		if (instance == null) {
			instance = load();
		}
		return instance;
	}

	private static PfConfig load() {
		PfConfig cfg = new PfConfig();
		try {
			if (Files.exists(PATH)) {
				String json = Files.readString(PATH, StandardCharsets.UTF_8);
				PfConfig read = GSON.fromJson(json, PfConfig.class);
				if (read != null) {
					cfg = read;
					if (cfg.blockMap == null) {
						cfg.blockMap = new LinkedHashMap<>();
					}
					// 旧配置里 -1 表示「自动读取 ping」，现在只支持固定值
					if (cfg.pingOverrideMs < 0) {
						cfg.pingOverrideMs = 60;
					}
				}
			}
		} catch (Exception e) {
			PinglessForaging.LOGGER.warn("[pingless-foraging] 配置读取失败，用默认值", e);
		}
		applyBuiltinBlocks(cfg.blockMap);
		cfg.save();
		return cfg;
	}

	/** 把内置方块补齐（不覆盖用户后来自定义的映射，也不会打乱已有的顺序）。 */
	private static void applyBuiltinBlocks(Map<String, String> map) {
		for (String[] entry : BUILTIN) {
			map.putIfAbsent(entry[0], entry[1]);
		}
	}

	public void save() {
		try {
			Files.createDirectories(PATH.getParent());
			Files.writeString(PATH, GSON.toJson(this), StandardCharsets.UTF_8);
		} catch (IOException e) {
			PinglessForaging.LOGGER.warn("[pingless-foraging] 配置保存失败", e);
		}
	}

	/** blockMap 的值形如 "FIG:TRUNK"。返回 null 表示这个方块我们不管。 */
	public TreeKind kindOf(String blockId) {
		String v = blockMap.get(blockId);
		if (v == null) {
			return null;
		}
		int i = v.indexOf(':');
		return TreeKind.byId(i < 0 ? v : v.substring(0, i));
	}

	public boolean isBranch(String blockId) {
		String v = blockMap.get(blockId);
		return v != null && v.toUpperCase().endsWith(":BRANCH");
	}
}
