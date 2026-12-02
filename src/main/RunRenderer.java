package main;

import java.nio.file.Path;
import java.nio.file.Files;

public class RunRenderer {

	public static void main(String[] args) throws Exception {

        MathRender renderer = new MathRender();
        
        
        String[] tests3 = {
        	    "\\sqrt{x}",
        	    "\\sqrt{a+b}",
        	    "\\sqrt[3]{x}",
        	    "\\sqrt[12]{x}",
        	    "\\sqrt[123]{x}",
        	    "\\sqrt[n]{x}",
        	    "\\sqrt[n+1]{x}",
        	    "\\sqrt{\\frac{a}{b}}",
        	    "\\frac{1}{\\sqrt{x}}",
        	    "\\sqrt{1+\\sqrt{x}}",
        	    "x^{\\sqrt{2}}",
        	    "x+\\sqrt{a}+\\sqrt{3}=y"
        	};
        
        String[] tests111 = {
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
        /*
         * est 2: $x^2$

Test 3: $x^\frac{a}{b}$ end.

Test 4: $x^n$ end.

Test 5: $x^\sqrt{b}$ end.
         */
        
        String[] tests = {
        	    "x^2",
        	    "x^{\\frac{a}{b}}",
        	    "x^n",
        	    "x^{\\sqrt{b}}",
        	    "x^{12}",
        	    "x^{a+b}",
        	    "x^{a^2}",
        	    "a_{n+1}",
        	    "x^2+y^2=z^2",
        	    "x^\\alpha"
        	};
        
        
        StringBuilder html = new StringBuilder(
                "<html><body>");
        int num=1;
        for (String test : tests) {
            String svg = renderer.render(test);

            html.append("<p><b>"+num++ +"</b>.&nbsp;")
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