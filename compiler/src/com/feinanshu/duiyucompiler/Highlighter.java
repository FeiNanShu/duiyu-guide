package com.feinanshu.duiyucompiler;

import android.text.Editable;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Highlighter {

    private static final int C_SEG = 0xFF1B64BF;
    private static final int C_TAG = 0xFF4691DC;
    private static final int C_ATTR = 0xFF3A526C;
    private static final int C_STR = 0xFFE61744;
    private static final int C_NUM = 0xFF1B64BF;
    private static final int C_KW = 0xFF7A4BB5;
    private static final int C_CMT = 0xFF8A99A6;
    private static final int C_SEL = 0xFF0B7A6E;

    private static final Pattern P_HEAD = Pattern.compile("^\\[\\[/(file|web|java)\\]\\]$|^\\[\\[(file|web|java):[^\\]]*\\]\\]$");
    private static final Pattern P_TAG = Pattern.compile("</?[a-zA-Z][a-zA-Z0-9-]*");
    private static final Pattern P_ATTR = Pattern.compile("[a-zA-Z-]+(?==)");
    private static final Pattern P_QSTR = Pattern.compile("\"[^\"]*\"");
    private static final Pattern P_SSTR = Pattern.compile("'[^']*'");
    private static final Pattern P_HTML_CMT = Pattern.compile("<!--.*?-->");
    private static final Pattern P_CSS_CMT = Pattern.compile("/\\*.*?\\*/");
    private static final Pattern P_LINE_CMT = Pattern.compile("//.*$");
    private static final Pattern P_NUM = Pattern.compile("\\b\\d+(\\.\\d+)?(px|dp|sp|em|rem|%)?\\b");
    private static final Pattern P_CSS_SEL = Pattern.compile("^[^{}@]*\\{");
    private static final Pattern P_CSS_PROP = Pattern.compile("[-a-zA-Z]+(?=\\s*:)");
    private static final Pattern P_CSS_AT = Pattern.compile("@[a-zA-Z-]+");

    private static final String[] JAVA_KW = {
        "public", "private", "protected", "static", "final", "abstract", "class", "interface", "enum",
        "extends", "implements", "import", "package", "void", "int", "long", "short", "byte", "char",
        "float", "double", "boolean", "String", "new", "return", "if", "else", "for", "while", "do",
        "switch", "case", "default", "break", "continue", "try", "catch", "finally", "throw", "throws",
        "this", "super", "null", "true", "false", "instanceof"
    };

    private static final String[] JS_KW = {
        "function", "var", "let", "const", "if", "else", "for", "while", "do", "return", "new", "this",
        "typeof", "instanceof", "try", "catch", "finally", "throw", "class", "extends",
        "true", "false", "null", "undefined", "document", "window", "console", "native", "Math", "JSON",
        "localStorage", "setTimeout", "setInterval", "alert"
    };

    public static void apply(Editable e) {
        if (e == null) {
            return;
        }
        for (ForegroundColorSpan s : e.getSpans(0, e.length(), ForegroundColorSpan.class)) {
            e.removeSpan(s);
        }
        for (StyleSpan s : e.getSpans(0, e.length(), StyleSpan.class)) {
            e.removeSpan(s);
        }

        String text = e.toString();
        int n = text.length();
        String mode = "";
        String sub = "html";
        int i = 0;
        while (i <= n) {
            int nl = text.indexOf('\n', i);
            int end = nl < 0 ? n : nl;
            String line = text.substring(i, end);
            String t = line.trim();
            if (P_HEAD.matcher(t).matches()) {
                int a = i + line.indexOf("[[");
                int b = i + line.lastIndexOf("]]") + 2;
                mark(e, a, b, C_SEG, true);
                if (t.startsWith("[[/")) {
                    mode = "";
                    sub = "html";
                } else if (t.startsWith("[[java:")) {
                    mode = "java";
                } else {
                    mode = "html";
                    sub = "html";
                }
            } else if (mode.equals("java")) {
                javaLine(e, i, line);
            } else if (mode.equals("html")) {
                sub = htmlLine(e, i, line, sub);
            }
            if (nl < 0) {
                break;
            }
            i = nl + 1;
        }
    }

    private static String htmlLine(Editable e, int base, String line, String sub) {
        String t = line.trim();
        if (sub.equals("css")) {
            if (t.startsWith("</style")) {
                paint(e, base, line, P_TAG, C_TAG, true);
                return "html";
            }
            cssLine(e, base, line);
            return "css";
        }
        if (sub.equals("js")) {
            if (t.startsWith("</script")) {
                paint(e, base, line, P_TAG, C_TAG, true);
                return "html";
            }
            scriptLine(e, base, line, JS_KW);
            return "js";
        }
        paint(e, base, line, P_HTML_CMT, C_CMT, false);
        paint(e, base, line, P_TAG, C_TAG, true);
        paint(e, base, line, P_ATTR, C_ATTR, false);
        paint(e, base, line, P_QSTR, C_STR, false);
        paint(e, base, line, P_SSTR, C_STR, false);
        paint(e, base, line, P_NUM, C_NUM, false);
        if (t.startsWith("<style")) {
            int k = line.indexOf("<style");
            int gt = line.indexOf('>', k);
            if (gt >= 0 && line.indexOf("</style>", k) < 0 && line.substring(gt + 1).trim().length() > 0) {
                cssLine(e, base + gt + 1, line.substring(gt + 1));
            }
            return "css";
        }
        if (t.startsWith("<script")) {
            int k = line.indexOf("<script");
            int gt = line.indexOf('>', k);
            if (gt >= 0 && line.indexOf("</script>", k) < 0 && line.substring(gt + 1).trim().length() > 0) {
                scriptLine(e, base + gt + 1, line.substring(gt + 1), JS_KW);
            }
            return "js";
        }
        return sub;
    }

    private static void cssLine(Editable e, int base, String line) {
        paint(e, base, line, P_CSS_CMT, C_CMT, false);
        paint(e, base, line, P_CSS_AT, C_KW, false);
        Matcher m = P_CSS_SEL.matcher(line);
        if (m.find()) {
            mark(e, base + m.start(), base + m.end() - 1, C_SEL, true);
        }
        paint(e, base, line, P_CSS_PROP, C_ATTR, false);
        paint(e, base, line, P_QSTR, C_STR, false);
        paint(e, base, line, P_SSTR, C_STR, false);
        paint(e, base, line, P_NUM, C_NUM, false);
    }

    private static void javaLine(Editable e, int base, String line) {
        scriptLine(e, base, line, JAVA_KW);
        paint(e, base, line, P_TAG, C_TAG, false);
    }

    private static void scriptLine(Editable e, int base, String line, String[] kws) {
        paint(e, base, line, P_LINE_CMT, C_CMT, false);
        paint(e, base, line, P_CSS_CMT, C_CMT, false);
        paint(e, base, line, P_QSTR, C_STR, false);
        paint(e, base, line, P_SSTR, C_STR, false);
        paint(e, base, line, P_NUM, C_NUM, false);
        for (String k : kws) {
            int from = 0;
            while (true) {
                int p = line.indexOf(k, from);
                if (p < 0) {
                    break;
                }
                int q = p + k.length();
                boolean lb = p == 0 || !Character.isJavaIdentifierPart(line.charAt(p - 1));
                boolean rb = q >= line.length() || !Character.isJavaIdentifierPart(line.charAt(q));
                if (lb && rb) {
                    mark(e, base + p, base + q, C_KW, true);
                }
                from = q;
            }
        }
    }

    private static void paint(Editable e, int base, String line, Pattern p, int color, boolean bold) {
        Matcher m = p.matcher(line);
        while (m.find()) {
            if (m.start() >= m.end()) {
                continue;
            }
            mark(e, base + m.start(), base + m.end(), color, bold);
        }
    }

    private static void mark(Editable e, int a, int b, int color, boolean bold) {
        if (a < 0 || b > e.length() || a >= b) {
            return;
        }
        e.setSpan(new ForegroundColorSpan(color), a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) {
            e.setSpan(new StyleSpan(Typeface.BOLD), a, b, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
}