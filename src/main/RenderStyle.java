package main;
/**
 * Immutable typographical parameters, in SVG user units.
 * Display and text style share a font size. A fraction in display style
 * keeps that size for its numerator and denominator; a fraction in text
 * style, or any smaller style, uses script style.
 * Cramped styles lower superscripts. An inline fraction's numerator stays
 * uncramped script style; its denominator is cramped script style.
 */
public record RenderStyle(double fontSize, double ruleThickness, double gap,
                          boolean displayStyle, boolean cramped) {
    public RenderStyle(double fontSize, double ruleThickness, double gap, boolean displayStyle) {
        this(fontSize, ruleThickness, gap, displayStyle, false);
    }

    public static RenderStyle display() { return new RenderStyle(20, 1.1, 4, true, false); }
    /** Text style. Inline mathematics and existing callers use this. */
    public static RenderStyle text() { return new RenderStyle(20, 1.1, 4, false, false); }
    public static RenderStyle normal() { return text(); }

    /** One size smaller, with crampedness unchanged. */
    public RenderStyle script(double scale) {
        return new RenderStyle(fontSize * scale, ruleThickness * .8, gap * .8, false, cramped);
    }

    /** Superscript style: one size smaller, cramped only when the current style is. */
    public RenderStyle superscript(double scale) { return script(scale); }

    /** Subscript style: one size smaller and cramped. */
    public RenderStyle subscript(double scale) {
        return new RenderStyle(fontSize * scale, ruleThickness * .8, gap * .8, false, true);
    }

    /**
     * Numerator style. Display style keeps this font size; every smaller style
     * uses script size. Crampedness is unchanged.
     */
    public RenderStyle numerator(double scale) {
        if (displayStyle)
            return new RenderStyle(fontSize, ruleThickness, gap, false, cramped);
        return script(scale);
    }

    /** Denominator style: the numerator's size, cramped. */
    public RenderStyle denominator(double scale) {
        RenderStyle num = numerator(scale);
        return new RenderStyle(num.fontSize(), num.ruleThickness(), num.gap(), false, true);
    }

    /** The same size, cramped. */
    public RenderStyle cramp() {
        return cramped ? this : new RenderStyle(fontSize, ruleThickness, gap, displayStyle, true);
    }
}
