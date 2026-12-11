package main;
import java.awt.Font;
import java.io.*;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.PathIterator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
/** SVG outlines and mathematical glyph metrics from a maths font. */
public final class MathFont {
	private HashMap config;
    private  Font font=null;
    byte[]fontBytes=null;
    String fontPath="";
    private final FontRenderContext frc = new FontRenderContext(null, true, true);
    // barScale, barGlyphs, displayMinEm and the integral hooks are empirical
    // corrections. The font JSON notes say which fields are not OpenType metrics.
    // primes are recorded glyph ids, not corrections.
    private double barScale = 1;
    private final Set<Integer> barGlyphs = new HashSet<>();
    private double displayMinEm;
    private final Map<Integer, int[]> primes = new HashMap<>();
    private final Map<Integer, double[]> hooks = new HashMap<>();
    private final Set<Integer> warnedPrimes = new HashSet<>();
    private int lastMissing = -1;
    private boolean mathLoaded;
    private int unitsPerEm = 1000;
    private Map<Integer, Vertical> vertical = Map.of();

    /** Loads a classpath maths font and its already parsed metrics profile. */
    public MathFont(HashMap config) {
    	
    	try {
    	this.config=config;
    	fontPath="/mathconfig/"+config.get("fontname");
        if(fontPath==null)throw new IllegalStateException("Font not found: "+fontPath); 
    	try (InputStream fontIn = MathFont.class.getResourceAsStream(fontPath)) {
            if (fontIn == null)
                throw new IllegalArgumentException("Font not found: "+fontPath);
            fontBytes = fontIn.readAllBytes();
        }
        font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(fontBytes))
                .deriveFont(1000f);
        System.out.println("Loaded: " + font.getFontName());
        if (config.get("barScale") != null) {
            barScale = number(config.get("barScale"), "barScale");
            if (barScale <= 0 || barScale > 1)
                throw new IllegalArgumentException("barScale must be in (0, 1]");
        }
        if (config.get("displayMinEm") != null) {
            displayMinEm = number(config.get("displayMinEm"), "displayMinEm");
            if (displayMinEm <= 0)
                throw new IllegalArgumentException("displayMinEm must be positive");
        }
        if (config.get("barGlyphs") instanceof List<?> ids) {
            for (Object id : ids)
                barGlyphs.add(requireGlyph(whole(id, "barGlyphs"), "barGlyphs"));
        } else if (config.get("barGlyphs") != null) {
            throw new IllegalArgumentException("barGlyphs must be an array");
        }
        if (config.get("primes") instanceof Map<?, ?> map) {
            for (var entry : map.entrySet()) {
                if (!(entry.getKey() instanceof String key)
                        || !key.matches("[0-9A-Fa-f]{4,6}"))
                    throw new IllegalArgumentException(
                            "Prime key must be a hex code point");
                int cp = Integer.parseInt(key, 16);
                if (!(entry.getValue() instanceof List<?> pair) || pair.size() != 2)
                    throw new IllegalArgumentException(
                            "Prime U+" + key + " needs [script, scriptscript]");
                String label = "prime U+" + key;
                primes.put(cp, new int[] {
                        requireGlyph(whole(pair.get(0), label), label),
                        requireGlyph(whole(pair.get(1), label), label) });
            }
        } else if (config.get("primes") != null) {
            throw new IllegalArgumentException("primes must be an object");
        }
        if (config.get("integralHooks") instanceof Map<?, ?> map) {
            for (var entry : map.entrySet()) {
                if (!(entry.getKey() instanceof String key)
                        || !key.matches("[0-9A-Fa-f]{4,6}"))
                    throw new IllegalArgumentException(
                            "Integral hook key must be a hex code point");
                if (!(entry.getValue() instanceof Map<?, ?> hook))
                    throw new IllegalArgumentException(
                            "Integral hook U+" + key + " must be an object");
                double top = number(hook.get("top"), "integral hook U+" + key + " top");
                double bottom = number(hook.get("bottom"),
                        "integral hook U+" + key + " bottom");
                if (top < 0 || bottom < 0)
                    throw new IllegalArgumentException(
                            "Integral hook U+" + key + " must be non-negative");
                hooks.put(Integer.parseInt(key, 16), new double[] { top, bottom });
            }
        } else if (config.get("integralHooks") != null) {
            throw new IllegalArgumentException("integralHooks must be an object");
        }
    	}
    	catch(Exception ex) {
    		throw new IllegalStateException("MathFont initialisation failed: "+fontPath, ex);
    	}
    	

	}

    /**
     * Script or scriptscript glyph id for a prime character.
     * Returns -1 when the profile has no substitution, and warns once per
     * code point. The caller then draws the Unicode character.
     */
    public int primeGlyph(int codePoint, boolean scriptscript) {
        int[] ids = primes.get(codePoint);
        if (ids == null) {
            if (warnedPrimes.add(codePoint))
                System.err.printf(
                        "Warning: script-prime substitution for U+%04X is missing; using the Unicode character%n",
                        codePoint);
            return -1;
        }
        return scriptscript ? ids[1] : ids[0];
    }

    /** Display-operator target in em, or 0 when the profile does not set one. */
    public double displayMinEm() { return displayMinEm; }

    /**
     * Empirical upper and lower hook fractions in em, or null when this
     * operator has no hook placement in the profile.
     */
    public double[] integralHook(int codePoint) {
        double[] hook = hooks.get(codePoint);
        return hook == null ? null : new double[] { hook[0], hook[1] };
    }

    /** First code point from the last glyphs() call that the math font cannot draw, or -1. */
    public int lastMissing() { return lastMissing; }

    public boolean canDisplay(int codePoint) { return font.canDisplay(codePoint); }

    public MathBox glyphs(String value, RenderStyle style) {
        
    	double size = style.fontSize();

        if (value.codePoints().allMatch(Character::isDigit))
            size *= ((Number) config.get("numeralScale")).doubleValue();

        Font scaled = font.deriveFont((float) size);      
        
        lastMissing = -1;
        int missingAt = scaled.canDisplayUpTo(value);
        if (missingAt >= 0) lastMissing = value.codePointAt(missingAt);
        GlyphVector gv = scaled.createGlyphVector(frc, value);
        
        

        
        
        
  /*      
        
        for (char c : value.toCharArray()) {
            System.out.printf(
                "'%c' Unicode U+%04X -> glyph %d%n",
                c, (int)c, scaled.createGlyphVector(frc, new char[]{c}).getGlyphCode(0)
            );
        }
        
*/
        
        
        
        
        Shape outline = gv.getOutline();
        var bounds = outline.getBounds2D();
        if (value.codePointCount(0, value.length()) == 1) {
            int cp = value.codePointAt(0);
            // barScale is the profile's empirical stem thinning. 1 leaves
            // the designed stem. The advance stays put.
            if ((cp == '|' || cp == 0x2016) && barScale < 1 && bounds.getWidth() > 0) {
                double cx = bounds.getCenterX();
                outline = new AffineTransform(barScale, 0, 0, 1, cx * (1 - barScale), 0)
                        .createTransformedShape(outline);
            }
        }
        double advance = gv.getGlyphPosition(gv.getNumGlyphs()).getX();
        var inkBounds = outline.getBounds2D();
        boolean drawn = inkBounds.getWidth() > 0 || inkBounds.getHeight() > 0;
        return new MathBox(advance, Math.max(0, -bounds.getMinY()), Math.max(0, bounds.getMaxY()), 0,
                List.of(), List.of(new MathBox.Ink("<path d=\"" + path(outline) + "\" fill=\"currentColor\"/>")),
                drawn ? inkBounds.getMinX() : Double.NaN, drawn ? inkBounds.getMaxX() : Double.NaN,
                -1, null);
    }

    /**
     * A combining accent shifted so its ink starts at x = 0 and rests on the
     * baseline. Drawn alone, the glyph has zero advance and a negative side
     * bearing, which is how it attaches to the preceding character.
     */
    public MathBox combining(int codePoint, RenderStyle style) {
        Font scaled = font.deriveFont((float) style.fontSize());
        GlyphVector gv = scaled.createGlyphVector(frc, new String(Character.toChars(codePoint)));
        Shape outline = gv.getOutline();
        var bounds = outline.getBounds2D();
        if (bounds.getWidth() <= 0 && bounds.getHeight() <= 0)
            return glyphs(new String(Character.toChars(codePoint)), style);
        double rise = bounds.getMaxY() < 0 ? -bounds.getMaxY() : -bounds.getMinY();
        Shape moved = AffineTransform.getTranslateInstance(-bounds.getMinX(), rise)
                .createTransformedShape(outline);
        var placed = moved.getBounds2D();
        return new MathBox(placed.getWidth(),
                Math.max(0, -placed.getMinY()), Math.max(0, placed.getMaxY()), 0,
                List.of(), List.of(new MathBox.Ink(
                        "<path d=\"" + path(moved) + "\" fill=\"currentColor\"/>")),
                placed.getMinX(), placed.getMaxX(), -1, null);
    }

    private static String n(double d) { return String.format(Locale.ROOT, "%.3f", d); }
    private static String path(Shape shape) {
        PathIterator it = shape.getPathIterator(null); double[] v = new double[6];
        StringBuilder b = new StringBuilder();
        while (!it.isDone()) {
            switch (it.currentSegment(v)) {
                case PathIterator.SEG_MOVETO -> b.append("M").append(n(v[0])).append(' ').append(n(v[1]));
                case PathIterator.SEG_LINETO -> b.append("L").append(n(v[0])).append(' ').append(n(v[1]));
                case PathIterator.SEG_QUADTO -> b.append("Q").append(n(v[0])).append(' ').append(n(v[1])).append(' ').append(n(v[2])).append(' ').append(n(v[3]));
                case PathIterator.SEG_CUBICTO -> b.append("C").append(n(v[0])).append(' ').append(n(v[1])).append(' ').append(n(v[2])).append(' ').append(n(v[3])).append(' ').append(n(v[4])).append(' ').append(n(v[5]));
                case PathIterator.SEG_CLOSE -> b.append('Z');
            }
            it.next();
        }
        return b.toString();
    }

    /**
     * Total height of XITS vertical variant {@code index}. Index 0 is the
     * base glyph; 1–4 are the designed \big, \Big, \bigg and \Bigg sizes.
     */
    public double delimiterSize(int codePoint, int index, RenderStyle style) {
        ensureMath();
        Vertical spec = vertical.get(codePoint);
        double unit = style.fontSize() / unitsPerEm;
        if (spec != null && spec.advances.length > 0) {
            int at = Math.max(0, Math.min(index, spec.advances.length - 1));
            return spec.advances[at] * unit;
        }
        MathBox base = glyphs(new String(Character.toChars(codePoint)), style);
        double[] factors = {1, 1.442, 2.162, 2.882, 3.602};
        int at = Math.max(0, Math.min(index, factors.length - 1));
        return (base.height() + base.depth()) * factors[at];
    }

    /**
     * A vertical delimiter at least {@code target} user units tall.
     * Draws the XITS MATH size variant by glyph id. A Unicode glyph assembly
     * is used past the last variant. The base glyph is scaled only when the
     * font has no variant glyph and no assembly.
     */
    public MathBox delimiter(int codePoint, double target, RenderStyle style) {
        ensureMath();
        String text = new String(Character.toChars(codePoint));
        MathBox base = glyphs(text, style);
        double natural = base.height() + base.depth();
        if (natural < 0.01 || target <= natural * 1.02)
            return base;
        Vertical spec = vertical.get(codePoint);
        double unit = style.fontSize() / unitsPerEm;
        if (spec == null || spec.advances.length == 0)
            return scale(text, target / natural, style);
        int chosen = spec.advances.length - 1;
        for (int i = 0; i < spec.advances.length; i++) {
            if (spec.advances[i] * unit >= target - 0.01) {
                chosen = i;
                break;
            }
        }
        int last = spec.advances.length - 1;
        boolean beyond = target > spec.advances[last] * unit + 0.05;
        if (beyond && spec.parts != null) {
            MathBox built = assemble(spec, Math.max(target, natural), style, unit);
            if (built != null) return built;
        }
        if (chosen > 0) {
            MathBox designed = glyphCode(spec.glyphs[chosen], style);
            if (designed != null
                    && designed.height() + designed.depth() > natural * 1.02)
                return designed;
        }
        double dest = beyond ? target : spec.advances[chosen] * unit;
        if (dest <= natural * 1.02) return base;
        return scale(text, dest / natural, style);
    }

    /** One font glyph id, drawn at the style size. The id is not a Unicode character. */
    public MathBox glyphCode(int glyphCode, RenderStyle style) {
        Font scaled = font.deriveFont((float) style.fontSize());
        GlyphVector gv = scaled.createGlyphVector(frc, new int[] { glyphCode });
        Shape outline = gv.getOutline();
        var bounds = outline.getBounds2D();
        if (barGlyphs.contains(glyphCode) && barScale < 1 && bounds.getWidth() > 0) {
            double cx = bounds.getCenterX();
            outline = new AffineTransform(barScale, 0, 0, 1, cx * (1 - barScale), 0)
                    .createTransformedShape(outline);
        }
        double advance = gv.getGlyphPosition(gv.getNumGlyphs()).getX();
        var inkBounds = outline.getBounds2D();
        if (advance <= 0 && inkBounds.getWidth() <= 0) return null;
        boolean drawn = inkBounds.getWidth() > 0 || inkBounds.getHeight() > 0;
        return new MathBox(advance, Math.max(0, -bounds.getMinY()), Math.max(0, bounds.getMaxY()), 0,
                List.of(), List.of(new MathBox.Ink("<path d=\"" + path(outline) + "\" fill=\"currentColor\"/>")),
                drawn ? inkBounds.getMinX() : Double.NaN, drawn ? inkBounds.getMaxX() : Double.NaN,
                -1, null);
    }

    private MathBox scale(String text, double factor, RenderStyle style) {
        return glyphs(text, new RenderStyle(style.fontSize() * factor,
                style.ruleThickness(), style.gap(), style.displayStyle(), style.cramped()));
    }

    private MathBox assemble(Vertical spec, double target, RenderStyle style, double unit) {
        boolean extender = false;
        for (Part part : spec.parts) extender |= part.extender;
        int extra = 0;
        if (extender) {
            while (extra < 40
                    && assemblyHeight(spec.parts, extra, spec.overlap, unit) < target - 0.01)
                extra++;
        }
        var placed = new ArrayList<MathBox>();
        var advances = new ArrayList<Double>();
        var connectors = new ArrayList<Part>();
        for (Part part : spec.parts) {
            int count = part.extender ? 1 + extra : 1;
            MathBox glyph = glyphs(new String(Character.toChars(part.codePoint)), style);
            for (int n = 0; n < count; n++) {
                placed.add(glyph);
                advances.add(part.fullAdvance * unit);
                connectors.add(part);
            }
        }
        if (placed.isEmpty()) return null;
        var children = new ArrayList<MathBox.Child>();
        double cursor = 0;
        double width = 0;
        for (int i = 0; i < placed.size(); i++) {
            MathBox glyph = placed.get(i);
            children.add(new MathBox.Child(glyph, 0, cursor - glyph.depth()));
            width = Math.max(width, glyph.width());
            if (i + 1 < placed.size()) {
                Part lower = connectors.get(i);
                Part upper = connectors.get(i + 1);
                double overlap = Math.max(spec.overlap,
                        Math.min(lower.endConnector, upper.startConnector)) * unit;
                cursor = cursor - advances.get(i) + overlap;
            }
        }
        double top = 0;
        double bottom = 0;
        for (MathBox.Child child : children) {
            top = Math.min(top, child.y() - child.box().height());
            bottom = Math.max(bottom, child.y() + child.box().depth());
        }
        return new MathBox(width, Math.max(0, -top), Math.max(0, bottom), children, List.of());
    }

    private static double assemblyHeight(Part[] parts, int extra, int minimum, double unit) {
        double height = 0;
        Part previous = null;
        for (Part part : parts) {
            int count = part.extender ? 1 + extra : 1;
            for (int n = 0; n < count; n++) {
                if (previous != null)
                    height -= Math.max(minimum,
                            Math.min(previous.endConnector, part.startConnector)) * unit;
                height += part.fullAdvance * unit;
                previous = part;
            }
        }
        return height;
    }

    private void ensureMath() {
        if (mathLoaded) return;
        mathLoaded = true;
        var found = new HashMap<Integer, Vertical>();
        vertical = found;
        if (fontBytes == null || fontBytes.length < 12) return;
        int head = table("head");
        if (head >= 0) unitsPerEm = u16(head + 18);
        int cmap = table("cmap");
        int math = table("MATH");
        if (cmap < 0 || math < 0 || unitsPerEm <= 0) return;
        Map<Integer, Integer> unicode = unicodeByGlyph(cmap);
        int variants = math + u16(math + 8);
        int overlap = u16(variants);
        int coverage = variants + u16(variants + 2);
        int count = u16(variants + 6);
        int[] bases = coverageGlyphs(coverage);
        count = Math.min(count, bases.length);
        for (int i = 0; i < count; i++) {
            Integer codePoint = unicode.get(bases[i]);
            if (codePoint == null) continue;
            int construction = variants + u16(variants + 10 + i * 2);
            if (construction + 4 > fontBytes.length) continue;
            int variantCount = Math.min(u16(construction + 2), 16);
            int[] glyphs = new int[variantCount];
            int[] advances = new int[variantCount];
            for (int v = 0; v < variantCount; v++) {
                glyphs[v] = u16(construction + 4 + v * 4);
                advances[v] = u16(construction + 6 + v * 4);
            }
            Part[] parts = parts(construction, unicode);
            if (advances.length > 0 || parts != null)
                found.put(codePoint, new Vertical(glyphs, advances, parts, overlap));
        }
    }

    private Part[] parts(int construction, Map<Integer, Integer> unicode) {
        int assemblyOffset = u16(construction);
        if (assemblyOffset == 0) return null;
        int assembly = construction + assemblyOffset;
        if (assembly + 6 > fontBytes.length) return null;
        int partCount = u16(assembly + 4);
        if (partCount <= 0 || partCount > 12) return null;
        var parsed = new Part[partCount];
        for (int i = 0; i < partCount; i++) {
            int record = assembly + 6 + i * 10;
            Integer codePoint = unicode.get(u16(record));
            if (codePoint == null) return null;
            parsed[i] = new Part(codePoint, u16(record + 2), u16(record + 4),
                    u16(record + 6), (u16(record + 8) & 1) != 0);
        }
        return parsed;
    }

    private Map<Integer, Integer> unicodeByGlyph(int cmap) {
        var unicode = new HashMap<Integer, Integer>();
        int tables = u16(cmap + 2);
        for (int i = 0; i < tables; i++) {
            int record = cmap + 4 + i * 8;
            int format = cmap + u32(record + 4);
            if (u16(format) != 12) continue;
            int groups = u32(format + 12);
            int position = format + 16;
            for (int g = 0; g < groups; g++) {
                int start = u32(position);
                int end = u32(position + 4);
                int glyph = u32(position + 8);
                position += 12;
                for (int codePoint = start; codePoint <= end; codePoint++)
                    unicode.putIfAbsent(glyph + (codePoint - start), codePoint);
            }
        }
        return unicode;
    }

    private int[] coverageGlyphs(int offset) {
        int format = u16(offset);
        if (format == 1) {
            int count = u16(offset + 2);
            int[] glyphs = new int[count];
            for (int i = 0; i < count; i++) glyphs[i] = u16(offset + 4 + i * 2);
            return glyphs;
        }
        if (format == 2) {
            int ranges = u16(offset + 2);
            var glyphs = new ArrayList<Integer>();
            for (int i = 0; i < ranges; i++) {
                int record = offset + 4 + i * 6;
                int start = u16(record);
                int end = u16(record + 2);
                for (int glyph = start; glyph <= end; glyph++) glyphs.add(glyph);
            }
            return glyphs.stream().mapToInt(Integer::intValue).toArray();
        }
        return new int[0];
    }

    private int table(String tag) {
        int count = u16(4);
        for (int i = 0; i < count; i++) {
            int record = 12 + i * 16;
            if (tag.equals(new String(fontBytes, record, 4))) return u32(record + 8);
        }
        return -1;
    }

    private int u16(int offset) {
        return ((fontBytes[offset] & 255) << 8) | (fontBytes[offset + 1] & 255);
    }

    private int u32(int offset) {
        return ((fontBytes[offset] & 255) << 24)
                | ((fontBytes[offset + 1] & 255) << 16)
                | ((fontBytes[offset + 2] & 255) << 8)
                | (fontBytes[offset + 3] & 255);
    }

    private static String fileName(Object value, String label) {
        if (!(value instanceof String text) || text.isBlank()
                || text.indexOf('/') >= 0 || text.indexOf('\\') >= 0
                || text.indexOf('\'') >= 0 || text.indexOf('"') >= 0
                || text.contains(".."))
            throw new IllegalArgumentException(label + " must be a file name, not a path");
        return text;
    }

    private static double number(Object value, String label) {
        if (!(value instanceof Number n) || !Double.isFinite(n.doubleValue()))
            throw new IllegalArgumentException(label + " must be a number");
        return n.doubleValue();
    }

    private static int whole(Object value, String label) {
        double d = number(value, label);
        if (d < 1 || d > 65535 || d != Math.rint(d))
            throw new IllegalArgumentException(label + " must be a glyph id");
        return (int) d;
    }

    private int requireGlyph(int id, String label) {
        if (id <= 0 || id >= font.getNumGlyphs())
            throw new IllegalArgumentException(
                    label + " glyph " + id + " is outside this font");
        var bounds = font.createGlyphVector(frc, new int[] { id }).getOutline().getBounds2D();
        if (bounds.getWidth() <= 0 && bounds.getHeight() <= 0)
            throw new IllegalArgumentException(label + " glyph " + id + " has no outline");
        return id;
    }

    private record Part(int codePoint, int startConnector, int endConnector,
                        int fullAdvance, boolean extender) { }

    private record Vertical(int[] glyphs, int[] advances, Part[] parts, int overlap) { }
}
