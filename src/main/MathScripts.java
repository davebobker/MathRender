package main;

import java.util.ArrayList;
import java.util.List;

/** Attaches TeX-style superscripts and subscripts to a mathematical atom. */
public final class MathScripts extends MathRenderer {
    public MathScripts() { }
    public MathBox exec(String command, Object[]args, RenderStyle style) {
    	return null;
    }
    public static MathBox layout(MathBox base, MathBox sup,
                                 MathBox sub, RenderStyle style, MathRender render, boolean integral) {
        double em = style.fontSize();
        double scriptX = base.width();
        double up = Math.max(em * .40, base.height() * .75);
        


        if (sup != null)
            up += sup.depth()*0.5;
        
        
        
        
        double down = Math.max(em * .20, base.depth() + em * .12);

        if (sup != null && sub != null) {
            double gap = (down - sub.height()) - (-up + sup.depth());
            double minimum = em * .18;
            if (gap < minimum) {
                double correction = (minimum - gap) / 2;
                up += correction;
                down += correction;
            }
        }

        double sx = scriptX + em * render.parameter("superscriptX",0);
        double sy = -up + em * render.parameter("superscriptY",0);
        double bx = scriptX + em * render.parameter("subscriptX",0);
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
    
    
    public static RenderStyle glyphStyle(int cp, RenderStyle style, double scale) {

        if (!Character.isDigit(cp))
            return style;

        return new RenderStyle(
            style.fontSize() * scale,
            style.ruleThickness(),
            style.gap(),
            style.displayStyle());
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
