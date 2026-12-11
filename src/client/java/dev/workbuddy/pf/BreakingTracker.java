package dev.workbuddy.pf;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.level.BlockBreakingRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 挖掘进度显示。
 *
 * <p>26.2 的方块裂纹统一走 {@code LevelRenderState.blockBreakingRenderStates}：
 * 每条记录会被 {@code LevelRenderer.submitBlockDestroyAnimation} 拿出来，
 * 用方块模型 + destroy_stage 纹理画上去。我们只要每帧往这个 list 里塞自己的条目，
 * 就得到和原版一模一样的挖掘动画，不需要自己写 shader 或画 quad。
 *
 * <p>进度 0-9 对应 10 帧裂纹纹理，按「开始时间 → 预计结束时间」线性推进。
 */
public final class BreakingTracker {
	private record Entry(BlockState state, long startMs, long endMs) {
	}

	private static final Map<Long, Entry> ACTIVE = new ConcurrentHashMap<>();

	private BreakingTracker() {
	}

	public static void start(BlockPos pos, BlockState state, long nowMs, long durationMs) {
		long d = Math.max(1L, durationMs);
		ACTIVE.put(pos.asLong(), new Entry(state, nowMs, nowMs + d));
	}

	public static void stop(BlockPos pos) {
		ACTIVE.remove(pos.asLong());
	}

	public static void clear() {
		ACTIVE.clear();
	}

	public static int size() {
		return ACTIVE.size();
	}

	private static int progressOf(Entry entry, long now) {
		if (now >= entry.endMs) {
			return 9;
		}
		double t = (now - entry.startMs) / (double) (entry.endMs - entry.startMs);
		return (int) Math.max(0L, Math.min(9L, Math.floor(t * 10.0)));
	}

	/**
	 * 每帧在 extract 阶段调用，把自己维护的进度塞进渲染状态。
	 * 顺手清理「服务器已经把方块拆了 / 换成别的了」的条目，避免空气上飘裂纹。
	 */
	public static void fill(LevelRenderState state) {
		if (ACTIVE.isEmpty()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) {
			ACTIVE.clear();
			return;
		}

		long now = System.currentTimeMillis();
		for (Map.Entry<Long, Entry> e : ACTIVE.entrySet()) {
			Entry entry = e.getValue();
			if (now < entry.startMs) {
				// 还没轮到这一批，先别画裂纹
				continue;
			}
			BlockPos pos = BlockPos.of(e.getKey());
			if (mc.level.getBlockState(pos).getBlock() != entry.state.getBlock()) {
				ACTIVE.remove(e.getKey());
				continue;
			}
			state.blockBreakingRenderStates.add(
					new BlockBreakingRenderState(pos, entry.state, progressOf(entry, now)));
		}
	}

	/** 把已经到时间但还没转成隐藏的条目报给调用方（由 PredictionEngine 统一处理）。 */
	public static boolean isFinished(BlockPos pos, long now) {
		Entry e = ACTIVE.get(pos.asLong());
		return e != null && now >= e.endMs;
	}
}
