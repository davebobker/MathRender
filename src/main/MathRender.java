package main;

import java.util.*;

public class MathRender {
    public boolean DEBUG = false;
    private final HashMap commandIndex, symbols, alphabets;
    private final MathText text;
    String alphabet = "default";
    private final HashMap<String, MathRenderer> renderers = new HashMap<>();

    public MathRender(HashMap glob) {
        this.commandIndex = (HashMap) glob.get("commandIndex");
        this.symbols = (HashMap) glob.get("symbols");
        this.alphabets = (HashMap) glob.get("alphabets");
        this.text = new MathText(glob);
        text.owner = this;
        initCommands();
    }

    MathText text() { return text; }

    double parameter(String key, double fallback) {
        return text.parameter(text.fontName(alphabet), key, fallback);
    }

    RenderStyle script(RenderStyle style) {
        return style.script(parameter("scriptScale", .72));
    }

    private void initCommands() {
        renderers.put("MathFraction", new MathFraction(this));
        renderers.put("MathRadical", new MathRadical(this));
        renderers.put("MathMisc", new MathMisc(this));
        renderers.put("MathText", text);
        renderers.put("MathAlign", new MathAlign(this));
        renderers.put("MathMatrix", new MathMatrix(this));
    }

    private String expression;
    private int pos;
    private String atomType;
    private boolean isScript;
    private boolean operatorLimits;
    private boolean integral;

    public String render(String expression) {
        return render(expression, RenderStyle.text());
    }

    public String render(String expression, RenderStyle style) {
        this.expression = expression;
        text.setOuterStyle(style);
        pos = 0;
        isScript = false;
        alphabet = "default";
        atomType = null;
        operatorLimits = false;
        integral = false;
        return SvgWriter.write(scan(style), DEBUG);
    }

    /** Render a complete mathematical environment supplied by the document scanner. */
    public String renderEnvironment(String name, String body) {
        String command = name.startsWith("\\") ? name : "\\" + name;
        Map index = commandIndex;
        Object found = index == null ? null : index.get(command);
        if (!(found instanceof Map entry))
            throw new IllegalArgumentException("Unknown math environment: " + name);
        if (entry.get("math") instanceof Map math) entry = math;
        MathRenderer renderer = renderers.get(entry.get("handler"));
        if (renderer == null || !isEnvironmentBody(entry.get("body")))
            throw new IllegalArgumentException("Unknown math environment handler: " + name);
        RenderStyle style = RenderStyle.display();
        text.setOuterStyle(style);
        alphabet = "default";
        isScript = false;
        atomType = null;
        operatorLimits = false;
        integral = false;
        return SvgWriter.write(renderer.exec(command, new Object[]{body}, style), DEBUG);
    }

    // Each scan operates on one complete math list. Find generalized fractions
    // before rendering either operand, so both receive the correct child style.
    private MathBox infixFraction(RenderStyle style) {
        int start = pos;
        String op = null, numerator = null, denominator = null, left = null, right = null;
        int rightStart = -1, pairs = 0;
        try {
            while (pos < expression.length()) {
                char c = expression.charAt(pos);
                if (c == '{') { readGroup('{', '}'); continue; }
                if (c == '%') { skipSpace(); continue; }
                if (c != '\\') { pos++; continue; }
                int at = pos;
                String name = readCommand();
                if (name.equals("\\begin")) { readEnvironment(readEnvironmentName()); continue; }
                if (name.equals("\\left")) { pairs++; readToken(false); continue; }
                if (name.equals("\\right")) { pairs--; readToken(false); continue; }
                if (pairs != 0 || !Set.of("\\over", "\\atop", "\\choose", "\\atopwithdelims").contains(name)) continue;
                if (op != null) throw new IllegalArgumentException("Multiple infix fractions in one math group");
                HashMap index = commandIndex;
                Object row = index == null ? null : index.get(name);
                if (!(row instanceof Map entry) || !"MathFraction".equals(entry.get("handler")))
                    throw new IllegalArgumentException("Missing infix fraction registry entry: " + name);
                op = name;
                numerator = expression.substring(start, at);
                if (name.equals("\\atopwithdelims")) { left = readToken(false); right = readToken(false); }
                rightStart = pos;
            }
            if (op == null) return null;
            denominator = expression.substring(rightStart, pos);
            return renderers.get("MathFraction").exec(op, new Object[]{numerator, denominator, left, right}, style);
        } finally { pos = start; }
    }

    private MathBox scan(RenderStyle style) {
        double axis = text.mathConstant("axisHeight", style, .25);
        MathBox fraction = infixFraction(style);
        if (fraction != null) { pos = expression.length(); atomType = "ORD"; return rebase(fraction, axis); }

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

            if (c == '\\') {
                int saved = pos;
                String directive = readCommand();
                if (directive.equals("\\displaystyle") || directive.equals("\\textstyle")) {
                    style = new RenderStyle(style.fontSize(), style.ruleThickness(), style.gap(), directive.equals("\\displaystyle"), style.cramped());
                    continue;
                }
                if (directive.equals("\\bf")) {
                    alphabet = "\\mathbf";
                    continue;
                }
                pos = saved;
            }
            operatorLimits = false;
            integral = false;
            MathBox box = atom(style);
            boolean limits = "OP".equals(atomType) && operatorLimits && style.displayStyle();
            skipSpace();
            if ("OP".equals(atomType) && pos < expression.length() && expression.charAt(pos) == '\\') {
                int saved = pos;
                String modifier = readCommand();
                switch (modifier) {
                    case "\\limits" -> limits = true;
                    case "\\nolimits" -> limits = false;
                    case "\\displaylimits" -> limits = style.displayStyle();
                    default -> pos = saved;
                }
            }
            
            /** lookahead search for a script **/

            while (pos < expression.length() &&
                   Character.isWhitespace(expression.charAt(pos)))
                pos++;

            if (pos < expression.length() &&
            	    (expression.charAt(pos) == '^' ||
            	     expression.charAt(pos) == '_')) {

            	    boolean previous = isScript;
            	    isScript = true;
            	    box = scripts(box, style, limits);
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

            double dy = box.axis() - axis;
            children.add(new MathBox.Child(box, width, dy));

            width += box.width();
            height = Math.max(height, box.height()-dy);
            depth = Math.max(depth, box.depth()+dy);

            previousType = atomType;
        }

        return new MathBox(width, height, depth, axis,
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
            pos--;
            MathBox box = renderBox(readGroup('{', '}'), style);
            atomType = "ORD";
            return box;
        }

        if (c == '\\')
            return command(style);

        HashMap entry = symbols == null ? null : (HashMap) symbols.get(String.valueOf(c));

        if (entry != null)
            return symbol(entry, style);

        atomType = classify(c);

        int cp = c == '-' ? 0x2212 : c;
        if (Character.isHighSurrogate(c) && pos < expression.length()
                && Character.isLowSurrogate(expression.charAt(pos)))
            cp = Character.toCodePoint(c, expression.charAt(pos++));
        cp = text.map(cp, alphabet);

        if (isScript)
            style = MathScripts.glyphStyle(cp, style, parameter("scriptNumeralScale", 1));

        return text.glyphs(new String(Character.toChars(cp)), style, alphabet);

    }
    private MathBox symbol(HashMap symbol, RenderStyle style) {

        atomType = (String) symbol.getOrDefault("atom", "ORD");

        Number space = (Number) symbol.get("space");
        if (space != null)
            return new MathBox(space.doubleValue() * style.fontSize(),
                    0, 0, text.mathConstant("axisHeight", style, .25), List.of(), List.of());

        Number unicode = (Number) symbol.get("unicode");

        if (unicode != null) {

            int cp = this.text.map(unicode.intValue(), alphabet);
            if ("OP".equals(atomType)) {
                // Integral operators default to side scripts; registry can override.
                integral = cp >= 0x222B && cp <= 0x2233 || cp >= 0x2A0B && cp <= 0x2A1C;
                operatorLimits = !integral;
                if (symbol.get("limits") instanceof Number n) operatorLimits = n.intValue() != 0;
                if (style.displayStyle()) return this.text.displayOperator(cp, style);
            }
            String text = new String(Character.toChars(cp));

            if (isScript)
                style = MathScripts.glyphStyle(cp, style, parameter("scriptNumeralScale", 1));

            Number scale = (Number) symbol.get("scale");

            if (scale == null)
                return this.text.glyphs(text, style, alphabet);

            double s = scale.doubleValue();

            RenderStyle scaled = new RenderStyle(
                    style.fontSize() * s,
                    style.ruleThickness() * s,
                    style.gap() * s,
                    style.displayStyle(),
                    style.cramped());

            MathBox box = this.text.glyphs(text, scaled, alphabet);

            double axis = this.text.mathConstant("axisHeight", style, .25);
            double dy = box.axis() - axis;

            return new MathBox(
                    box.width(),
                    Math.max(0, box.height() - dy),
                    Math.max(0, box.depth() + dy), axis,
                    List.of(new MathBox.Child(box, 0, dy)),
                    List.of());
        }

        String text = (String) symbol.get("text");

        if (text != null) {
            atomType = "OP";
            operatorLimits = Set.of("lim", "lim sup", "lim inf", "max", "min", "sup", "inf", "det", "gcd", "Pr").contains(text);
            if (symbol.get("limits") instanceof Number n) operatorLimits = n.intValue() != 0;
            return this.text.glyphs(text, style, "default");
        }

        throw new IllegalArgumentException(
                "Cannot render symbol: " + symbol);
    }
    private MathBox command(RenderStyle style) {
        pos--; // atom() has already consumed the backslash
        String name = readCommand();
        boolean environment = name.equals("\\begin");
        if (environment) name = "\\" + readEnvironmentName();
        HashMap commands = commandIndex;
        HashMap entry = commands == null ? null : (HashMap) commands.get(name);
        if (entry != null && ("MACRO".equals(String.valueOf(entry.get("type")))
                || "TODO".equals(String.valueOf(entry.get("type")))))
            throw new IllegalArgumentException("Unknown command: " + name);
        if (entry == null && alphabets != null && alphabets.containsKey(name)) {
            String arg = readToken(true);
            String saved = alphabet;
            try {
                alphabet = name;
                MathBox box = renderBox(arg, style);
                atomType = "ORD";
                return box;
            } finally { alphabet = saved; }
        }
        if (entry != null && entry.get("math") instanceof HashMap)
            entry = (HashMap) entry.get("math");

        HashMap symbol = entry == null && symbols != null ? (HashMap) symbols.get(name) : null;
        if (symbol != null && symbol.get("space") instanceof Number)
            return symbol(symbol, style);

        if (environment && (entry == null || !isEnvironmentBody(entry.get("body"))))
            throw new IllegalArgumentException("Unknown math environment: " + name);
        if (entry != null && entry.get("handler") != null) {
            String handler = (String) entry.get("handler");
            MathRenderer renderer = renderers.get(handler);
            if (renderer == null)
                throw new IllegalArgumentException("Unknown handler: " + handler);
            Object[] args = collectArgs(name, entry, environment);
            MathBox box = renderer.exec(name, args, style);
            atomType = (String) entry.getOrDefault("atom", "ORD");
            return box;
        }

        if (symbol == null && entry != null && entry.get("handler") == null) {
            String type = String.valueOf(entry.get("type"));
            if ("SYMBOL".equals(type)
                    || entry.get("unicode") instanceof Number
                    || entry.get("text") instanceof String
                    || entry.get("space") instanceof Number)
                symbol = entry;
        }
        if (symbol == null)
            throw new IllegalArgumentException(
                    "Unknown command: " + name);

        return symbol(symbol, style);

    }

    private Object[] collectArgs(String name, HashMap entry, boolean environment) {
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
        if (environment) {
            args.add(readEnvironment(name.substring(1)));
        } else if (entry.get("body") != null) {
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

    private static boolean isEnvironmentBody(Object body) {
        return "math".equals(body) || "environment".equals(body);
    }

    private String readEnvironmentName() {
        skipSpace();
        return readGroup('{', '}').trim();
    }

    private String readEnvironment(String name) {
        Deque<String> stack = new ArrayDeque<>();
        stack.push(name);
        int start = pos;
        while (pos < expression.length()) {
            char c = expression.charAt(pos);
            if (c == '%') { skipSpace(); continue; }
            if (c != '\\') { pos++; continue; }
            int at = pos;
            String token = readCommand();
            if (token.equals("\\begin")) stack.push(readEnvironmentName());
            else if (token.equals("\\end")) {
                String end = readEnvironmentName();
                if (!stack.pop().equals(end))
                    throw new IllegalArgumentException("Mismatched environment: " + end);
                if (stack.isEmpty()) return expression.substring(start, at);
            }
        }
        throw new IllegalArgumentException("Unclosed environment: " + name);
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

    private MathBox rebase(MathBox box, double axis) {
        double dy = box.axis() - axis;
        if (dy == 0) return box;
        return new MathBox(box.width(), Math.max(0, box.height()-dy),
                Math.max(0, box.depth()+dy), axis,
                List.of(new MathBox.Child(box,0,dy)), List.of());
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

    private MathBox scripts(MathBox base, RenderStyle style, boolean limits) {

        MathBox sup = null;
        MathBox sub = null;

        String baseType = atomType;
        boolean baseIntegral = integral;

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
                sup = atom(style.superscript(parameter("scriptScale", .72)));
            else
                sub = atom(style.subscript(parameter("scriptScale", .72)));
        }

        atomType = baseType;

        if (sup == null && sub == null)
            return base;

        return limits ? MathScripts.limits(base, sup, sub, style, text) : MathScripts.layout(base, sup, sub, style, this, baseIntegral);
    }
    
    public MathBox renderBox(String expression, RenderStyle style) {

        String savedExpression = this.expression;
        int savedPos = pos;
        String savedAtomType = atomType;
        boolean savedIsScript = isScript;
        boolean savedLimits = operatorLimits;
        boolean savedIntegral = integral;
        String savedAlphabet = alphabet;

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
            operatorLimits = savedLimits;
            integral = savedIntegral;
            alphabet = savedAlphabet;
        }
    }
    public boolean isKnownCommand(String name) {
        if (Set.of("\\displaystyle", "\\textstyle", "\\limits", "\\nolimits", "\\displaylimits").contains(name))
            return true;
        HashMap commands = commandIndex;
        Object found = commands == null ? null : commands.get(name);
        if (found instanceof HashMap entry) {
            if (entry.get("math") instanceof HashMap math) entry = math;
            String type = String.valueOf(entry.get("type"));
            if ("MACRO".equals(type) || "TODO".equals(type)) return false;
            Object handler = entry.get("handler");
            if (handler instanceof String text && !text.isBlank() && renderers.containsKey(text))
                return true;
            return "SYMBOL".equals(type) || entry.get("unicode") != null || entry.get("text") != null;
        }
        if (symbols != null && symbols.containsKey(name)) return true;
        return alphabets != null && alphabets.containsKey(name);
    }
}