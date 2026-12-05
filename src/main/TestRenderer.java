package main;

import java.nio.file.Path;
import java.util.HashMap;

import dsb.io5.Misc;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class TestRenderer {
	
	
	static String TESTSTR =
		    "\\begin{bmatrix}"
		    + "\\dfrac{1}{2}&\\dfrac{2}{3}\\\\"
		    + "\\sqrt{5}&\\sqrt{3}"
		    + "\\end{bmatrix}";
	
	static String TESTSTR4 =
		    "A=\\begin{bmatrix}"
		    + "\\dfrac{1}{2}&\\sqrt{3}\\\\"
		    + "\\sqrt{5}&\\dfrac{2}{3}"
		    + "\\end{bmatrix};"
		    + "\\dfrac{1}{2}=\\dfrac{2}{4}+\\sqrt{5}";
	
	static String TESTSTR5 =
		    "\\begin{matrix}a&b\\\\c&d\\end{matrix};"
		    + "\\begin{pmatrix}a&b\\\\c&d\\end{pmatrix};"
		    + "\\begin{bmatrix}a&b\\\\c&d\\end{bmatrix};"
		    + "\\begin{Bmatrix}a&b\\\\c&d\\end{Bmatrix};"
		    + "\\begin{vmatrix}a&b\\\\c&d\\end{vmatrix};"
		    + "\\begin{Vmatrix}a&b\\\\c&d\\end{Vmatrix};"
		    + "f(x)=\\begin{cases}x^2&x>0\\\\0&x=0\\\\-x^2&x<0\\end{cases}";	static String TESTSTR0="x=2\\mbox{ or }x=3;x=2\\text{ or }x=3;x^2>0\\text{ for all non-zero }x;x_{\\mbox{max}};x_{\\text{max}};\\frac{\\text{distance}}{\\text{time}};x=0\\text{ if }y=1;\\text{There are 123 solutions};\\text{This is \\textbf{bold}};\\text{This is \\textit{italic}};\\text{50\\% of the total}";
	static String TESTSTR1="\\left(x+1\\right);\\left(\\dfrac{a}{b}\\right);\\left(\\frac{\\frac{a}{b}}{\\frac{c}{d}}\\right);\\left[\\frac{x+1}{x-1}\\right];\\left\\{\\frac{a}{b}\\right\\};\\left|\\frac{x}{y}\\right|;\\left\\|\\frac{x}{y}\\right\\|;\\left\\langle\\frac{a}{b}\\right\\rangle;\\left(\\left[\\frac{a}{b}\\right]+1\\right);\\left.\\frac{dy}{dx}\\right|_{x=0};\\left(0,1\\right];\\left\\lfloor\\frac{x}{2}\\right\\rfloor";
	public static void main(String[] args)  {
		try {
			HashMap glob=load();
	
			String html = run(glob);
			
			html="<html><body style='padding-top:20px;padding-left:20px'>" +
					html +
					"</body></html>";
		   Path output = Path.of("test.html");
		   Files.writeString(output, html);

		   System.out.println("Written: " + output.toAbsolutePath());
			
		}
		catch(Exception ex) {
			ex.printStackTrace();
		}
	}

   private static  String run(HashMap glob) throws Exception {
	   	MathRender renderer = new MathRender(glob);
	   	renderer.DEBUG=false;
	   	
	   	
	    int num=1;
	    String[] tests=TESTSTR.split(";");
	    StringBuilder sb=new StringBuilder();
	    for (String test : tests) {
	        String svg = renderer.render(test);
	
	        sb.append("<p><b>"+num++ +"</b>.&nbsp;")
	            .append(test)
	            .append(": ")
	            .append(svg)
	            .append("</p>");
	    }
	
	    
	    return sb.toString();

 
}



    
    private static HashMap load() throws Exception{
    	HashMap glob=new HashMap();
    	
        // Locate appdata directory
        Path appDir = Path.of(Misc.appDir("LatexToHtml").toString());
        Path processLog = appDir.resolve("process.log");
        StringBuilder trace = new StringBuilder();
        Path settings = appDir.resolve("settings.qjson");
        String line = "loading " + settings;
        append(line);
        trace.append(line).append('\n');
        Files.writeString(processLog, trace.toString());
        HashMap pointer = Misc.qjsonParse(
            Files.readString(settings)
        );
        Path dataDir = Path.of((String) pointer.get("dataDir"));

        // Load configuration and registries
        String[][] registries = {
            {"config",       "config.qjson"},
            {"symbols",      "latex-symbols.qjson"},
            {"alphabets",    "math-alphabets.qjson"},
            {"commandIndex", "latex-registry.qjson"},
            {"definitions",  "latex-definitions.qjson"}
        };

        for (String[] r : registries) {
            Path file = dataDir.resolve(r[1]);
            line = "loading " + file;
            append(line);
            trace.append(line).append('\n');
            Files.writeString(processLog, trace.toString());
            glob.put(r[0], Misc.qjsonParse(
                Files.readString(file)
            ));
        }

        // Load all extracted fonts
        HashMap fonts = new HashMap();

        File dir = dataDir.resolve("fonts/qjson").toFile();
        line = "loading " + dir.toPath();
        append(line);
        trace.append(line).append('\n');
        Files.writeString(processLog, trace.toString());

        for (File file : dir.listFiles()) {
            String name = file.getName();
            if (!file.isFile() || !name.endsWith(".qjson")) continue;

            line = "loading " + file.toPath();
            append(line);
            trace.append(line).append('\n');
            Files.writeString(processLog, trace.toString());
            name = name.substring(0, name.length() - 6);
            String text = new String(Files.readAllBytes(file.toPath()),
                                     StandardCharsets.UTF_8);
            HashMap font = Misc.qjsonParse(text);
            Path parameterFile = dataDir.resolve("fonts/parameters").resolve(name + ".qjson");
            HashMap parameters = new HashMap();
            if (Files.exists(parameterFile)) {
                line = "loading " + parameterFile;
                append(line);
                trace.append(line).append('\n');
                Files.writeString(processLog, trace.toString());
                parameters = Misc.qjsonParse(Files.readString(parameterFile));
            }
            font.put("parameters", parameters);
            fonts.put(name, font);
        }

        glob.put("fonts", fonts);
        
        return glob;

    }
    
    private static void append(String line) {
    	//System.out.println(line);
    	
    }
    
}