package main;

import java.util.Arrays;
import java.util.List;

public final class MathMatrix extends MathRenderer {
    private final MathRender owner;
    private final MathMisc delimiters;
    public MathMatrix(MathRender owner) {
        this.owner = owner;
        this.delimiters = new MathMisc(owner);
    }
    @Override public MathBox exec(String command, Object[] args, RenderStyle style) {
        String[] ends = switch (command) {
            case "\\matrix" -> new String[]{".", "."};
            case "\\pmatrix" -> new String[]{"(", ")"};
            case "\\bmatrix" -> new String[]{"[", "]"};
            case "\\Bmatrix" -> new String[]{"\\{", "\\}"};
            case "\\vmatrix" -> new String[]{"|", "|"};
            case "\\Vmatrix" -> new String[]{"\\Vert", "\\Vert"};
            case "\\cases" -> new String[]{"\\{", "."};
            default -> throw new IllegalArgumentException("Unknown matrix: " + command);
        };
        if (args.length != 1 || !(args[0] instanceof String body))
            throw new IllegalArgumentException("Matrix requires its raw body");
        var rows = MathTable.split(body);
        int cols = rows.stream().mapToInt(List::size).max().orElse(0);
        if (cols == 0) return MathBox.empty();
        boolean cases = command.equals("\\cases");
        RenderStyle cellStyle = new RenderStyle(style.fontSize(), style.ruleThickness(), style.gap(), false);
        MathBox[][] cells = new MathBox[rows.size()][cols];
        MathTable.Align[] alignment = new MathTable.Align[cols];
        Arrays.fill(alignment, cases ? MathTable.Align.LEFT : MathTable.Align.CENTER);
        double[] gaps = new double[cols-1];
        Arrays.fill(gaps, style.fontSize());
        for (int i=0; i<rows.size(); i++)
            for (int j=0; j<cols; j++)
                cells[i][j] = j < rows.get(i).size() ? owner.renderBox(rows.get(i).get(j), cellStyle) : MathBox.empty();
        MathBox table = MathTable.layout(cells, alignment, gaps, 2*style.gap(), true);
        double axis = owner.text().mathConstant("axisHeight", style, .25);
        double shift = table.axis() - axis;
        table = new MathBox(table.width(), Math.max(0, table.height()-shift), Math.max(0, table.depth()+shift), axis,
                List.of(new MathBox.Child(table,0,shift)), List.of());
        return command.equals("\\matrix") ? table : delimiters.enclose(table, ends[0], ends[1], style);
    }
}
