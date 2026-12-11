package dev.workbuddy.pf;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.LanguageManager;

import java.util.Locale;

/**
 * 语言选择：中文（中国大陆、香港、澳门、台湾等所有中文语言）→ 简体中文，其余 → 英文（en_us）。
 *
 * <p>Minecraft 自己的 lang 兜底是"找不到就回 en_us"，zh_tw / zh_hk 会因为缺文件掉回英文。
 * 这里直接按语言码前缀判断，中文地区一律用简体中文文案。
 * 每次取文本时现查一次，玩家在选项里换语言后不用重启。
 */
public final class Lang {
	private Lang() {
	}

	/** 当前语言码，例如 zh_cn / zh_tw / en_us；拿不到时按 en_us。 */
	public static String code() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			LanguageManager manager = mc.getLanguageManager();
			if (manager != null) {
				String selected = manager.getSelected();
				if (selected != null && !selected.isBlank()) {
					return selected.toLowerCase(Locale.ROOT);
				}
			}
		}
		return "en_us";
	}

	/** 是否中文环境：zh、zh_cn、zh_tw、zh_hk、zh_mo 都算。 */
	public static boolean zh() {
		return code().startsWith("zh");
	}

	/** 二选一：中文环境给 zh，其余给 en。 */
	public static String pick(String zh, String en) {
		return zh() ? zh : en;
	}
}
