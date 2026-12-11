package dev.workbuddy.pf;

import com.google.gson.annotations.Expose;
import io.github.notenoughupdates.moulconfig.Config;
import io.github.notenoughupdates.moulconfig.annotations.Accordion;
import io.github.notenoughupdates.moulconfig.annotations.Category;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorBoolean;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorInfoText;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorSlider;
import io.github.notenoughupdates.moulconfig.annotations.ConfigEditorText;
import io.github.notenoughupdates.moulconfig.annotations.ConfigOption;
import io.github.notenoughupdates.moulconfig.common.text.StructuredText;

/**
 * MoulConfig 配置页（NEU 那套界面）。
 *
 * <p>左边一列：Guide / Animation。
 *
 * <p>Guide 每条 = 一个章节：标题放 {@code name}，
 * 正文整段放 {@code desc}（里面用 \n 分段），
 * 由 {@link ParagraphEditor} 按面板宽度重新换行后绘制。
 * 注意别用默认 InfoText 渲染：它只认一行。
 *
 * <p>数据真身仍然是 {@link PfConfig}，由 {@link ConfigScreen} 每 tick 对齐。
 */
public class GuiConfig extends Config {

	@Expose
	@Category(name = "Guide", desc = "说明 / How to use")
	public GuidePage guide = new GuidePage();

	@Expose
	@Category(name = "Animation", desc = "参数 / Timing")
	public AnimationPage animation = new AnimationPage();

	@Override
	public StructuredText getTitle() {
		return StructuredText.of("§bPingless Foraging");
	}

	/** 一个章节一条：标题 + 整段正文。 */
	public static class GuidePage {
		@Expose
		@ConfigOption(name = "§b§l一、这是什么",
				desc = "Hypixel Galatea 伐木的客户端视觉预测。\n"
						+ "用面板上的 Sweep 和方块 Toughness 算出「这一下多久砍完」，"
						+ "在这段时间里给那几块木头画破坏裂纹，走完就撤。\n"
						+ "不改方块、不改碰撞、不发包、不自动化。"
						+ "方块什么时候真的消失，由服务器决定。")
		@ConfigEditorInfoText(infoTitle = "")
		public boolean section1 = false;

		@Expose
		@ConfigOption(name = "§b§l二、填 Sweep（唯一必填）",
				desc = "打开 Hypixel 属性面板，找到 Sweep 那一行，"
						+ "把数字原样填进 Animation 页的 Sweep 框。\n"
						+ "Sweep 越大 → 单块砍得越快、一次砍的块越多。\n"
						+ "填错整块都不准，换装备后记得回来改。")
		@ConfigEditorInfoText(infoTitle = "")
		public boolean section2 = false;

		@Expose
		@ConfigOption(name = "§b§l三、设 ping",
				desc = "在 Animation 页填你平时的 ping，默认 60。\n"
						+ "作用：让视觉挖矿慢一点，避免「看着挖完其实没挖完」。\n"
						+ "ping 越高视觉越慢，但不会提前。")
		@ConfigEditorInfoText(infoTitle = "")
		public boolean section3 = false;

		@Expose
		@ConfigOption(name = "§b§l四、高级选项（Animation 页底部折叠区）",
				desc = "· 减去 ping（免额）：默认 60。数字越大，挖掘动画越快。\n"
						+ "· 额外延迟：补偿之外再加减毫秒。\n"
						+ "· 超时倍率：多久没被确认就撤掉进度。\n"
						+ "· 搜索半径：找同种木头的最大格数。\n"
						+ "· 单次最多块数：一次最多画多少块。")
		@ConfigEditorInfoText(infoTitle = "")
		public boolean section4 = false;

		@Expose
		@ConfigOption(name = "§b§l五、命令",
				desc = "§7/pinglessforaging §f打开本页\n"
						+ "§7/pinglessforaging status §f看当前值\n"
						+ "§7/pinglessforaging ping §f看 ping 与补偿\n"
						+ "§7/pinglessforaging ping 180 §f改 ping\n"
						+ "§7/pinglessforaging sweep 320 §f改 Sweep\n"
						+ "§7/pinglessforaging toggle §f开关\n"
						+ "§7/pinglessforaging help §f指令表")
		@ConfigEditorInfoText(infoTitle = "")
		public boolean section5 = false;

		@Expose
		@ConfigOption(name = "我已经阅读 / I've read it", desc = "只是标记，没有任何实际作用。")
		@ConfigEditorBoolean
		public boolean readMark = false;
	}

	/** 日常只需要 Sweep 和 ping，其他收进高级里。 */
	public static class AnimationPage {
		@Expose
		@ConfigOption(name = "视觉预测 / Enabled", desc = "关掉后完全恢复原版观感。")
		@ConfigEditorBoolean
		public boolean enabled = true;

		@Expose
		@ConfigOption(name = "Sweep 设定值 / Sweep",
				desc = "面板上的真实 Sweep，直接填数字（例：320 / 1400）。")
		@ConfigEditorText
		public String sweep = "100";

		@Expose
		@ConfigOption(name = "ping（毫秒）",
				desc = "你平时的 ping，直接填数字（例：60 / 180 / 420）。视觉会按它往后拖。")
		@ConfigEditorText
		public String ping = "60";

		@Expose
		@Accordion
		@ConfigOption(name = "高级 / Advanced", desc = "一般不用动。")
		public AdvancedPage advanced = new AdvancedPage();
	}

	public static class AdvancedPage {
		@Expose
		@ConfigOption(name = "减去 ping（免额）",
				desc = "默认 60。数字越大，挖掘动画越快（需要补的延迟更少）。")
		@ConfigEditorSlider(minValue = 0F, maxValue = 300F, minStep = 10F)
		public int pingFree = 60;

		@Expose
		@ConfigOption(name = "额外延迟（毫秒）", desc = "在补偿之外再加减的毫秒数。")
		@ConfigEditorSlider(minValue = -200F, maxValue = 500F, minStep = 10F)
		public int latencyOffsetMs = 0;

		@Expose
		@ConfigOption(name = "超时倍率 / Timeout",
				desc = "超过「耗时 × 这个倍数」还没被服务器确认，就撤掉进度。")
		@ConfigEditorSlider(minValue = 1F, maxValue = 10F, minStep = 0.5F)
		public float timeoutMultiplier = 3F;

		@Expose
		@ConfigOption(name = "搜索半径 / Radius", desc = "从命中点找同种木头的最大格数。")
		@ConfigEditorSlider(minValue = 1F, maxValue = 16F, minStep = 1F)
		public int searchRadius = 6;

		@Expose
		@ConfigOption(name = "单次最多块数 / Max blocks", desc = "一次最多给多少块画裂纹，防误伤。")
		@ConfigEditorSlider(minValue = 1F, maxValue = 64F, minStep = 1F)
		public int maxHideBlocks = 32;
	}
}
