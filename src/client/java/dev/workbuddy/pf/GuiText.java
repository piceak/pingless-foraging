package dev.workbuddy.pf;

import io.github.notenoughupdates.moulconfig.common.text.StructuredText;
import io.github.notenoughupdates.moulconfig.managed.ManagedConfig;
import io.github.notenoughupdates.moulconfig.processor.ProcessedCategory;
import io.github.notenoughupdates.moulconfig.processor.ProcessedOption;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * 界面文字的双语替换。
 *
 * <p>MoulConfig 的 {@code @ConfigOption(name/desc)} 只吃编译期字符串常量，
 * 没法跟着游戏语言走。好在 {@code ProcessedOptionImpl} 的 name/desc 是普通 final 字段，
 * 这里用反射把它们换成本次语言对应的文本——编辑器每次绘制都是现读 option，
 * 所以换完立刻生效，不用重建配置。
 *
 * <p>按字段名索引。字段名在这个配置里唯一，够用。
 */
public final class GuiText {
	private static final Map<String, Text> TABLE = new HashMap<>();
	private static String appliedLang = "";

	private GuiText() {
	}

	/** 语言变了就重新套一遍。 */
	public static void refreshIfNeeded(ManagedConfig<GuiConfig> config) {
		if (config == null) {
			return;
		}
		String lang = currentLanguage();
		if (lang.equals(appliedLang)) {
			return;
		}
		applyAll(config);
	}

	public static void applyAll(ManagedConfig<GuiConfig> config) {
		if (config == null || config.getProcessor() == null) {
			return;
		}
		boolean zh = Lang.zh();
		try {
			for (ProcessedCategory category : config.getProcessor().getAllCategories().values()) {
				for (ProcessedOption option : category.getOptions()) {
					apply(option, zh);
				}
			}
			appliedLang = currentLanguage();
		} catch (Throwable t) {
			PinglessForaging.LOGGER.warn("[pingless-foraging] 界面文字切换失败", t);
		}
	}

	private static String currentLanguage() {
		return Lang.zh() ? "zh" : "en";
	}

	private static void apply(ProcessedOption option, boolean zh) {
		Field field = fieldOf(option);
		if (field == null) {
			return;
		}
		Text text = TABLE.get(field.getName());
		if (text == null) {
			return;
		}
		setMember(option, "name", StructuredText.of(zh ? text.zhName : text.enName));
		setMember(option, "desc", StructuredText.of(zh ? text.zhDesc : text.enDesc));
	}

	private static Field fieldOf(ProcessedOption option) {
		if (option instanceof ProcessedOption.HasField hasField) {
			return hasField.getField();
		}
		return null;
	}

	private static void setMember(Object target, String member, Object value) {
		for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
			try {
				Field f = c.getDeclaredField(member);
				f.setAccessible(true);
				f.set(target, value);
				return;
			} catch (NoSuchFieldException ignored) {
				// 往父类找
			} catch (ReflectiveOperationException e) {
				PinglessForaging.LOGGER.warn("[pingless-foraging] 写入界面文字失败: {}", member, e);
				return;
			}
		}
	}

	private static void put(String key, String zhName, String zhDesc, String enName, String enDesc) {
		TABLE.put(key, new Text(zhName, zhDesc, enName, enDesc));
	}

	private record Text(String zhName, String zhDesc, String enName, String enDesc) {
	}

	static {
		// ---------- Guide ----------
		put("section1",
				"§b§l一、这是什么",
				"Hypixel Galatea 伐木的客户端视觉预测。\n"
						+ "用面板上的 Sweep 和方块 Toughness 算出「这一下多久砍完」，"
						+ "在这段时间里给那几块木头画破坏裂纹，走完就撤。\n"
						+ "不改方块、不改碰撞、不发包、不自动化。"
						+ "方块什么时候真的消失，由服务器决定。",
				"§b§l1. What this is",
				"Client-side visual prediction for Hypixel Galatea foraging.\n"
						+ "It reads your Sweep and each block's Toughness to work out how long a hit takes, "
						+ "draws the breaking cracks on those blocks for exactly that long, then removes them.\n"
						+ "No block edits, no collision changes, no packets, no automation. "
						+ "When a block really disappears is up to the server.");

		put("section2",
				"§b§l二、填 Sweep（唯一必填）",
				"打开 Hypixel 属性面板，找到 Sweep 那一行，"
						+ "把数字原样填进 Animation 页的 Sweep 框。\n"
						+ "Sweep 越大 → 单块砍得越快、一次砍的块越多。\n"
						+ "填错整块都不准，换装备后记得回来改。",
				"§b§l2. Set Sweep (the only required value)",
				"Open the Hypixel stats panel, find the Sweep line, "
						+ "and type that number into the Sweep box on the Animation page.\n"
						+ "Higher Sweep -> each block breaks faster and a hit covers more blocks.\n"
						+ "A wrong value makes everything off; update it after changing gear.");

		put("section3",
				"§b§l三、设 ping",
				"在 Animation 页填你平时的 ping，默认 60。\n"
						+ "作用：让视觉挖矿慢一点，避免「看着挖完其实没挖完」。\n"
						+ "ping 越高视觉越慢，但不会提前。",
				"§b§l3. Set ping",
				"Type your usual ping on the Animation page. Default is 60.\n"
						+ "What it does: it slows the visuals down so you never see \"done\" before the server agrees.\n"
						+ "Higher ping means slower visuals, never early ones.");

		put("section4",
				"§b§l四、高级选项（Animation 页底部折叠区）",
				"· 减去 ping（免额）：默认 60。数字越大，挖掘动画越快。\n"
						+ "· 额外延迟：补偿之外再加减毫秒。\n"
						+ "· 超时倍率：多久没被确认就撤掉进度。\n"
						+ "· 搜索半径：找同种木头的最大格数。\n"
						+ "· 单次最多块数：一次最多画多少块。",
				"§b§l4. Advanced options (collapsed at the bottom of Animation)",
				"· Subtract ping (free allowance): default 60. Higher means a faster breaking animation.\n"
						+ "· Extra delay: milliseconds added on top of the compensation.\n"
						+ "· Timeout multiplier: how long before an unconfirmed prediction is dropped.\n"
						+ "· Search radius: max distance to look for the same wood type.\n"
						+ "· Max blocks per hit: how many blocks one hit may draw.");

		put("section5",
				"§b§l五、命令",
				"§7/pinglessforaging §f打开本页\n"
						+ "§7/pinglessforaging status §f看当前值\n"
						+ "§7/pinglessforaging ping §f看 ping 与补偿\n"
						+ "§7/pinglessforaging ping 180 §f改 ping\n"
						+ "§7/pinglessforaging sweep 320 §f改 Sweep\n"
						+ "§7/pinglessforaging toggle §f开关\n"
						+ "§7/pinglessforaging help §f指令表",
				"§b§l5. Commands",
				"§7/pinglessforaging §fopen this screen\n"
						+ "§7/pinglessforaging status §fshow current values\n"
						+ "§7/pinglessforaging ping §fshow ping and compensation\n"
						+ "§7/pinglessforaging ping 180 §fset ping\n"
						+ "§7/pinglessforaging sweep 320 §fset Sweep\n"
						+ "§7/pinglessforaging toggle §fon / off\n"
						+ "§7/pinglessforaging help §fcommand list");

		put("readMark",
				"我已经阅读 / I've read it",
				"只是标记，没有任何实际作用。",
				"I've read it",
				"Just a marker. It does nothing at all.");

		// ---------- Animation ----------
		put("enabled",
				"视觉预测 / Enabled",
				"关掉后完全恢复原版观感。",
				"Visual prediction",
				"Turn it off to get the vanilla look back.");

		put("sweep",
				"Sweep 设定值 / Sweep",
				"面板上的真实 Sweep，直接填数字（例：320 / 1400）。",
				"Sweep",
				"Your real Sweep from the stats panel. Type the number (e.g. 320 / 1400).");

		put("ping",
				"ping（毫秒）",
				"你平时的 ping，直接填数字（例：60 / 180 / 420）。视觉会按它往后拖。",
				"ping (ms)",
				"Your usual ping. Type the number (e.g. 60 / 180 / 420). The visuals are delayed by it.");

		put("advanced",
				"高级 / Advanced",
				"一般不用动。",
				"Advanced",
				"You normally don't need these.");

		put("pingFree",
				"减去 ping（免额）",
				"默认 60。数字越大，挖掘动画越快（需要补的延迟更少）。",
				"Subtract ping (free allowance)",
				"Default 60. Higher means a faster breaking animation (less delay to compensate).");

		put("latencyOffsetMs",
				"额外延迟（毫秒）",
				"在补偿之外再加减的毫秒数。",
				"Extra delay (ms)",
				"Milliseconds added on top of the compensation.");

		put("timeoutMultiplier",
				"超时倍率 / Timeout",
				"超过「耗时 × 这个倍数」还没被服务器确认，就撤掉进度。",
				"Timeout multiplier",
				"Drop a prediction if it is not confirmed within duration x this multiplier.");

		put("searchRadius",
				"搜索半径 / Radius",
				"从命中点找同种木头的最大格数。",
				"Search radius",
				"Max distance from the hit point to look for the same wood type.");

		put("maxHideBlocks",
				"单次最多块数 / Max blocks",
				"一次最多给多少块画裂纹，防误伤。",
				"Max blocks per hit",
				"How many blocks a single hit may draw cracks on.");
	}
}
