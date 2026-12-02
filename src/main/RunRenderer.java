package main;

import java.nio.file.Path;
import java.nio.file.Files;

public class RunRenderer {

	public static void main(String[] args) throws Exception {

        MathRender renderer = new MathRender();
        
        String[] tests = {
        	    "\\frac{1}{2}",
        	    "\\frac{a+b}{c+d}",
        	    " x + \\frac{a}{b} + \\frac{3}{4}",
        	    "x+\\frac{a}{b}=y",
        	    "\\frac{x^2+y^2}{z^2}",
        	    "\\frac{1+\\frac{a}{b}}{c+d}",
        	    "\\frac{1}{\\frac{2}{3}}",
        	    "\\dfrac{a+b}{c+d}",
        	    "\\tfrac{a+b}{c+d}",
        	    "x^{\\frac{1}{2}}"
        	};
        
        
        String[] tests00 = {
        	    "x^2",
        	    "x_1",
        	    "x_1^2",
        	    "x^2_1",
        	    "x^{12}",
        	    "x^{a+b}",
        	    "x^{a^2}",
        	    "a_{n+1}",
        	    "x^2+y^2=z^2",
        	    "x^\\alpha"
        	};
        
        
        StringBuilder html = new StringBuilder(
                "<html><body>");
        
        for (String test : tests) {
            String svg = renderer.render(test);

            html.append("<p>")
                .append(test)
                .append(": ")
                .append(svg)
                .append("</p>");
        }

        html.append("</body></html>");

        Path output = Path.of("test.html");
        Files.writeString(output, html.toString());

        System.out.println("Written: " + output.toAbsolutePath());
    }
    
    
    public static String testGlyph(MathFont font,String text) {
        MathBox box = font.glyphs(text, RenderStyle.text());
        return SvgWriter.write(box);
    }
}