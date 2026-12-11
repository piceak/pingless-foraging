package dev.workbuddy.pf;

/**
 * Hypixel SkyBlock 伐木机制换算。
 *
 * 数据来源（不是我自己编的）：
 *   - https://hypixelskyblock.minecraft.wiki/w/Sweep
 *     页面引用了 Hypixel 工作人员的 Discord 发言（mrkeith），给出「破坏耗时」口径。
 *     页面正文给出「一次砍几块」的官方伪代码。
 *   - https://hypixelskyblock.minecraft.wiki/w/Toughness
 *     Fig 树枝 5 / 树干 10；Mangrove 树枝 25 / 树干与根 50；Helix 150（红/米黄都一样）。
 *
 * 2026-08-24 Hypixel 改过一次公式：Galatea 的额外原木上限从 35 降到 20。
 */
public final class SweepMath {
	private SweepMath() {
	}

	/** Galatea 树上单次挥击最多「额外」砍 20 块（不含直接命中的那块）。 */
	public static final int MAX_EXTRA_GALATEA = 20;
	/** Toughness <= 1 的普通树（Forest / The Park）上限 35 块额外，总共 36。 */
	public static final int MAX_EXTRA_BASIC = 35;

	/**
	 * 破坏耗时，单位秒。
	 *
	 * <pre>
	 *   modifiedSweep = 1.1 * sweep
	 *   seconds       = 1 / (modifiedSweep / toughness) = toughness / (1.1 * sweep)
	 * </pre>
	 *
	 * @return 秒；sweep 或 toughness 非法时返回正无穷
	 */
	public static double breakSeconds(double sweep, double toughness) {
		if (sweep <= 0.0 || toughness <= 0.0) {
			return Double.POSITIVE_INFINITY;
		}
		return toughness / (1.1 * sweep);
	}

	/**
	 * 一次挥击额外砍掉的原木数，不含直接命中的那一块。
	 *
	 * <pre>
	 *   if (toughness &lt;= 1) return min(35, (int) sweep);
	 *   x      = (sweep + sqrt(sweep) - toughness) / pow(toughness, 0.511);
	 *   blocks = 4 * log10(1 + pow(x, 1.9));
	 *   return min(cap, blocks);
	 * </pre>
	 */
	public static int extraLogs(double sweep, double toughness) {
		if (sweep <= 0.0) {
			return 0;
		}
		if (toughness <= 1.0) {
			return Math.min(MAX_EXTRA_BASIC, (int) Math.floor(sweep));
		}
		double x = (sweep + Math.sqrt(sweep) - toughness) / Math.pow(toughness, 0.511);
		if (x <= 0.0) {
			return 0;
		}
		double blocks = 4.0 * Math.log10(1.0 + Math.pow(x, 1.9));
		return (int) Math.min(MAX_EXTRA_GALATEA, Math.floor(blocks));
	}

	/** 一次挥击总共掉几块（含直接命中那块）。 */
	public static int totalLogs(double sweep, double toughness) {
		return 1 + extraLogs(sweep, toughness);
	}
}
