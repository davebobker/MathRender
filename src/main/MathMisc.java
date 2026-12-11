package main;

import java.util.*;

public class MathMisc extends MathRenderer {
    private final MathRender render;
    public MathMisc(MathRender render) { this.render = render; }

    public MathBox exec(String command, Object[] args, RenderStyle style) {
        if (command.equals("\\overline")) {
            MathBox body = render.renderBox((String)args[0], style.cramp());
            MathText text = render.text();
            double rule = text.mathConstant("overbarRuleThickness", style, .055);
            double gap = text.mathConstant("overbarVerticalGap", style, .15);
            double extra = text.mathConstant("overbarExtraAscender", style, .055);
            double y = -body.height() - gap - rule / 2;
            String ink = String.format(Locale.ROOT,
                    "<path d=\"M%.3f %.3fH%.3f\" stroke=\"currentColor\" stroke-width=\"%.3f\"/>",
                    0.0, y, body.width(), rule);
            List<MathBox.Child> parts = List.of(new MathBox.Child(body,0,0));
            double[] span = MathBox.cover(parts, 0, body.width());
            return new MathBox(body.width(), body.height()+gap+rule+extra, body.depth(), body.axis(),
                    parts, List.of(new MathBox.Ink(ink)), span[0], span[1], -1, null);
        }
        if (command.equals("\\big") || command.equals("\\bigl") || command.equals("\\bigr")) {
            if (args.length != 1 || !(args[0] instanceof String token))
                throw new IllegalArgumentException("Delimiter required");
            double axis = render.text().mathConstant("axisHeight", style, .25);
            MathBox sample = delimiter("(", 0, axis, style);
            return delimiter(token, 1.2 * (sample.height() + sample.depth()), axis, style);
        }
        if (command.equals("\\middle"))
            throw new IllegalArgumentException("\\middle outside \\left...\\right");
        if (!command.equals("\\left"))
            throw new UnsupportedOperationException("MathMisc not implemented: " + command);
        String leftToken = (String) args[0];
        String body = (String) args[1];
        String rightToken = (String) args[2];
        var parts = new ArrayList<String>();
        var middles = new ArrayList<String>();
        var current = new StringBuilder();
        int brace = 0, pairs = 0;
        for (int i = 0; i < body.length();) {
            char c = body.charAt(i);
            if (c == '%') {
                while (i < body.length() && body.charAt(i) != '\n') i++;
                if (i < body.length()) i++;
                continue;
            }
            if (c == '\\') {
                int start = i++;
                if (i < body.length() && Character.isLetter(body.charAt(i))) {
                    while (i < body.length() && Character.isLetter(body.charAt(i))) i++;
                } else if (i < body.length()) i++;
                String token = body.substring(start, i);
                if (brace == 0 && token.equals("\\left")) pairs++;
                else if (brace == 0 && token.equals("\\right")) {
                    if (--pairs < 0) throw new IllegalArgumentException("Unexpected \\right");
                } else if (brace == 0 && pairs == 0 && token.equals("\\middle")) {
                    while (i < body.length() && Character.isWhitespace(body.charAt(i))) i++;
                    if (i >= body.length()) throw new IllegalArgumentException("Missing \\middle delimiter");
                    String mid;
                    if (body.charAt(i) == '\\') {
                        int mark = i++;
                        if (i < body.length() && Character.isLetter(body.charAt(i))) {
                            while (i < body.length() && Character.isLetter(body.charAt(i))) i++;
                        } else if (i < body.length()) i++;
                        mid = body.substring(mark, i);
                    } else {
                        int count = Character.charCount(body.codePointAt(i));
                        mid = body.substring(i, i + count);
                        i += count;
                    }
                    parts.add(current.toString());
                    current.setLength(0);
                    middles.add(mid);
                    continue;
                }
                current.append(token);
                continue;
            }
            if (c == '{') brace++;
            else if (c == '}' && brace > 0) brace--;
            current.append(c);
            i++;
        }
        if (middles.isEmpty()) {
            MathBox content = render.renderBox(body, style);
            return enclose(content, leftToken, rightToken, style);
        }
        parts.add(current.toString());
        var segments = new MathBox[parts.size()];
        for (int i = 0; i < parts.size(); i++)
            segments[i] = render.renderBox(parts.get(i), style);
        double axis = render.text().mathConstant("axisHeight", style, .25);
        double radius = 0;
        for (MathBox segment : segments)
            radius = Math.max(radius, Math.max(segment.height() - axis, segment.depth() + axis));
        double target = 2 * (Math.max(0, radius) + style.fontSize() * render.parameter("delimiterClearance", .05));
        MathBox left = delimiter(leftToken, target, axis, style);
        MathBox right = delimiter(rightToken, target, axis, style);
        double gap = 5 * style.fontSize() / 18.0;
        var children = new ArrayList<MathBox.Child>();
        double x = 0, height = left.height(), depth = left.depth();
        children.add(new MathBox.Child(left, 0, 0));
        x += left.width();
        for (int i = 0; i < segments.length; i++) {
            MathBox segment = segments[i];
            children.add(new MathBox.Child(segment, x, 0));
            x += segment.width();
            height = Math.max(height, segment.height());
            depth = Math.max(depth, segment.depth());
            if (i < middles.size()) {
                x += gap;
                MathBox mid = delimiter(middles.get(i), target, axis, style);
                children.add(new MathBox.Child(mid, x, 0));
                x += mid.width() + gap;
                height = Math.max(height, mid.height());
                depth = Math.max(depth, mid.depth());
            }
        }
        children.add(new MathBox.Child(right, x, 0));
        x += right.width();
        return new MathBox(x, Math.max(height, right.height()), Math.max(depth, right.depth()), axis, children, List.of());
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
