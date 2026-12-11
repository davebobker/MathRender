package main;

import java.util.*;
import java.text.Normalizer;

/** Glyph outlines and metrics from the application's extracted font data. */
public final class MathText extends MathRenderer {
    private RenderStyle outerStyle;
    MathRender owner;

    void setOuterStyle(RenderStyle style) { outerStyle = style; }

    @Override public MathBox exec(String command, Object[] args, RenderStyle style) {
        Map alphabets = glob == null ? null : (Map) glob.get("alphabets");
        if (owner != null && alphabets != null && alphabets.get(command) instanceof Map
                && args != null && args.length > 0 && args[0] instanceof String arg) {
            String saved = owner.alphabet;
            try {
                owner.alphabet = command;
                return owner.renderBox(arg, style);
            } finally {
                owner.alphabet = saved;
            }
        }
        if ((command.equals("\\mbox") || command.equals("\\hbox")) && outerStyle != null) style = outerStyle;
        String face = switch (command) {
            case "\\textbf" -> "\\mathbf";
            case "\\textit" -> "\\mathit";
            default -> "upright-text";
        };
        return ordinaryText((String)args[0], style, face);
    }

    private MathBox ordinaryText(String value, RenderStyle style, String alphabet) {
        ArrayList<MathBox.Child> children = new ArrayList<>();
        double width = 0, height = 0, depth = 0;
        for (int i = 0; i < value.length();) {
            int cp = value.codePointAt(i);
            i += Character.charCount(cp);
            MathBox box;
            if (cp == '\\') {
                int start = i;
                while (i < value.length() && Character.isLetter(value.charAt(i))) i++;
                if (i == start) {
                    if (i == value.length()) throw new IllegalArgumentException("Incomplete text escape");
                    cp = value.codePointAt(i); i += Character.charCount(cp);
                    if ("%$#&_{} ".indexOf(cp) < 0) throw new IllegalArgumentException("Unsupported text escape: " + (char)cp);
                    box = glyphs(new String(Character.toChars(cp)), style, "upright-text");
                } else {
                    String cmd = value.substring(start, i);
                    String a = switch (cmd) {
                        case "textbf" -> "\\mathbf";
                        case "textit", "emph" -> "\\mathit";
                        case "textrm", "textnormal" -> "upright-text";
                        default -> throw new IllegalArgumentException("Unsupported text command: " + cmd);
                    };
                    while (i < value.length() && Character.isWhitespace(value.charAt(i))) i++;
                    if (i == value.length() || value.charAt(i++) != '{') throw new IllegalArgumentException("Expected text group");
                    int begin = i, level = 1;
                    while (i < value.length() && level > 0) {
                        char c = value.charAt(i++);
                        if (c == '\\' && i < value.length()) i++;
                        else if (c == '{') level++;
                        else if (c == '}') level--;
                    }
                    if (level != 0) throw new IllegalArgumentException("Unclosed text group");
                    box = ordinaryText(value.substring(begin, i-1), style, a);
                }
            } else {
                if (cp == '{' || cp == '}') continue;
                if (cp == '$') throw new IllegalArgumentException("Embedded math in text not supported yet");
                if (Character.isWhitespace(cp) || cp == '~') cp = 32;
                box = glyphs(new String(Character.toChars(map(cp, alphabet))), style, "upright-text");
            }
            children.add(new MathBox.Child(box, width, 0));
            width += box.width(); height = Math.max(height, box.height()); depth = Math.max(depth, box.depth());
        }
        return new MathBox(width, height, depth, mathConstant("axisHeight", style, .25), children, List.of());
    }
    private final HashMap glob;

    public MathText(HashMap glob) { this.glob = glob; }

    int map(int cp, String alphabet) {
        Map entry = (Map)((Map)glob.get("alphabets")).get(alphabet);
        if (entry == null) return cp;
        Map unicode = (Map)entry.get("unicode");
        if (unicode == null) return cp;
        String key = new String(Character.toChars(cp));
        Number mapped = (Number)unicode.get(key);
        // The symbol registry already contains mathematical italic Greek.
        // Recover its base letter when an explicit alphabet is requested.
        if (mapped == null && !alphabet.equals("default") &&
                (cp >= 0x1D400 && cp <= 0x1D7FF || cp == 0x210E)) {
            String base = Normalizer.normalize(key, Normalizer.Form.NFKC);
            mapped = (Number)unicode.get(base);
        }
        return mapped == null ? cp : mapped.intValue();
    }

    public MathBox glyphs(String value, RenderStyle style, String alphabet) {
        Map config = (Map)glob.get("config");
        Map entry = (Map)((Map)glob.get("alphabets")).get(alphabet);
        String fontName = (String)config.get("defaultFont");
        if (entry != null && entry.get("font") != null)
            fontName = (String)entry.get("font");
        Map font = (Map)((Map)glob.get("fonts")).get(fontName);
        if (font == null) throw new IllegalArgumentException("Unknown font: " + fontName);
        double size = style.fontSize();
        if (!alphabet.equals("upright-text") && value.codePoints().allMatch(Character::isDigit))
            size *= parameter(fontName, "numeralScale", 1);
        double scale = size / ((Number)font.get("unitsPerEm")).doubleValue();
        Map unicode = (Map)font.get("unicode");
        Map glyphs = (Map)font.get("glyphs");
        ArrayList<MathBox.Ink> ink = new ArrayList<>();
        double width = 0, height = 0, depth = 0, inkMin = Double.NaN, inkMax = Double.NaN;
        int gidOf = -1, points = 0;
        for (int cp : value.codePoints().toArray()) {
            points++;
            Number gid = (Number)unicode.get(Integer.toString(cp));
            if (gid == null) throw new IllegalArgumentException(String.format("Font %s lacks U+%04X", fontName, cp));
            gidOf = gid.intValue();
            Map glyph = (Map)glyphs.get(gid.toString());
            if (glyph == null) throw new IllegalArgumentException("Missing glyph " + gid + " in " + fontName);
            List bbox = (List)glyph.get("bbox");
            String outline = (String)glyph.get("outline");
            if (outline != null && !outline.isEmpty()) {
                height = Math.max(height, ((Number)bbox.get(3)).doubleValue()*scale);
                depth = Math.max(depth, -((Number)bbox.get(1)).doubleValue()*scale);
                double lo = width + ((Number)bbox.get(0)).doubleValue()*scale;
                double hi = width + ((Number)bbox.get(2)).doubleValue()*scale;
                if (Double.isNaN(inkMin)) { inkMin = lo; inkMax = hi; }
                else { inkMin = Math.min(inkMin, lo); inkMax = Math.max(inkMax, hi); }
                ink.add(new MathBox.Ink("<path d=\"" + outline + "\" transform=\"translate(" + width + " 0) scale(" + scale + " " + (-scale) + ")\" fill=\"currentColor\"/>"));
            }
            width += ((Number)glyph.get("advance")).doubleValue()*scale;
        }
        return new MathBox(width, height, depth, mathConstant("axisHeight", style, .25), List.of(), ink, inkMin, inkMax,
                points == 1 ? gidOf : -1, points == 1 ? fontName : null);
    }
    private Map font(String name) {
        Map f = (Map)((Map)glob.get("fonts")).get(name);
        if (f == null) throw new IllegalArgumentException("Unknown font: " + name);
        return f;
    }

    Map fontData(String name) { return font(name); }

    String fontName(String alphabet) {
        Map entry = (Map)((Map)glob.get("alphabets")).get(alphabet);
        return entry != null && entry.get("font") != null ? (String)entry.get("font") : defaultFont();
    }

    double parameter(String key, double fallback) {
        return parameter(defaultFont(), key, fallback);
    }

    double parameter(String fontName, String key, double fallback) {
        Map p = (Map)font(fontName).get("parameters");
        Object v = p == null ? null : p.get(key);
        return v instanceof Number n ? n.doubleValue() : fallback;
    }

    private String defaultFont() {
        return (String)((Map)glob.get("config")).get("defaultFont");
    }

    public int glyphId(int unicode) {
        Number id = (Number)((Map)font(defaultFont()).get("unicode")).get(Integer.toString(unicode));
        if (id == null) throw new IllegalArgumentException("Missing Unicode: " + unicode);
        return id.intValue();
    }

    public MathBox glyph(int glyphId, RenderStyle style) {
        return glyph(defaultFont(), glyphId, style);
    }

    public MathBox glyph(String fontName, int glyphId, RenderStyle style) {
        Map f = font(fontName);
        Map g = (Map)((Map)f.get("glyphs")).get(Integer.toString(glyphId));
        if (g == null) throw new IllegalArgumentException("Missing glyph " + glyphId + " in " + fontName);
        double scale = style.fontSize() / number(f, "unitsPerEm");
        List b = (List)g.get("bbox");
        String outline = (String)g.get("outline");
        boolean drawn = outline != null && !outline.isEmpty();
        List<MathBox.Ink> ink = drawn ?
            List.of(new MathBox.Ink("<path d=\"" + outline + "\" transform=\"scale(" + scale + " " + (-scale) + ")\" fill=\"currentColor\"/>"))
            : List.of();
        return new MathBox(number(g,"advance") * scale,
            Math.max(0, ((Number)b.get(3)).doubleValue()*scale),
            Math.max(0, -((Number)b.get(1)).doubleValue()*scale), mathConstant("axisHeight", style, .25), List.of(), ink,
            drawn ? ((Number)b.get(0)).doubleValue()*scale : Double.NaN,
            drawn ? ((Number)b.get(2)).doubleValue()*scale : Double.NaN,
            glyphId, fontName);
    }

    private static double number(Map m, String key) {
        return ((Number)m.get(key)).doubleValue();
    }

    public MathBox stretch(int glyphId, double targetSize, boolean vertical, RenderStyle style) {
        return stretch(defaultFont(), glyphId, targetSize, vertical, style);
    }

    /** Target is in SVG units. Vertical assemblies have their origin at the bottom.
     * The caller chooses final baseline alignment. */
    public MathBox stretch(String fontName, int glyphId, double targetSize,
                           boolean vertical, RenderStyle style) {
        if (!Double.isFinite(targetSize) || targetSize < 0 || !(style.fontSize() > 0))
            throw new IllegalArgumentException("Invalid stretch size");
        Map f = font(fontName);
        double scale = style.fontSize() / number(f,"unitsPerEm");
        double target = targetSize / scale;
        MathBox base = glyph(fontName, glyphId, style);
        Map mv = (Map)f.get("mathVariants");
        Map axis = mv == null ? null : (Map)mv.get(vertical ? "vertical" : "horizontal");
        Map entry = axis == null ? null : (Map)axis.get(Integer.toString(glyphId));
        if (entry == null) return base;
        List<Map> variants = (List<Map>)entry.get("variants");
        Map best = null, largest = null;
        if (variants != null) for (Map v : variants) {
            double a = number(v,"advance");
            if (largest == null || a > number(largest,"advance")) largest = v;
            if (a >= target && (best == null || a < number(best,"advance"))) best = v;
        }
        if (best != null) return glyph(fontName, (int)number(best,"glyph"), style);
        Map assembly = (Map)entry.get("assembly");
        if (assembly == null) return largest == null ? base : glyph(fontName,(int)number(largest,"glyph"),style);
        List<Map> parts = (List<Map>)assembly.get("parts");
        double min = number(mv,"minConnectorOverlap");
        // Repeat every extender equally, preserving symmetry. Use the fewest
        // repetitions whose maximum achievable length reaches the target.
        ArrayList<Map> sequence = new ArrayList<>();
        double total = 0, capacity = 0, maxLength = 0, previous = -1;
        for (int repeat = 0; ; repeat++) {
            sequence.clear();
            for (Map p : parts) {
                int count = number(p,"extender") == 0 ? 1 : repeat;
                for (int i=0; i<count; i++) sequence.add(p);
            }
            total = 0; capacity = 0;
            boolean valid = !sequence.isEmpty();
            for (int i=0; i<sequence.size(); i++) {
                Map p = sequence.get(i);
                total += number(p,"fullAdvance");
                if (i > 0) {
                    double limit = Math.min(number(sequence.get(i-1),"endConnector"),number(p,"startConnector"));
                    if (limit < min) valid = false;
                    capacity += Math.max(0,limit-min);
                }
            }
            maxLength = total - min*Math.max(0,sequence.size()-1);
            if (valid && maxLength >= target) break;
            if (repeat >= 1 && maxLength <= previous)
                throw new IllegalArgumentException("Assembly cannot grow: " + glyphId);
            previous = maxLength;
        }
        // Distribute additional overlap equally where connector limits allow.
        double extra = Math.min(capacity, Math.max(0,maxLength-target));
        double lo=0, hi=extra;
        for (int k=0;k<48;k++) {
            double mid=(lo+hi)/2, used=0;
            for (int i=1;i<sequence.size();i++)
                used += Math.min(mid,Math.min(number(sequence.get(i-1),"endConnector"),number(sequence.get(i),"startConnector"))-min);
            if (used < extra) lo=mid; else hi=mid;
        }
        ArrayList<MathBox.Child> children = new ArrayList<>();
        double pos=0, width=0, height=0, depth=0;
        for (int i=0;i<sequence.size();i++) {
            Map p=sequence.get(i);
            MathBox b=glyph(fontName,(int)number(p,"glyph"),style);
            double x=vertical?0:pos*scale, y=vertical?-pos*scale:0;
            children.add(new MathBox.Child(b,x,y));
            width=Math.max(width,x+b.width());
            height=Math.max(height,b.height()-y);
            depth=Math.max(depth,b.depth()+y);
            pos+=number(p,"fullAdvance");
            if (i+1<sequence.size()) pos-=min+Math.min(hi,Math.min(number(p,"endConnector"),number(sequence.get(i+1),"startConnector"))-min);
        }
        if (vertical) height=Math.max(height,pos*scale); else width=Math.max(width,pos*scale);
        return new MathBox(width,height,depth,mathConstant("axisHeight", style, .25),children,List.of());
    }
    public double mathConstant(String key, RenderStyle style, double fallbackEm) {
        Map f = font(defaultFont());
        Map constants = (Map)f.get("mathConstants");
        Object value = constants == null ? null : constants.get(key);
        return value instanceof Number n ? n.doubleValue() * style.fontSize() / number(f,"unitsPerEm") : fallbackEm * style.fontSize();
    }

    public MathBox displayOperator(int unicode, RenderStyle style) {
        int id = glyphId(unicode);
        Map f = font(defaultFont());
        Map mv = (Map)f.get("mathVariants");
        Map vertical = mv == null ? null : (Map)mv.get("vertical");
        Map entry = vertical == null ? null : (Map)vertical.get(Integer.toString(id));
        MathBox box = glyph(id, style);
        if (entry == null) return box;
        List<Map> variants = (List<Map>)entry.get("variants");
        double target = mathConstant("displayOperatorMinHeight", style, 1.3);
        double scale = style.fontSize() / number(f,"unitsPerEm");
        Map best = null, largest = null;
        if (variants != null) for (Map v : variants) {
            double a = number(v,"advance") * scale;
            if (largest == null || number(v,"advance") > number(largest,"advance")) largest = v;
            if (a >= target && (best == null || number(v,"advance") < number(best,"advance"))) best = v;
        }
        if (best == null) best = largest;
        if (best != null) box = glyph((int)number(best,"glyph"), style);
        double factor = parameter("displayOperatorScale", 1);
        if (factor != 1) {
            RenderStyle scaled = new RenderStyle(style.fontSize()*factor, style.ruleThickness(), style.gap(), style.displayStyle(), style.cramped());
            box = glyph(best == null ? id : (int)number(best,"glyph"), scaled);
        }
        double y = (box.height()-box.depth())/2 - mathConstant("axisHeight",style,.25);
        return new MathBox(box.width(), Math.max(0,box.height()-y), Math.max(0,box.depth()+y), mathConstant("axisHeight",style,.25),
                List.of(new MathBox.Child(box,0,y)), List.of());
    }
}
