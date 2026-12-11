package dev.workbuddy.pf;

/**
 * 三种树的属性。Toughness 来自 wiki：
 * Fig 树枝 5 / 树干 10；Mangrove 树枝 25 / 树干与根 50；Helix 150。
 */
public enum TreeKind {
	FIG("fig", 10.0, 5.0),
	MANGROVE("mangrove", 50.0, 25.0),
	HELIX("helix", 150.0, 150.0);

	private final String id;
	private final double trunkToughness;
	private final double branchToughness;

	TreeKind(String id, double trunkToughness, double branchToughness) {
		this.id = id;
		this.trunkToughness = trunkToughness;
		this.branchToughness = branchToughness;
	}

	public String id() {
		return id;
	}

	public double toughness(boolean branch) {
		return branch ? branchToughness : trunkToughness;
	}

	public static TreeKind byId(String s) {
		for (TreeKind k : values()) {
			if (k.id.equalsIgnoreCase(s)) {
				return k;
			}
		}
		return null;
	}
}
