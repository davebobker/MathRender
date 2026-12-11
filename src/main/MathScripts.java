package main;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Attaches TeX-style superscripts and subscripts to a mathematical atom. */
public final class MathScripts extends MathRenderer {
    public MathScripts() { }
    public MathBox exec(String command, Object[]args, RenderStyle style) {
    	return null;
    }
    public static MathBox layout(MathBox base, MathBox sup,
                                 MathBox sub, RenderStyle style, MathRender render, boolean integral) {
        MathText text = render.text();
        // A single ordinary glyph uses the script-shift constants. A subformula,
        // or an extended shape, is positioned from its ink box.
        boolean boxRule = base.glyphId() < 0 || extended(text, base);
        double up = boxRule ? base.height() - text.mathConstant("superscriptBaselineDropMax", style, .375) : 0;
        double down = boxRule ? base.depth() + text.mathConstant("subscriptBaselineDropMin", style, .05) : 0;
        if (sup != null) {
            double shift = text.mathConstant(style.cramped() ? "superscriptShiftUpCramped" : "superscriptShiftUp",
                    style, style.cramped() ? .275 : .4);
            up = Math.max(up, shift);
            up = Math.max(up, sup.depth() + text.mathConstant("superscriptBottomMin", style, .125));
        }
        if (sub != null) {
            down = Math.max(down, text.mathConstant("subscriptShiftDown", style, .25));
            down = Math.max(down, sub.height() - text.mathConstant("subscriptTopMax", style, .4));
        }
        if (sup != null && sub != null) {
            double gapMin = text.mathConstant("subSuperscriptGapMin", style, .264);
            double bottomMax = text.mathConstant("superscriptBottomMaxWithSubscript", style, .4);
            double supBottom = up - sup.depth();
            double subTop = sub.height() - down;
            double gap = supBottom - subTop;
            if (gap < gapMin) {
                double need = gapMin - gap;
                double raise = Math.max(0, Math.min(need, bottomMax - supBottom));
                up += raise;
                down += need - raise;
            }
        }

        double em = style.fontSize();
        double scriptX = base.width();
        // The superscript clears the italic overhang. The subscript stays on the advance.
        double italic = base.glyphId() < 0 ? 0 : italicCorrection(text, base);
        double sx = scriptX + italic;
        double bx = scriptX;
        if (sup != null) sx += scriptKern(text, base, sup, "topRight", "bottomLeft",
                up - sup.depth(), -sup.depth(), base.height(), base.height() - up);
        if (sub != null) bx += scriptKern(text, base, sub, "bottomRight", "topLeft",
                sub.height() - down, sub.height(), -base.depth(), down - base.depth());
        sx += em * render.parameter("superscriptX",0);
        double sy = -up + em * render.parameter("superscriptY",0);
        bx += em * render.parameter("subscriptX",0);
        double by = down + em * render.parameter("subscriptY",0);
        if (integral) {
            String prefix = style.displayStyle() ? "integralDisplay" : "integralText";
            sx += em * render.parameter(prefix + "UpperLimitX",0);
            sy += em * render.parameter(prefix + "UpperLimitY",0);
            bx += em * render.parameter(prefix + "LowerLimitX",0);
            by += em * render.parameter(prefix + "LowerLimitY",0);
        }
        double left = Math.min(0, Math.min(sup == null ? 0 : sx, sub == null ? 0 : bx));
        List<MathBox.Child> children = new ArrayList<>();
        children.add(new MathBox.Child(base, -left, 0));
        double width = base.width();
        double height = base.height();
        double depth = base.depth();
        if (sup != null) {
            children.add(new MathBox.Child(sup, sx-left, sy));
            width = Math.max(width, sx + sup.width());
            height = Math.max(height, sup.height() - sy);
            depth = Math.max(depth, sup.depth() + sy);
        }
        if (sub != null) {
            children.add(new MathBox.Child(sub, bx-left, by));
            width = Math.max(width, bx + sub.width());
            height = Math.max(height, sub.height() - by);
            depth = Math.max(depth, by + sub.depth());
        }
        return new MathBox(width-left, height, depth, base.axis(), children, List.of());
    }

    /** OpenType superscript or subscript kern: the minimum of the two corner sums. Heights are SVG units, y up. */
    private static double scriptKern(MathText text, MathBox base, MathBox script,
                                     String baseCorner, String scriptCorner,
                                     double baseHeightA, double scriptHeightA,
                                     double baseHeightB, double scriptHeightB) {
        double baseScale = glyphScale(text, base);
        double scriptScale = glyphScale(text, script);
        if (baseScale <= 0 || scriptScale <= 0) return 0;
        double first = kern(text, base, baseCorner, baseHeightA / baseScale) * baseScale
                + kern(text, script, scriptCorner, scriptHeightA / scriptScale) * scriptScale;
        double second = kern(text, base, baseCorner, baseHeightB / baseScale) * baseScale
                + kern(text, script, scriptCorner, scriptHeightB / scriptScale) * scriptScale;
        return Math.min(first, second);
    }

    private static double italicCorrection(MathText text, MathBox box) {
        double scale = glyphScale(text, box);
        Map glyph = glyph(text, box);
        Object value = glyph == null ? null : glyph.get("italicCorrection");
        return scale > 0 && value instanceof Number n ? n.doubleValue() * scale : 0;
    }

    private static boolean extended(MathText text, MathBox box) {
        if (box.glyphId() < 0 || box.glyphFont() == null) return false;
        Object shapes = text.fontData(box.glyphFont()).get("extendedShapes");
        if (!(shapes instanceof List<?> ids)) return false;
        for (Object id : ids)
            if (id instanceof Number n && n.intValue() == box.glyphId()) return true;
        return false;
    }

    private static double glyphScale(MathText text, MathBox box) {
        Map glyph = glyph(text, box);
        if (glyph == null) return 0;
        double advance = ((Number) glyph.get("advance")).doubleValue();
        if (advance > 0 && box.width() > 0) return box.width() / advance;
        double upem = ((Number) text.fontData(box.glyphFont()).get("unitsPerEm")).doubleValue();
        return upem > 0 ? 1 / upem : 0;
    }

    private static double kern(MathText text, MathBox box, String corner, double height) {
        Map glyph = glyph(text, box);
        if (glyph == null || !(glyph.get("mathKern") instanceof Map<?, ?> kerns)) return 0;
        if (!(kerns.get(corner) instanceof Map<?, ?> table)) return 0;
        List<?> heights = table.get("heights") instanceof List<?> h ? h : List.of();
        List<?> values = table.get("kerns") instanceof List<?> k ? k : List.of();
        if (values.isEmpty()) return 0;
        if (heights.isEmpty() || height < ((Number) heights.get(0)).doubleValue())
            return ((Number) values.get(0)).doubleValue();
        for (int i = 1; i < heights.size(); i++)
            if (height < ((Number) heights.get(i)).doubleValue())
                return ((Number) values.get(Math.min(i, values.size() - 1))).doubleValue();
        return ((Number) values.get(values.size() - 1)).doubleValue();
    }

    private static Map glyph(MathText text, MathBox box) {
        if (box.glyphId() < 0 || box.glyphFont() == null) return null;
        Object glyphs = text.fontData(box.glyphFont()).get("glyphs");
        if (!(glyphs instanceof Map<?, ?> map)) return null;
        Object glyph = map.get(Integer.toString(box.glyphId()));
        return glyph instanceof Map<?, ?> g ? g : null;
    }

    public static RenderStyle glyphStyle(int cp, RenderStyle style, double scale) {

        if (!Character.isDigit(cp))
            return style;

        return new RenderStyle(
            style.fontSize() * scale,
            style.ruleThickness(),
            style.gap(),
            style.displayStyle(),
            style.cramped());
    }
    public static MathBox limits(MathBox base, MathBox sup, MathBox sub,
                                 RenderStyle style, MathText text) {
        double width = Math.max(base.width(), Math.max(sup == null ? 0 : sup.width(), sub == null ? 0 : sub.width()));
        double height = base.height(), depth = base.depth();
        List<MathBox.Child> children = new ArrayList<>();
        children.add(new MathBox.Child(base,(width-base.width())/2,0));
        if (sup != null) {
            double rise = Math.max(text.mathConstant("upperLimitBaselineRiseMin",style,.3),
                    base.height()+sup.depth()+text.mathConstant("upperLimitGapMin",style,.15)*text.parameter("upperLimitGapScale",1));
            children.add(new MathBox.Child(sup,(width-sup.width())/2,-rise));
            height = Math.max(height,rise+sup.height());
        }
        if (sub != null) {
            double drop = Math.max(text.mathConstant("lowerLimitBaselineDropMin",style,.6),
                    base.depth()+sub.height()+text.mathConstant("lowerLimitGapMin",style,.15)*text.parameter("lowerLimitGapScale",1));
            children.add(new MathBox.Child(sub,(width-sub.width())/2,drop));
            depth = Math.max(depth,drop+sub.depth());
        }
        return new MathBox(width,height,depth,base.axis(),children,List.of());
    }
}
