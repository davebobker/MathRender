package main;

import java.util.ArrayList;
import java.util.List;

/** Shared table parsing and geometry. All dimensions are in MathBox/SVG units. */
public final class MathTable {
    public enum Align { LEFT, CENTER, RIGHT }
    private MathTable() { }

    public static MathBox layout(MathBox[][] cells, Align[] alignment,
                                 double[] columnGaps, double rowGap) {
        return layout(cells, alignment, columnGaps, rowGap, false);
    }

    public static MathBox layout(MathBox[][] cells, Align[] alignment,
                                 double[] columnGaps, double rowGap, boolean uniformRows) {
        int rows = cells.length, cols = alignment.length;
        if (columnGaps.length != Math.max(0, cols - 1) || rowGap < 0 || !Double.isFinite(rowGap))
            throw new IllegalArgumentException("Invalid table spacing");
        for (double gap : columnGaps)
            if (gap < 0 || !Double.isFinite(gap)) throw new IllegalArgumentException("Invalid column gap");
        if (rows == 0 || cols == 0) return MathBox.empty();
        double[] w = new double[cols], h = new double[rows], d = new double[rows];
        for (int i = 0; i < rows; i++) {
            if (cells[i].length != cols) throw new IllegalArgumentException("Nonrectangular table");
            for (int j = 0; j < cols; j++) {
                MathBox b = cells[i][j];
                w[j] = Math.max(w[j], b.width());
                h[i] = Math.max(h[i], b.height()-b.axis());
                d[i] = Math.max(d[i], b.depth()+b.axis());
            }
        }
        if (uniformRows) {
            double maxHeight = 0, maxDepth = 0;
            for (int i = 0; i < rows; i++) {
                maxHeight = Math.max(maxHeight, h[i]);
                maxDepth = Math.max(maxDepth, d[i]);
            }
            java.util.Arrays.fill(h, maxHeight);
            java.util.Arrays.fill(d, maxDepth);
        }
        double width = 0, total = 0;
        for (int j = 0; j < cols; j++) width += w[j] + (j == 0 ? 0 : columnGaps[j-1]);
        for (int i = 0; i < rows; i++) total += h[i] + d[i] + (i == 0 ? 0 : rowGap);
        // Centre the composite on its mathematical axis (initially at baseline zero).
        double height = total / 2, y = -height;
        var children = new ArrayList<MathBox.Child>();
        for (int i = 0; i < rows; i++) {
            y += h[i];
            double x = 0;
            for (int j = 0; j < cols; j++) {
                MathBox b = cells[i][j];
                double offset = switch (alignment[j]) {
                    case LEFT -> 0;
                    case CENTER -> (w[j] - b.width()) / 2;
                    case RIGHT -> w[j] - b.width();
                };
                children.add(new MathBox.Child(b, x + offset, y + b.axis()));
                x += w[j] + (j+1 < cols ? columnGaps[j] : 0);
            }
            y += d[i] + rowGap;
        }
        return new MathBox(width, height, total-height, 0, children, List.of());
    }
    static List<List<String>> split(String body) {
        var rows = new ArrayList<List<String>>();
        var row = new ArrayList<String>();
        var cell = new StringBuilder();
        int braces = 0, environments = 0;
        for (int i = 0; i < body.length();) {
            char c = body.charAt(i++);
            if (c == '%') {
                while (i < body.length() && body.charAt(i) != '\n') i++;
                if (i < body.length()) i++;
                continue;
            }
            if (c == '\\') {
                int start = i-1;
                if (i == body.length()) throw new IllegalArgumentException("Incomplete alignment command");
                char next = body.charAt(i++);
                if (Character.isLetter(next) || next == '@') {
                    while (i < body.length() && (Character.isLetter(body.charAt(i)) || body.charAt(i) == '@')) i++;
                }
                String token = body.substring(start, i);
                if (token.equals("\\begin")) environments++;
                if (token.equals("\\end") && --environments < 0) throw new IllegalArgumentException("Unexpected nested end");
                if (token.equals("\\\\") && braces == 0 && environments == 0) {
                    row.add(cell.toString()); cell.setLength(0);
                    rows.add(row); row = new ArrayList<>();
                    int k = i;
                    while (k < body.length() && Character.isWhitespace(body.charAt(k))) k++;
                    if (k < body.length() && (body.charAt(k) == '[' || body.charAt(k) == '*'))
                        throw new IllegalArgumentException("Optional alignment row spacing/star not supported");
                } else cell.append(token);
                continue;
            }
            if (c == '{') braces++;
            if (c == '}' && --braces < 0) throw new IllegalArgumentException("Unbalanced alignment group");
            if (c == '&' && braces == 0 && environments == 0) {
                row.add(cell.toString()); cell.setLength(0);
            } else cell.append(c);
        }
        if (braces != 0 || environments != 0) throw new IllegalArgumentException("Unclosed alignment group/environment");
        if (!row.isEmpty() || !cell.toString().isBlank()) {
            row.add(cell.toString()); rows.add(row);
        }
        return rows;
    }
}
