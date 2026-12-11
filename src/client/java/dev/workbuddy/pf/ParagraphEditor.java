package dev.workbuddy.pf;

import io.github.notenoughupdates.moulconfig.common.IMinecraft;
import io.github.notenoughupdates.moulconfig.common.IFontRenderer;
import io.github.notenoughupdates.moulconfig.common.RenderContext;
import io.github.notenoughupdates.moulconfig.common.text.StructuredText;
import io.github.notenoughupdates.moulconfig.gui.GuiOptionEditor;
import io.github.notenoughupdates.moulconfig.processor.ProcessedOption;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 替换默认的 InfoText 卡片：居中大标题 + 整幅宽度的换行正文。
 *
 * <p>MoulConfig 自带的 InfoText 只能塞一行：描述被挤到左边三分之一宽的格子里，
 * 塞不下就一路缩字号最后裁掉。这里直接自己排版：
 * 标题走 {@code drawStringCenteredScaledMaxWidth}（放不下才缩），
 * 正文按「面板宽度 − 左右内边距」换行，字号恒定，高度按行数算。
 */
public class ParagraphEditor extends GuiOptionEditor {
	private static final int PAD_X = 12;
	private static final int PAD_TOP = 8;
	private static final int GAP = 4;
	private static final int PAD_BOTTOM = 10;
	private static final int NAME_COLOR = 0xE0E0E0;
	private static final int DESC_COLOR = 0xC0C0C0;
	/** 还没渲染过时按这个宽度估行数，免得第一帧高度是 0。 */
	private static final int DEFAULT_WIDTH = 420;

	private int cachedWidth = -1;
	private String cachedText = "";
	private List<StructuredText> cachedLines = Collections.emptyList();

	public ParagraphEditor(ProcessedOption option) {
		super(option);
	}

	private static IFontRenderer font() {
		return IMinecraft.INSTANCE.getDefaultFontRenderer();
	}

	private static int lineHeight(IFontRenderer fr) {
		return fr.getHeight() + 2;
	}

	/** 正文按当前宽度换行，宽度和文字都没变就复用上一次的结果。 */
	private List<StructuredText> lines(int width) {
		StructuredText description = option.getDescription();
		String text = description.getText();
		if (width == cachedWidth && text.equals(cachedText)) {
			return cachedLines;
		}
		IFontRenderer fr = font();
		int wrap = Math.max(40, width - PAD_X * 2);
		List<StructuredText> out = new ArrayList<>();
		for (StructuredText line : fr.splitLines(description)) {
			out.addAll(fr.splitText(line, wrap));
		}
		cachedWidth = width;
		cachedText = text;
		cachedLines = out;
		return out;
	}

	@Override
	public int getHeight() {
		IFontRenderer fr = font();
		int titleH = fr.getHeight() + 1;
		List<StructuredText> body = lines(cachedWidth < 0 ? DEFAULT_WIDTH : cachedWidth);
		return PAD_TOP + titleH + GAP + body.size() * lineHeight(fr) + PAD_BOTTOM;
	}

	@Override
	public void render(RenderContext ctx, int x, int y, int width) {
		IFontRenderer fr = font();
		// 先算行，getHeight() 依赖的就是这份结果
		List<StructuredText> body = lines(width);
		int height = PAD_TOP + fr.getHeight() + 1 + GAP + body.size() * lineHeight(fr) + PAD_BOTTOM;

		ctx.drawDarkRect(x, y, width, height, true);
		ctx.drawStringCenteredScaledMaxWidth(
				option.getName(), fr, x + width / 2.0F, y + PAD_TOP, true,
				width - PAD_X * 2, NAME_COLOR);

		int textY = y + PAD_TOP + fr.getHeight() + 1 + GAP;
		for (StructuredText line : body) {
			ctx.drawString(fr, line, x + PAD_X, textY, DESC_COLOR, false);
			textY += lineHeight(fr);
		}
	}
}
