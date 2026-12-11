package dev.workbuddy.pf;

import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** 首次进世界的提示，指向配置界面。中文环境输出简体中文，其余英文。 */
public final class Guide {
	private Guide() {
	}

	public static final String CMD = "/pinglessforaging";

	/** 首次进世界的简短提示。 */
	public static Component[] firstRunLines() {
		return new Component[]{
				line("———— Pingless Foraging ————", ChatFormatting.AQUA),
				line(Lang.pick("只差一步——打开配置页，填你面板上的 Sweep：", "One step left - open the config screen and set your Sweep:"),
						ChatFormatting.GRAY),
				line("  " + CMD, ChatFormatting.WHITE),
				line(Lang.pick("左边 Guide 是说明，Animation 是参数。", "Guide on the left, Animation is where the settings live."),
						ChatFormatting.DARK_GRAY),
		};
	}

	private static Component line(String text, ChatFormatting color) {
		return Component.literal(text).withStyle(color);
	}

	public static void showFirstRun(Player player) {
		for (Component line : firstRunLines()) {
			player.sendSystemMessage(line);
		}
	}
}
