package main;
import java.util.Locale;
/** SVG serialization knows only MathBox geometry, never LaTeX. */
public final class SvgWriter {
    private SvgWriter() { }
    private static final double REFERENCE_FONT_SIZE = 18.0;
    private static String em(double d) { return String.format(Locale.ROOT, "%.6fem", d / REFERENCE_FONT_SIZE); }
    private static String n(double d) { return String.format(Locale.ROOT, "%.3f", d); }
    public static String write(MathBox box) { return write(box, false); }
    public static String write(MathBox box, boolean debug) {
        StringBuilder out = new StringBuilder();
        double pad = 0.5; // protect boundary ink from viewport rounding
        // Logical width places the next atom. The viewport also covers ink
        // that hangs outside that width, on either side.
        double left = 0, right = box.width();
        if (!Double.isNaN(box.inkMinX())) left = Math.min(left, box.inkMinX());
        if (!Double.isNaN(box.inkMaxX())) right = Math.max(right, box.inkMaxX());
        double w = Math.max(1, right - left + 2*pad), h = Math.max(1, box.height()+box.depth()+2*pad);
       
        out.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
        .append(n(w)).append(' ').append(n(h))
        .append("\" width=\"").append(em(w))
        .append("\" height=\"").append(em(h))
        .append("\" style=\"vertical-align:")
        .append(em(box.height() + pad - h))
        .append(";\">");
        
        
        out.append("<g transform=\"translate(").append(n(pad - left)).append(' ').append(n(box.height()+pad)).append(")\">");
        append(out, box);
        if (debug) {
            out.append("<g pointer-events=\"none\" fill=\"none\">");
            debug(out, box);
            out.append("</g>");
        }
        out.append("</g></svg>"); return out.toString();
    }
    private static void append(StringBuilder out, MathBox box) {
        for (var ink : box.ink()) out.append(ink.svg());
        for (var c : box.children()) {
            out.append("<g transform=\"translate(").append(n(c.x())).append(' ').append(n(c.y())).append(")\">");
            append(out, c.box()); out.append("</g>");
        }
    }
    private static void debug(StringBuilder out, MathBox box) {
        if (box.width() > 0) {
            out.append("<rect class=\"mathbox-outline\" x=\"0\" y=\"").append(n(-box.height()))
               .append("\" width=\"").append(n(box.width())).append("\" height=\"")
               .append(n(box.height()+box.depth()))
               .append("\" stroke=\"#2563eb\" stroke-width=\"0.35\" stroke-opacity=\"0.65\"/>");
            out.append("<line class=\"mathbox-axis\" x1=\"0\" x2=\"").append(n(box.width()))
               .append("\" y1=\"").append(n(-box.axis())).append("\" y2=\"").append(n(-box.axis()))
               .append("\" stroke=\"#dc2626\" stroke-width=\"0.45\" stroke-dasharray=\"2 1\"/>");
        }
        for (var c : box.children()) {
            out.append("<g transform=\"translate(").append(n(c.x())).append(' ').append(n(c.y())).append(")\">");
            debug(out, c.box());
            out.append("</g>");
        }
    }
}
