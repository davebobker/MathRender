package main;

import java.util.*;

public class MathMisc extends MathRenderer {
    private final MathRender render;
    public MathMisc(MathRender render) { this.render = render; }

    public MathBox exec(String command, Object[] args, RenderStyle style) {
        if (command.equals("\\overline")) {
            MathBox body = render.renderBox((String)args[0], style);
            MathText text = render.text();
            double rule = text.mathConstant("overbarRuleThickness", style, .055);
            double gap = text.mathConstant("overbarVerticalGap", style, .15);
            double extra = text.mathConstant("overbarExtraAscender", style, .055);
            double y = -body.height() - gap - rule / 2;
            String ink = String.format(Locale.ROOT,
                    "<path d=\"M%.3f %.3fH%.3f\" stroke=\"currentColor\" stroke-width=\"%.3f\"/>",
                    0.0, y, body.width(), rule);
            return new MathBox(body.width(), body.height()+gap+rule+extra, body.depth(), body.axis(),
                    List.of(new MathBox.Child(body,0,0)), List.of(new MathBox.Ink(ink)));
        }
        if (!command.equals("\\left"))
            throw new UnsupportedOperationException("MathMisc not implemented: " + command);
        MathBox body = render.renderBox((String)args[1], style);
        return enclose(body, (String)args[0], (String)args[2], style);
    }

    MathBox enclose(MathBox body, String leftToken, String rightToken, RenderStyle style) {
        MathText text = render.text();
        double axis = body.axis();
        double radius = Math.max(body.height()-axis, body.depth()+axis);
        double target = 2 * (Math.max(0, radius) + style.fontSize()*render.parameter("delimiterClearance", .05));
        MathBox left = delimiter(leftToken, target, axis, style);
        MathBox right = delimiter(rightToken, target, axis, style);
        return new MathBox(left.width()+body.width()+right.width(),
                Math.max(body.height(), Math.max(left.height(), right.height())),
                Math.max(body.depth(), Math.max(left.depth(), right.depth())), axis,
                List.of(new MathBox.Child(left,0,0), new MathBox.Child(body,left.width(),0),
                        new MathBox.Child(right,left.width()+body.width(),0)), List.of());
    }

    private MathBox delimiter(String token, double target, double axis, RenderStyle style) {
        if (token.equals(".")) return MathBox.empty();
        int cp = switch (token) {
            case "(", ")", "[", "]", "|", "/" -> token.codePointAt(0);
            case "\\{", "\\lbrace" -> '{';
            case "\\}", "\\rbrace" -> '}';
            case "\\langle" -> 0x27E8;
            case "\\rangle" -> 0x27E9;
            case "\\vert", "\\lvert", "\\rvert" -> '|';
            case "\\|", "\\Vert", "\\lVert", "\\rVert" -> 0x2016;
            case "\\lfloor" -> 0x230A;
            case "\\rfloor" -> 0x230B;
            case "\\lceil" -> 0x2308;
            case "\\rceil" -> 0x2309;
            case "\\backslash" -> '\\';
            case "\\uparrow" -> 0x2191;
            case "\\downarrow" -> 0x2193;
            case "\\updownarrow" -> 0x2195;
            case "\\Uparrow" -> 0x21D1;
            case "\\Downarrow" -> 0x21D3;
            case "\\Updownarrow" -> 0x21D5;
            default -> throw new IllegalArgumentException("Unsupported delimiter: " + token);
        };
        MathText text = render.text();
        int id = text.glyphId(cp);
        MathBox box = text.glyph(id, style);
        if (box.height()+box.depth() < target) box = text.stretch(id,target,true,style);
        double y = (box.height()-box.depth())/2-axis;
        return new MathBox(box.width(),Math.max(0,box.height()-y),Math.max(0,box.depth()+y),axis,
                List.of(new MathBox.Child(box,0,y)),List.of());
    }
}
