package main;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import dsb.io5.Misc;


public class MathRender {
	private HashMap commands;
	private final HashMap<String, MathRenderer> renderers = new HashMap<>();
    
    public MathRender() {
    	RenderGlob.config=Misc.qjsonParse(read("config.qjson"));
        RenderGlob.font = new MathFont(RenderGlob.config);
        RenderGlob.symbols = loadSymbols();
        commands = Misc.qjsonParse(read("command-registry.qjson"));
        initCommands();
    }

    private void initCommands() {
        renderers.put("MathFraction", new MathFraction(this));
        renderers.put("MathRadical", new MathRadical(this));
        renderers.put("MathMisc", new MathMisc());
    }

    private HashMap loadSymbols() {
        HashMap map = Misc.qjsonParse(
                read("math-symbols.qjson"));

        map.putAll(Misc.qjsonParse(
                read("supplementary-symbols.qjson")));

        System.out.println("Symbols loaded: " + map.size());

        return map;
    }

    private String read(String filename) {
        try (InputStream in = MathRender.class
                .getResourceAsStream("/mathconfig/" + filename)) {

            if (in == null)
                throw new IllegalArgumentException(
                        "Resource not found: " + filename);

            return new String(in.readAllBytes(),
                    StandardCharsets.UTF_8);

        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
    
    
    
    private String expression;
    private int pos;
    private String atomType;
    private boolean isScript;

    public String render(String expression) {
        this.expression = expression;
        pos = 0;
        isScript=false;
        return SvgWriter.write(scan(RenderStyle.text()));
    }

    private MathBox scan(RenderStyle style) {
        ArrayList<MathBox.Child> children = new ArrayList<>();

        double width = 0;
        double height = 0;
        double depth = 0;

        String previousType = null;

        while (pos < expression.length()) {
            char c = expression.charAt(pos);

            if (Character.isWhitespace(c)) {
                pos++;
                continue;
            }

            if (c == '}') {
                pos++;
                break;
            }

            MathBox box = atom(style);
            
            /** lookahead search for a script **/

            while (pos < expression.length() &&
                   Character.isWhitespace(expression.charAt(pos)))
                pos++;

            if (pos < expression.length() &&
            	    (expression.charAt(pos) == '^' ||
            	     expression.charAt(pos) == '_')) {

            	    boolean previous = isScript;
            	    isScript = true;
            	    box = scripts(box, style);
            	    isScript = previous;
            }
            
            
            
            
            
            

            if ("BIN".equals(atomType) &&
                (previousType == null ||
                 "OPEN".equals(previousType) ||
                 "BIN".equals(previousType) ||
                 "REL".equals(previousType))) {
                atomType = "ORD";
            }

            width += spacing(previousType, atomType, style);

            children.add(new MathBox.Child(box, width, 0));

            width += box.width();
            height = Math.max(height, box.height());
            depth = Math.max(depth, box.depth());

            previousType = atomType;
        }

        return new MathBox(width, height, depth,
                           children, List.of());
    }
    
    private double spacing(String previous,
            String current,
            RenderStyle style) {

if (previous == null)
return 0;

double unit = style.fontSize() / 18.0;

if ("OPEN".equals(previous) || "CLOSE".equals(current))
return 0;

if ("REL".equals(previous) || "REL".equals(current))
return 5 * unit;

if ("BIN".equals(previous) || "BIN".equals(current))
return 4 * unit;

if ("PUNCT".equals(previous))
return 3 * unit;

if ("OP".equals(previous) &&
("ORD".equals(current) || "ALPHA".equals(current)))
return 3 * unit;

return 0;
}
    
    
    
    private MathBox atom(RenderStyle style) {
        char c = expression.charAt(pos++);

        if (c == '{') {
            MathBox box = scan(style);
            atomType = "ORD";
            return box;
        }

        if (c == '\\')
            return command(style);
        
        
        HashMap entry = (HashMap) RenderGlob.symbols.get(String.valueOf(c));

        if (entry != null)
            return symbol(entry, style);

        atomType = classify(c);

        int cp = c == '-' ? 0x2212 : italic(c);

        
        if (isScript)
            style = MathScripts.glyphStyle(cp, style);

        return RenderGlob.font.glyphs(
            new String(Character.toChars(cp)), style);
                

    }
    private MathBox symbol(HashMap symbol, RenderStyle style) {

        atomType = (String) symbol.getOrDefault("atom", "ORD");

        Number unicode = (Number) symbol.get("unicode");

        if (unicode != null) {

            int cp = unicode.intValue();
            String text = new String(Character.toChars(cp));

            if (isScript)
                style = MathScripts.glyphStyle(cp, style);

            Number scale = (Number) symbol.get("scale");

            if (scale == null)
                return RenderGlob.font.glyphs(text, style);

            double s = scale.doubleValue();

            RenderStyle scaled = new RenderStyle(
                    style.fontSize() * s,
                    style.ruleThickness() * s,
                    style.gap() * s,
                    style.displayStyle());

            MathBox box = RenderGlob.font.glyphs(text, scaled);

            double dy = -style.fontSize() * 0.25 * (1 - s);

            return new MathBox(
                    box.width(),
                    Math.max(0, box.height() - dy),
                    Math.max(0, box.depth() + dy),
                    List.of(new MathBox.Child(box, 0, dy)),
                    List.of());
        }

        String text = (String) symbol.get("text");

        if (text != null)
            return RenderGlob.font.glyphs(text, style);

        throw new IllegalArgumentException(
                "Cannot render symbol: " + symbol);
    }
    private MathBox command(RenderStyle style) {
        pos--; // atom() has already consumed the backslash
        String name = readCommand();
        HashMap entry = (HashMap) commands.get(name);
        if (entry != null) {
            String handler = (String) entry.get("handler");
            MathRenderer renderer = renderers.get(handler);
            if (renderer == null)
                throw new IllegalArgumentException("Unknown handler: " + handler);
            Object[] args = collectArgs(name, entry);
            MathBox box = renderer.exec(name, args, style);
            atomType = (String) entry.getOrDefault("atom", "ORD");
            return box;
        }

        HashMap symbol = (HashMap) RenderGlob.symbols.get(name);

        if (symbol == null)
            throw new IllegalArgumentException(
                    "Unknown command: " + name);
        
        return symbol(symbol, style);
        
        
   /*     
        atomType = (String) symbol.getOrDefault("atom", "ORD");
        
        Number unicode = (Number) symbol.get("unicode");

        if (unicode != null) {
            String text = new String(
                    Character.toChars(unicode.intValue()));

            Number scale = (Number) symbol.get("scale");

            if (scale == null)
                return Glob.font.glyphs(text, style);

            double s = scale.doubleValue();

            RenderStyle scaled = new RenderStyle(
                    style.fontSize() * s,
                    style.ruleThickness() * s,
                    style.gap() * s,
                    style.displayStyle());

            MathBox box = Glob.font.glyphs(text, scaled);

            double dy = -style.fontSize() * 0.25 * (1 - s);

            return new MathBox(
                    box.width(),
                    Math.max(0, box.height() - dy),
                    Math.max(0, box.depth() + dy),
                    List.of(new MathBox.Child(box, 0, dy)),
                    List.of());
        }

        String text = (String) symbol.get("text");

        if (text != null)
            return Glob.font.glyphs(text, style);

        throw new IllegalArgumentException(
                "Cannot render command: " + name);
                
                
  */
    }

    private Object[] collectArgs(String name, HashMap entry) {
        ArrayList<Object> args = new ArrayList<>();
        if (entry.get("args") instanceof List kinds) {
            for (Object kind : kinds) {
                int saved = pos;
                skipSpace();
                switch ((String) kind) {
                    case "math", "text", "token" -> args.add(readToken(true));
                    case "delimiter" -> args.add(readToken(false));
                    case "optional-math", "optional-text", "optional-options" -> {
                        if (pos < expression.length() && expression.charAt(pos) == '[')
                            args.add(readGroup('[', ']'));
                        else {
                            pos = saved;
                            args.add(null);
                        }
                    }
                    case "star" -> {
                        pos = saved;
                        boolean star = pos < expression.length() && expression.charAt(pos) == '*';
                        if (star) pos++;
                        args.add(star);
                    }
                    case "group" -> args.add(readGroup('{', '}'));
                    default -> throw new IllegalArgumentException("Unknown argument type: " + kind);
                }
            }
        }
        if (entry.get("body") != null) {
            if (!"until".equals(entry.get("body")) || !(entry.get("until") instanceof String end))
                throw new IllegalArgumentException("Unsupported body specification: " + name);
            args.add(readBody(name, end.startsWith("\\") ? end : "\\" + end));
            if ("token".equals(entry.get("closing")))
                args.add(readToken(false));
            else if (entry.get("closing") != null)
                throw new IllegalArgumentException("Unsupported closing argument: " + name);
        }
        return args.toArray();
    }

    private void skipSpace() {
        while (pos < expression.length()) {
            char c = expression.charAt(pos);
            if (Character.isWhitespace(c)) pos++;
            else if (c == '%') {
                while (pos < expression.length() && expression.charAt(pos) != '\n') pos++;
            } else break;
        }
    }

    private String readCommand() {
        int start = pos++;
        if (pos == expression.length())
            throw new IllegalArgumentException("Incomplete command");
        int cp = expression.codePointAt(pos);
        if (Character.isLetter(cp) || cp == '@') {
            while (pos < expression.length()) {
                cp = expression.codePointAt(pos);
                if (!Character.isLetter(cp) && cp != '@') break;
                pos += Character.charCount(cp);
            }
        } else pos += Character.charCount(cp);
        return expression.substring(start, pos);
    }

    private String readToken(boolean allowGroup) {
        skipSpace();
        if (pos == expression.length())
            throw new IllegalArgumentException("Missing argument");
        char c = expression.charAt(pos);
        if (allowGroup && c == '{') return readGroup('{', '}');
        if (c == '\\') return readCommand();
        int start = pos;
        pos += Character.charCount(expression.codePointAt(pos));
        return expression.substring(start, pos);
    }

    private String readGroup(char open, char close) {
        if (pos == expression.length() || expression.charAt(pos++) != open)
            throw new IllegalArgumentException("Expected " + open);
        StringBuilder out = new StringBuilder();
        int depth = 1, brace = 0;
        while (pos < expression.length()) {
            char c = expression.charAt(pos);
            if (c == '\\') { out.append(readCommand()); continue; }
            if (c == '%') {
                while (pos < expression.length() && expression.charAt(pos) != '\n') pos++;
                if (pos < expression.length()) pos++;
                continue;
            }
            pos++;
            if (open == '[' && c == '{') brace++;
            else if (open == '[' && c == '}' && brace > 0) brace--;
            else if (brace == 0 && c == open) depth++;
            else if (brace == 0 && c == close && --depth == 0) return out.toString();
            out.append(c);
        }
        throw new IllegalArgumentException("Unclosed group: " + open);
    }

    private String readBody(String open, String close) {
        StringBuilder out = new StringBuilder();
        int pair = 1, brace = 0;
        while (pos < expression.length()) {
            char c = expression.charAt(pos);
            if (c == '\\') {
                String name = readCommand();
                if (brace == 0) {
                    if (name.equals(open)) pair++;
                    else if (name.equals(close) && --pair == 0) return out.toString();
                }
                out.append(name);
            } else if (c == '%') {
                while (pos < expression.length() && expression.charAt(pos) != '\n') pos++;
                if (pos < expression.length()) pos++;
            } else {
                pos++;
                if (c == '{') brace++;
                else if (c == '}') {
                    if (brace == 0) throw new IllegalArgumentException("Missing " + close);
                    brace--;
                }
                out.append(c);
            }
        }
        throw new IllegalArgumentException("Missing " + close);
    }

    private MathBox row(ArrayList<MathBox> boxes) {
        ArrayList<MathBox.Child> children = new ArrayList<>();

        double width = 0;
        double height = 0;
        double depth = 0;

        for (MathBox box : boxes) {
            children.add(new MathBox.Child(box, width, 0));

            width += box.width();
            height = Math.max(height, box.height());
            depth = Math.max(depth, box.depth());
        }

        return new MathBox(width, height, depth,
                children, List.of());
    }
    
    
    
    private int italic(int cp) {
        if (cp == 'h')
            return 0x210E;

        if (cp >= 'a' && cp <= 'z')
            return 0x1D44E + cp - 'a';

        if (cp >= 'A' && cp <= 'Z')
            return 0x1D434 + cp - 'A';

        return cp;
    }
    
    private String classify(char c) {
        if (Character.isLetter(c))
            return "ALPHA";

        return switch (c) {
            case '+', '-', '−', '*', '×', '÷' -> "BIN";
            case '=', '<', '>', '≤', '≥', '≠' -> "REL";
            case '(', '[' -> "OPEN";
            case ')', ']' -> "CLOSE";
            case ',', ';' -> "PUNCT";
            default -> "ORD";
        };
    }
    
    
    
    private MathBox scripts(MathBox base, RenderStyle style) {

        MathBox sup = null;
        MathBox sub = null;

        String baseType = atomType;

        while (pos < expression.length()) {

            char c = expression.charAt(pos);

            if (Character.isWhitespace(c)) {
                pos++;
                continue;
            }

            if (c != '^' && c != '_')
                break;

            pos++;

            while (pos < expression.length() &&
                   Character.isWhitespace(expression.charAt(pos)))
                pos++;

            if (pos == expression.length())
                throw new IllegalArgumentException("Missing script");

            if (c == '^')
                sup = atom(style.script());
            else
                sub = atom(style.script());
        }

        atomType = baseType;

        if (sup == null && sub == null)
            return base;

        return MathScripts.layout(base, sup, sub, style);
    }
    
    public MathBox renderBox(String expression, RenderStyle style) {

        String savedExpression = this.expression;
        int savedPos = pos;
        String savedAtomType = atomType;
        boolean savedIsScript = isScript;

        try {
            this.expression = expression;
            pos = 0;
            atomType = null;

            return scan(style);

        } finally {
            this.expression = savedExpression;
            pos = savedPos;
            atomType = savedAtomType;
            isScript = savedIsScript;
        }
    }
    public boolean isKnownCommand(String name) {
        return commands.containsKey(name)
            || RenderGlob.symbols.containsKey(name);
    }
}