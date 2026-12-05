package main;
import java.util.List;
/** Immutable geometry in SVG units; origin at left edge of baseline. */
public record MathBox(double width, double height, double depth, double axis,
                      List<Child> children, List<Ink> ink) {
    public record Child(MathBox box, double x, double y) { } // y is baseline offset, down positive
    public record Ink(String svg) { } // local coordinates, baseline at y=0
    public MathBox { children = List.copyOf(children); ink = List.copyOf(ink); }
    /** Axis is the signed distance above the baseline, in SVG units. */
    public MathBox(double width, double height, double depth, List<Child> children, List<Ink> ink) {
        this(width, height, depth, 0, children, ink);
    }
    public static MathBox empty(double axis) { return new MathBox(0, 0, 0, axis, List.of(), List.of()); }
    public static MathBox empty() { return new MathBox(0, 0, 0, List.of(), List.of()); }
}
