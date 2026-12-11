package main;
import java.util.List;
/**
 * Immutable geometry in SVG units; origin at the left edge of the baseline.
 * {@code width} is the logical advance. {@code inkMinX} and {@code inkMaxX}
 * are the horizontal ink extents in the same coordinates, and are NaN when
 * the box draws nothing. Ink may lie outside {@code [0, width]}.
 */
public record MathBox(double width, double height, double depth, double axis,
                      List<Child> children, List<Ink> ink,
                      double inkMinX, double inkMaxX,
                      int glyphId, String glyphFont) {
    public record Child(MathBox box, double x, double y) { } // y is baseline offset, down positive
    public record Ink(String svg) { } // local coordinates, baseline at y=0
    public MathBox {
        children = List.copyOf(children);
        ink = List.copyOf(ink);
    }
    /** Axis is the signed distance above the baseline, in SVG units. */
    public MathBox(double width, double height, double depth, List<Child> children, List<Ink> ink) {
        this(width, height, depth, 0, children, ink);
    }
    /** Ink extents are the union of the children's, each shifted by its x.
     *  A single glyph child placed at x = 0 keeps its identity. */
    public MathBox(double width, double height, double depth, double axis,
                   List<Child> children, List<Ink> ink) {
        this(width, height, depth, axis, children, ink, cover(children, Double.NaN, Double.NaN));
    }
    private MathBox(double width, double height, double depth, double axis,
                    List<Child> children, List<Ink> ink, double[] span) {
        this(width, height, depth, axis, children, ink, span[0], span[1],
                carriedGlyph(children, width), carriedFont(children, width));
    }
    public static MathBox empty(double axis) { return new MathBox(0, 0, 0, axis, List.of(), List.of()); }
    public static MathBox empty() { return new MathBox(0, 0, 0, List.of(), List.of()); }

    /** Child ink shifted by child x, unioned with an optional direct interval.
     *  A NaN endpoint contributes nothing. The result is NaN when nothing is drawn. */
    static double[] cover(List<Child> children, double directMin, double directMax) {
        double min = directMin, max = directMax;
        if (Double.isNaN(min) || Double.isNaN(max)) { min = Double.NaN; max = Double.NaN; }
        for (Child c : children) {
            double a = c.box().inkMinX(), b = c.box().inkMaxX();
            if (Double.isNaN(a) || Double.isNaN(b)) continue;
            double lo = c.x() + a, hi = c.x() + b;
            if (Double.isNaN(min)) { min = lo; max = hi; }
            else { min = Math.min(min, lo); max = Math.max(max, hi); }
        }
        return new double[] { min, max };
    }

    private static int carriedGlyph(List<Child> children, double width) {
        if (children.size() != 1) return -1;
        Child c = children.get(0);
        if (c.box().glyphId() < 0 || c.x() != 0) return -1;
        if (Math.abs(c.box().width() - width) > 1e-6) return -1;
        return c.box().glyphId();
    }

    private static String carriedFont(List<Child> children, double width) {
        return carriedGlyph(children, width) < 0 ? null : children.get(0).box().glyphFont();
    }
}
