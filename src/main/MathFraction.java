
package main;
import java.util.List;
import java.util.Locale;

/** Layout only: a fraction has two child boxes and one rule. */
public final class MathFraction extends MathRenderer{
	private MathRender mathrender;
    public MathFraction(MathRender mathrender) {this.mathrender=mathrender; }
    
    @Override
    public MathBox exec(String command, Object[] args, RenderStyle style) {

        RenderStyle fractionStyle = switch (command) {
            case "\\dfrac" -> RenderStyle.display();
            case "\\tfrac" -> RenderStyle.text();
            case "\\frac", "\\binom", "\\over", "\\atop", "\\choose", "\\atopwithdelims" -> style;
            default -> throw new IllegalArgumentException(
                    "Unsupported fraction command: " + command);
        };

        double scale = mathrender.parameter("scriptScale", .72);
        RenderStyle numerator = fractionStyle.numerator(scale);
        RenderStyle denominator = fractionStyle.denominator(scale);

        MathBox top = mathrender.renderBox((String) args[0], numerator);
        MathBox bottom = mathrender.renderBox((String) args[1], denominator);

        if (command.equals("\\binom") || command.equals("\\choose") || command.equals("\\atopwithdelims")) {
            RenderStyle noRule = new RenderStyle(fractionStyle.fontSize(), 0,
                    fractionStyle.gap(), fractionStyle.displayStyle(), fractionStyle.cramped());
            MathBox stack = layout(top, bottom, noRule, false, mathrender);
            String left = command.equals("\\atopwithdelims") ? (String)args[2] : "(";
            String right = command.equals("\\atopwithdelims") ? (String)args[3] : ")";
            return new MathMisc(mathrender).enclose(stack, left, right, fractionStyle);
        }
        if (command.equals("\\atop"))
            fractionStyle = new RenderStyle(fractionStyle.fontSize(), 0, fractionStyle.gap(), fractionStyle.displayStyle(), fractionStyle.cramped());
        return layout(top, bottom, fractionStyle, false, mathrender);
    }
    
    
    
    
    public static MathBox layout(MathBox top, MathBox bottom, RenderStyle s, boolean starred, MathRender render) {
        double line = s.ruleThickness()*render.parameter("fractionRuleScale",1);
        double gap = s.gap() * 0.55 + (starred ? s.fontSize() * .15 : 0);
        double width = Math.max(top.width(), bottom.width());

        double axis = render.text().mathConstant("axisHeight", s, .25);
        double ty = -gap*render.parameter("fractionNumeratorGapScale",1) - line / 2 - top.depth() - axis;
        double by = gap*render.parameter("fractionDenominatorGapScale",1) + line / 2 + bottom.height() - axis;
        double height = -ty + top.height(), depth = by + bottom.depth();

        String rule = String.format(Locale.ROOT,
                "<path d=\"M%.3f %.3fH%.3f\" stroke=\"currentColor\" stroke-width=\"%.3f\"/>",
                0.0, -axis, width, line);

        List<MathBox.Child> parts = List.of(new MathBox.Child(top, (width - top.width())/2, ty),
                new MathBox.Child(bottom, (width - bottom.width())/2, by));
        double[] span = MathBox.cover(parts, line == 0 ? Double.NaN : 0, line == 0 ? Double.NaN : width);
        return new MathBox(width, height, depth, axis, parts,
                line == 0 ? List.of() : List.of(new MathBox.Ink(rule)), span[0], span[1], -1, null);
    }
}
