
package main;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Radical assembled from the five filled shapes exported from PowerPoint. */
public final class MathRadical extends MathRenderer{
	private MathRender mathrender;
    public MathRadical(MathRender mathrender) {this.mathrender=mathrender; }

    
    @Override
    public MathBox exec(String command, Object[] args, RenderStyle style) {

        MathBox body = mathrender.renderBox((String) args[1], style.cramp());

        MathBox index = null;
        double lastCharWidth = 0;

        if (args[0] != null) {
            String text = ((String) args[0]).strip();
            RenderStyle indexStyle = mathrender.script(mathrender.script(mathrender.script(style)));

            indexStyle = new RenderStyle(indexStyle.fontSize()*mathrender.parameter("radicalIndexScale",1), indexStyle.ruleThickness(), indexStyle.gap(), false, indexStyle.cramped());
            index = mathrender.renderBox(text, indexStyle);

            if (!index.children().isEmpty()) {
                lastCharWidth = index.children()
                        .get(index.children().size() - 1)
                        .box().width();
            }
        }

        return layout(body, index, style, lastCharWidth, mathrender);
    }
    
    
    
    
    
    
    
    
    
    
    
    
    
    public static MathBox layout(MathBox body, MathBox index,
            RenderStyle s, double lastCharWidth, MathRender render){
        double gap = s.gap()*render.parameter("radicalGapScale",1);
        double rule = render.parameter("radicalRuleScale",1);
        double h = Math.max(body.height() + gap + s.ruleThickness()*rule,
                            s.fontSize() * .75);
        double d = Math.max(body.depth(), s.fontSize() * .12);
        double foot = d ;
        double pad = s.fontSize() * .10;

        // Fixed scale determines stroke thickness and horizontal geometry.
        // Tall expressions extend the radical vertically, not uniformly.
        double baseHeight = s.fontSize() * 0.75
                          + s.gap() + s.ruleThickness()
                          + s.fontSize() * .06;
        
        double scale = baseHeight / 930.01;
        h = Math.max(h, body.height() + gap + (2 + 40*rule)*scale);
        double extension = h + foot - 930.01 * scale;

        double ix = index == null ? 0 : index.width() * .65;
        double ox = ix;
        double oy = -h;

        double bodyX = ox + 610 * scale + s.fontSize()*render.parameter("radicalContentX",0);
        double barX = 564*scale - s.fontSize()*render.parameter("radicalBarOverlap",0);
        double right = Math.max(1149 * scale,
                                bodyX - ox + body.width() + pad);
        double width = ox + right;

        StringBuilder svg = new StringBuilder();

        // Lower hook: original geometry, shifted down when extended.
        polygon(svg, ox, oy, scale, extension, new double[]{
        	    130,555,
        	    220,510,
        	    383,800,
        	    322,895,
        	    200,555,
        	    145,582
        	});

        // Rising stroke: upper end fixed, lower end extended.
        // Its horizontal thickness remains unchanged.
        polygon(svg, ox, oy, scale, 0, new double[]{
            558.99,0.013,
            608.94,14.337,
            383.33,801.13 + extension / scale,
            333.38,786.81 + extension / scale
        });

        // Overbar: fixed thickness, variable length.
        svg.append(String.format(Locale.ROOT,
            "<rect x=\"%.3f\" y=\"%.3f\" width=\"%.3f\" height=\"%.3f\" fill=\"currentColor\"/>",
            ox + barX,
            oy + 2 * scale,
            right - barX,
            40 * scale * rule));

        // Lower V closure: fixed shape, shifted down.
        polygon(svg, ox, oy, scale, extension, new double[]{
            286.41,778.12, 390.96,770.72,
            342.42,930.01, 286.41,778.12
        });

        // Projecting serif: fixed shape, shifted down.
 /*       polygon(svg, ox, oy, scale, extension, new double[]{
            0.03,416.658, 166.26,346.095,
            182.56,384.488, 16.33,455.05
        });
*/
        List<MathBox.Child> kids = new ArrayList<>();
        kids.add(new MathBox.Child(body, bodyX, 0));

        if (index != null)
            kids.add(new MathBox.Child(index,
                ox + 170 * scale + lastCharWidth - index.width() + s.fontSize()*render.parameter("radicalIndexX",0),
                -h*.67 + s.fontSize()*render.parameter("radicalIndexY",0)));
        
        

        double actualHeight = h, actualDepth = Math.max(d, -h+(2+40*rule)*scale), left = Math.min(0, ox+barX);
        for (MathBox.Child child : kids) {
            left = Math.min(left, child.x());
            width = Math.max(width, child.x()+child.box().width());
            actualHeight = Math.max(actualHeight, child.box().height()-child.y());
            actualDepth = Math.max(actualDepth, child.box().depth()+child.y());
        }
        double[] span = MathBox.cover(kids, Math.min(ox + 130 * scale, ox + barX), ox + right);
        MathBox box = new MathBox(width, actualHeight, actualDepth, body.axis(), kids, List.of(new MathBox.Ink(svg.toString())), span[0], span[1], -1, null);
        return left == 0 ? box : new MathBox(width-left, actualHeight, actualDepth, body.axis(),
                List.of(new MathBox.Child(box,-left,0)), List.of());
    }

    private static void polygon(StringBuilder svg,
                                double ox, double oy,
                                double scale, double shift,
                                double[] xy) {
        svg.append("<path d=\"M");
        for (int i = 0; i < xy.length; i += 2) {
            if (i > 0) svg.append(" L");
            svg.append(String.format(Locale.ROOT, "%.3f %.3f",
                    ox + xy[i] * scale,
                    oy + xy[i + 1] * scale + shift));
        }
        svg.append(" Z\" fill=\"currentColor\"/>");
    }
}
