package main;

import java.util.List;

/** Interprets the body of align/align*. Document numbering belongs to the caller. */
public final class MathAlign extends MathRenderer {
    private final MathRender owner;
    public MathAlign(MathRender owner) { this.owner = owner; }

    @Override public MathBox exec(String command, Object[] args, RenderStyle style) {
        if (!command.equals("\\align") && !command.equals("\\align*"))
            throw new IllegalArgumentException("Unsupported alignment: " + command);
        if (args.length != 1 || !(args[0] instanceof String body))
            throw new IllegalArgumentException("Alignment requires its raw body");
        var rows = MathTable.split(body);
        int cols = rows.stream().mapToInt(List::size).max().orElse(0);
        if (cols == 0) return MathBox.empty();
        MathBox[][] cells = new MathBox[rows.size()][cols];
        MathTable.Align[] alignment = new MathTable.Align[cols];
        double[] gaps = new double[cols-1];
        RenderStyle display = new RenderStyle(style.fontSize(), style.ruleThickness(), style.gap(), true);
        for (int j = 0; j < cols; j++) {
            alignment[j] = j % 2 == 0 ? MathTable.Align.RIGHT : MathTable.Align.LEFT;
            if (j > 0) gaps[j-1] = j % 2 == 0 ? 2 * style.fontSize() : 0;
        }
        for (int i = 0; i < rows.size(); i++) {
            for (int j = 0; j < cols; j++) {
                String cell = j < rows.get(i).size() ? rows.get(i).get(j) : "";
                // Empty ORD atom preserves relation/binary spacing at the alignment point.
                cells[i][j] = cell.isBlank() ? MathBox.empty() :
                    owner.renderBox((j % 2 == 1 ? "{}" : "") + cell, display);
            }
        }
        return MathTable.layout(cells, alignment, gaps, 2 * style.gap());
    }

}
