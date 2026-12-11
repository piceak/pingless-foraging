package dev.workbuddy.pf;

/**
 * Ping 补偿。
 *
 * <p>问题：客户端按 {@code t = T / (1.1 × S)} 到了就当地挖完，但服务端的方块更新
 * 还要走一个往返延迟才到。ping 300 时视觉会比服务端早 300ms，
 * 表现就是「看着挖完了，其实没挖完」。
 *
 * <p>做法：把视觉挖掘时长拉长一个「减去免额后的 ping」，即
 * <pre>t_visual = t_true + max(0, ping - 免额)/1000</pre>
 * 反解出真正参与渲染的 Sweep（叫「计算值」）：
 * <pre>
 *   S_calc = S_set × T / (T + 1.1 × (延迟/1000) × S_set)
 * </pre>
 * 扣除值 = S_set - S_calc。
 *
 * <p>注意 T（toughness）消不掉：同样 sweep 1400、补偿 240ms 时 Helix 扣 996，
 * Mangrove 扣 1233，Fig 扣 1363。所以表按树种分开，不是一张。
 *
 * <p>免额（{@code pingFreeMs}）默认 60：这个量级客户端自己的预测压得住。
 * 数值越大 → 扣掉的补偿越少 → 计算值越大 → 挖掘动画越快。
 */
public final class Compensation {
	private Compensation() {
	}

	/** 表的一档宽度（毫秒）。 */
	public static final int PING_STEP = 30;
	/** 表最高一档（毫秒），超过按这一档处理。 */
	public static final int PING_MAX = 520;

	/** 当前 ping：配置里的固定值，默认 60。 */
	public static int currentPing() {
		return Math.max(0, PfConfig.get().pingOverrideMs);
	}

	/** 扣掉免额后、真正拿来补偿的延迟。 */
	public static int effectiveDelay(int ping) {
		return Math.max(0, ping - Math.max(0, PfConfig.get().pingFreeMs));
	}

	/** 当前生效的补偿延迟（已扣免额）。 */
	public static int currentDelay() {
		return effectiveDelay(currentPing());
	}

	/** ping 落到表格的哪一档：先扣免额，再每 30ms 一档向上取整，封顶 520。 */
	public static int binOf(int ping) {
		int eff = effectiveDelay(ping);
		if (eff <= 0) {
			return 0;
		}
		int bin = ((eff + PING_STEP - 1) / PING_STEP) * PING_STEP;
		return Math.min(PING_MAX, bin);
	}

	public static int currentBin() {
		return binOf(currentPing());
	}

	// ---------------------------------------------------------- 计算值

	/**
	 * 真正拿去算挖掘时间的 Sweep（计算值）。
	 *
	 * @param setSweep  玩家设定的 Sweep（面板上看到的真值）
	 * @param toughness 该方块的 Toughness
	 * @param delayMs   补偿延迟，**已经扣掉免额**（用 {@link #effectiveDelay(int)} 换算）
	 */
	public static double effectiveSweep(double setSweep, double toughness, int delayMs) {
		if (setSweep <= 0.0) {
			return 0.0;
		}
		if (toughness <= 0.0 || delayMs <= 0) {
			return setSweep;
		}
		double k = 1.1 * (delayMs / 1000.0);
		double denom = toughness + k * setSweep;
		if (denom <= 0.0) {
			return setSweep;
		}
		double calc = setSweep * toughness / denom;
		// 兜底：计算值必须是正数，也让扣除值永远小于设定值
		return Math.max(1.0, calc);
	}

	/** 扣除值 = 设定值 - 计算值，永远 ≥ 0 且 < 设定值。 */
	public static double deduction(double setSweep, double toughness, int delayMs) {
		double calc = effectiveSweep(setSweep, toughness, delayMs);
		return Math.max(0.0, setSweep - calc);
	}

	/** 用当前 ping 档拿计算值。 */
	public static double effectiveSweepNow(double setSweep, double toughness) {
		return effectiveSweep(setSweep, toughness, currentBin());
	}
}
