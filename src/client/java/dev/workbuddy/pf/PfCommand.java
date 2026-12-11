package dev.workbuddy.pf;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** /pinglessforaging —— 全部在客户端执行，不向服务器发任何东西。 */
public final class PfCommand {
	private PfCommand() {
	}

	/** 每个指令的一句话说明，help 用。文本在调用时按当前语言生成。 */
	private static String[][] helpRows() {
		return new String[][]{
				{"help", Lang.pick("就是这一页，列出所有指令", "this page - lists every command")},
				{"guide", Lang.pick("打开配置界面（Guide 页），不带参数也是这个",
						"open the config screen (Guide page) - same as no arguments")},
				{"status", Lang.pick("当前状态：设定值、ping 补偿、三种树的计算值",
						"current state: set value, ping compensation, effective value per tree")},
				{"toggle", Lang.pick("视觉预测开关，关掉后完全恢复原版观感",
						"toggle visual prediction; off restores the vanilla look")},
				{"sweep <value>", Lang.pick("填你面板上的真实 Sweep，唯一必填项（例：sweep 320）",
						"your real Sweep from the stats panel, the only required setting (e.g. sweep 320)")},
				{"ping", Lang.pick("看当前 ping、减掉免额后补多少、落哪一档",
						"show your ping, how much is compensated after the allowance, and the bracket")},
				{"ping <ms>", Lang.pick("直接改 ping 固定值（例：ping 180）",
						"set the fixed ping (e.g. ping 180)")},
		};
	}

	public static void register() {
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
				dispatcher.register(ClientCommands.literal("pinglessforaging")
						.executes(PfCommand::openGui)
						.then(ClientCommands.literal("help").executes(PfCommand::help))
						.then(ClientCommands.literal("guide").executes(PfCommand::openGui))
						.then(ClientCommands.literal("toggle").executes(PfCommand::toggle))
						.then(ClientCommands.literal("status").executes(PfCommand::status))
						.then(ClientCommands.literal("sweep")
								.then(ClientCommands.argument("value", DoubleArgumentType.doubleArg(0.0))
										.executes(PfCommand::setSweep)))
						.then(ClientCommands.literal("ping")
								.executes(PfCommand::showPing)
								.then(ClientCommands.argument("ms", IntegerArgumentType.integer(0, 1000))
										.executes(PfCommand::setPing)))
				));
	}

	private static int openGui(CommandContext<FabricClientCommandSource> ctx) {
		ConfigScreen.open();
		return 1;
	}

	private static int help(CommandContext<FabricClientCommandSource> ctx) {
		reply(ctx, Lang.pick("———— Pingless Foraging 指令 ————", "———— Pingless Foraging commands ————"),
				ChatFormatting.AQUA);
		for (String[] row : helpRows()) {
			reply(ctx, "  /pinglessforaging " + row[0], ChatFormatting.WHITE);
			reply(ctx, "      " + row[1], ChatFormatting.GRAY);
		}
		reply(ctx, Lang.pick("必填只有 sweep；方块已内置，不用绑定。",
				"Only 'sweep' is required; blocks are built in, no binding needed."), ChatFormatting.DARK_GRAY);
		return 1;
	}

	private static int toggle(CommandContext<FabricClientCommandSource> ctx) {
		PfConfig cfg = PfConfig.get();
		cfg.enabled = !cfg.enabled;
		cfg.save();
		if (!cfg.enabled) {
			PredictionEngine.reset();
		}
		reply(ctx, Lang.pick("视觉预测：", "Visual prediction: ") + (cfg.enabled
						? Lang.pick("开", "on") : Lang.pick("关", "off")),
				cfg.enabled ? ChatFormatting.GREEN : ChatFormatting.RED);
		return 1;
	}

	private static int status(CommandContext<FabricClientCommandSource> ctx) {
		PfConfig cfg = PfConfig.get();
		int ping = Compensation.currentPing();
		int delay = Compensation.currentDelay();

		reply(ctx, Lang.pick(
				String.format("开关=%s  Sweep设定=%.0f  ping=%d → 减 %dms 后补 %dms  映射=%d 条",
						cfg.enabled ? "开" : "关", cfg.sweep, ping, cfg.pingFreeMs, delay, cfg.blockMap.size()),
				String.format("enabled=%s  sweep=%.0f  ping=%d -> %dms allowance, %dms compensated  mappings=%d",
						cfg.enabled ? "on" : "off", cfg.sweep, ping, cfg.pingFreeMs, delay, cfg.blockMap.size())),
				ChatFormatting.GRAY);

		StringBuilder calc = new StringBuilder(Lang.pick("计算值：", "Effective sweep: "));
		for (TreeKind kind : TreeKind.values()) {
			double t = kind.toughness(false);
			calc.append(String.format("%s %.0f  ", kind.id(),
					Compensation.effectiveSweep(cfg.sweep, t, delay)));
		}
		reply(ctx, calc.toString().trim(), ChatFormatting.DARK_GRAY);
		return 1;
	}

	private static int setSweep(CommandContext<FabricClientCommandSource> ctx) {
		double v = DoubleArgumentType.getDouble(ctx, "value");
		PfConfig cfg = PfConfig.get();
		cfg.sweep = v;
		cfg.save();

		int delay = Compensation.currentDelay();
		double helix = Compensation.effectiveSweep(v, TreeKind.HELIX.toughness(false), delay);
		reply(ctx, Lang.pick(
						String.format("Sweep 设定为 %.0f（补偿 %dms → Helix 计算值 %.0f）", v, delay, helix),
						String.format("Sweep set to %.0f (compensation %dms -> Helix effective %.0f)", v, delay, helix)),
				ChatFormatting.GREEN);
		return 1;
	}

	private static int showPing(CommandContext<FabricClientCommandSource> ctx) {
		PfConfig cfg = PfConfig.get();
		reply(ctx, Lang.pick(
						String.format("ping=%d，减去免额 %dms 后补 %dms（落档 %dms）",
								Compensation.currentPing(), cfg.pingFreeMs, Compensation.currentDelay(),
								Compensation.currentBin()),
						String.format("ping=%d, allowance %dms -> %dms compensated (bracket %dms)",
								Compensation.currentPing(), cfg.pingFreeMs, Compensation.currentDelay(),
								Compensation.currentBin())),
				ChatFormatting.AQUA);
		reply(ctx, Lang.pick("ping 越高，视觉挖得越慢；免额越大，动画越快。面板里改。",
						"Higher ping slows the visual mining; a bigger allowance makes it faster. Change it in the GUI."),
				ChatFormatting.DARK_GRAY);
		reply(ctx, Guide.CMD + Lang.pick(" ping <毫秒> 直接改固定值", " ping <ms> to set it directly"),
				ChatFormatting.DARK_GRAY);
		return 1;
	}

	private static int setPing(CommandContext<FabricClientCommandSource> ctx) {
		int ms = IntegerArgumentType.getInteger(ctx, "ms");
		PfConfig cfg = PfConfig.get();
		cfg.pingOverrideMs = ms;
		cfg.save();
		reply(ctx, Lang.pick(
						String.format("ping 固定为 %dms（减去免额后补 %dms，落档 %d）",
								ms, Compensation.effectiveDelay(ms), Compensation.binOf(ms)),
						String.format("ping set to %dms (%dms compensated after allowance, bracket %d)",
								ms, Compensation.effectiveDelay(ms), Compensation.binOf(ms))),
				ChatFormatting.GREEN);
		return 1;
	}

	private static void reply(CommandContext<FabricClientCommandSource> ctx, String msg, ChatFormatting color) {
		ctx.getSource().sendFeedback(Component.literal("[Pingless] " + msg).withStyle(color));
	}
}
