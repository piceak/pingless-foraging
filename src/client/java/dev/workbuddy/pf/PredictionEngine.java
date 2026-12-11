package dev.workbuddy.pf;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 预测「这一下左键会砍掉哪几块、什么时候砍完」。
 *
 * <p><b>只认同一种方块 ID。</b> Hypixel 的 Sweep 只在同一棵树、同一种方块之间传播：
 * 你砍白色 Helix（{@code stripped_birch_wood}）时，旁边的红色 Helix
 * （{@code stripped_mangrove_wood}）一块都不会被带走。所以 BFS 必须按方块 ID 走，
 * 不能按「树种」走——按树种会把不同颜色的树连成一片，凭空多砍一轮，
 * 表现就是白木头裂完、红木头跟着裂。
 *
 * <p>时间轴：{@code 时长 = toughness / (1.1 × 计算值)}，
 * 计算值是设定值扣掉 ping 补偿后的结果，见 {@link Compensation}。
 *
 * <p>两条硬规矩，避免裂纹乱冒：
 * <ol>
 *   <li><b>惰性登记</b>：到点了才往 {@link BreakingTracker} 里登记，不提前进表；</li>
 *   <li><b>到期必清</b>：超时、重开、断线时把没结算的进度撤掉，不留残影。</li>
 * </ol>
 */
public final class PredictionEngine {
	private PredictionEngine() {
	}

	/** 一轮预测：一批同种方块，从开始到进度条走完。 */
	private static final class Batch {
		final List<BlockPos> positions;
		final String blockId;
		final long durationMs;
		long startMs;
		long endMs;
		boolean registered;
		boolean applied;

		Batch(List<BlockPos> positions, String blockId, long durationMs) {
			this.positions = positions;
			this.blockId = blockId;
			this.durationMs = durationMs;
		}
	}

	private static final class Prediction {
		final BlockPos origin;
		final Batch batch;
		final long expireAtMs;

		Prediction(BlockPos origin, Batch batch, long expireAtMs) {
			this.origin = origin;
			this.batch = batch;
			this.expireAtMs = expireAtMs;
		}
	}

	private static Prediction current;

	/** 由 MultiPlayerGameMode#startDestroyBlock 调用。 */
	public static void onStart(BlockPos pos) {
		Minecraft mc = Minecraft.getInstance();
		PfConfig cfg = PfConfig.get();

		if (pos == null || !cfg.enabled || mc.level == null) {
			return;
		}

		BlockState state = mc.level.getBlockState(pos);
		String id = BlockIds.of(state);
		TreeKind kind = cfg.kindOf(id);
		if (kind == null) {
			return;
		}

		double toughness = kind.toughness(cfg.isBranch(id));
		// 时间用「计算值」（设定值扣掉 ping 补偿），块数用「设定值」——不然会少砍
		double calcSweep = Compensation.effectiveSweepNow(cfg.sweep, toughness);
		double seconds = SweepMath.breakSeconds(calcSweep, toughness);
		if (!Double.isFinite(seconds)) {
			debug(cfg, "命中 " + id + "，但 Sweep=" + cfg.sweep + " 无效，跳过");
			return;
		}

		int total = Math.min(cfg.maxHideBlocks, SweepMath.totalLogs(cfg.sweep, toughness));
		List<BlockPos> targets = collect(mc, pos, id, total);

		long now = System.currentTimeMillis();

		// 旧的预测还挂着的进度条先撤掉，避免同一棵树叠两层
		clearCurrentBreaking();

		double ms = seconds * 1000.0 + cfg.latencyOffsetMs;
		ms = Math.max(cfg.minPredictMs, Math.min(cfg.maxPredictMs, ms));

		Batch batch = new Batch(targets, id, (long) ms);
		batch.startMs = now;
		batch.endMs = now + batch.durationMs;

		long expireAt = batch.endMs + Math.max(1000L, (long) (batch.durationMs * cfg.timeoutMultiplier));
		current = new Prediction(pos, batch, expireAt);

		if (cfg.debug) {
			debug(cfg, String.format("命中 %s ×%d  ping=%d(补%dms) 设定%.0f→计算%.0f 时长%.0fms",
					id, targets.size(), Compensation.currentPing(), Compensation.currentDelay(),
					cfg.sweep, calcSweep, ms));
		}
	}

	/** 由 MultiPlayerGameMode#continueDestroyBlock 调用；按住左键每 tick 都会来。 */
	public static void onContinue(BlockPos pos) {
		if (current == null || pos == null || !current.origin.equals(pos)) {
			onStart(pos);
		}
	}

	/** 由 MultiPlayerGameMode#stopDestroyBlock 调用。 */
	public static void onStop() {
		// 松手不代表服务端取消（Hypixel 的砍树是一次点击结算），所以不主动撤预测。
	}

	/** 每 tick 调用。 */
	public static void tick() {
		Prediction p = current;
		if (p == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			abandon();
			return;
		}

		long now = System.currentTimeMillis();
		Batch batch = p.batch;

		if (batch.applied) {
			// 播完了，留到超时再回收，避免 onContinue 每 tick 重新触发
			if (now >= p.expireAtMs) {
				current = null;
			}
			return;
		}

		// 惰性登记：到点才让渲染层开始画
		if (!batch.registered) {
			if (now < batch.startMs) {
				return;
			}
			register(mc, batch, now);
		}

		if (now < batch.endMs) {
			return;
		}

		finish(batch);
		batch.applied = true;
	}

	public static void reset() {
		clearCurrentBreaking();
		current = null;
		BreakingTracker.clear();
	}

	/** 把这一批的进度登记进渲染层。 */
	private static void register(Minecraft mc, Batch batch, long now) {
		batch.startMs = now;
		batch.endMs = now + batch.durationMs;
		for (BlockPos pos : batch.positions) {
			BreakingTracker.start(pos, mc.level.getBlockState(pos), batch.startMs, batch.durationMs);
		}
		batch.registered = true;
	}

	/** 进度条走完：把这一批从渲染层撤掉。方块本身不动，等服务器自己消失。 */
	private static void finish(Batch batch) {
		for (BlockPos target : batch.positions) {
			BreakingTracker.stop(target);
		}
	}

	/** 放弃整个预测：把没结算的进度从渲染层撤掉，别留残影。 */
	private static void abandon() {
		clearCurrentBreaking();
		current = null;
		BreakingTracker.clear();
	}

	private static void clearCurrentBreaking() {
		Prediction p = current;
		if (p == null) {
			return;
		}
		for (BlockPos pos : p.batch.positions) {
			BreakingTracker.stop(pos);
		}
		p.batch.registered = false;
	}

	/**
	 * 从命中点向外找**同一方块 ID** 的木头（4 邻域 + 对角，BFS 按距离扩散）。
	 *
	 * <p>这里必须按 ID 而不是按树种：白 Helix 和红 Helix 在配置里都是 HELIX，
	 * 但游戏里 Sweep 不会从白色传到红色，按树种找就会多砍一轮。
	 */
	private static List<BlockPos> collect(Minecraft mc, BlockPos origin, String blockId, int want) {
		PfConfig cfg = PfConfig.get();
		List<BlockPos> out = new ArrayList<>(want);
		Set<Long> seen = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();

		seen.add(origin.asLong());
		queue.add(origin);
		out.add(origin);

		int radius = Math.max(1, cfg.searchRadius);
		int r2 = radius * radius;

		while (!queue.isEmpty() && out.size() < want) {
			BlockPos p = queue.pollFirst();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (dx == 0 && dy == 0 && dz == 0) {
							continue;
						}
						BlockPos n = p.offset(dx, dy, dz);
						if (n.distSqr(origin) > r2) {
							continue;
						}
						if (!seen.add(n.asLong())) {
							continue;
						}
						BlockState s = mc.level.getBlockState(n);
						if (!blockId.equals(BlockIds.of(s))) {
							continue;
						}
						queue.addLast(n);
						out.add(n);
						if (out.size() >= want) {
							return out;
						}
					}
				}
			}
		}
		return out;
	}

	private static void debug(PfConfig cfg, String msg) {
		if (cfg.debug) {
			PinglessForaging.LOGGER.info("[pingless-foraging] {}", msg);
		}
	}
}
