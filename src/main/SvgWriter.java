package main;
import java.util.Locale;
/** SVG serialization knows only MathBox geometry, never LaTeX. */
public final class SvgWriter {
    private SvgWriter() { }
    private static String n(double d) { return String.format(Locale.ROOT, "%.3f", d); }
    public static String write(MathBox box) {
        StringBuilder out = new StringBuilder();
        double w = Math.max(1, box.width()), h = Math.max(1, box.height()+box.depth());
       
        out.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
        .append(n(w)).append(' ').append(n(h))
        .append("\" width=\"").append(n(w))
        .append("\" height=\"").append(n(h))
        .append("\" style=\"vertical-align:")
        .append(n(box.height() - h))
        .append("px;\">");
        
        
        out.append("<g transform=\"translate(0 ").append(n(box.height())).append(")\">");
        append(out, box); out.append("</g></svg>"); return out.toString();
    }
    private static void append(StringBuilder out, MathBox box) {
        for (var ink : box.ink()) out.append(ink.svg());
        for (var c : box.children()) {
            out.append("<g transform=\"translate(").append(n(c.x())).append(' ').append(n(c.y())).append(")\">");
            append(out, c.box()); out.append("</g>");
        }
    }
}
