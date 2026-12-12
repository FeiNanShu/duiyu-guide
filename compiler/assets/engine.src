package com.feinanshu.duiyucompiler;

import android.app.Activity;
import android.content.res.ColorStateList;
import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;
import android.util.Log;
import android.graphics.Color;
import android.graphics.drawable.StateListDrawable;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.TypefaceSpan;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Engine {

    public interface Nav {
        void go(String page);
    }

    public static class Node {
        public String tag = "root";
        public final Map<String, String> attrs = new LinkedHashMap<>();
        public final List<Node> kids = new ArrayList<>();
        public final StringBuilder text = new StringBuilder();
        public Node parent;
    }

    public static class Rule {
        public String sel = "";
        public final Map<String, String> props = new LinkedHashMap<>();
    }

    public static class Seg {
        public String name = "";
        public Node root = new Node();
        public final List<Rule> rules = new ArrayList<>();
        public String script = "";
        public int views = 0;
        public boolean web = false;
        public boolean jfile = false;
        public String raw = "";
    }

    public static class Result {
        public final List<Seg> segs = new ArrayList<>();
        public final List<String> errors = new ArrayList<>();
    }

    public static class Style {
        public int color = 0xFF000000;
        public float fontSize = 15f;
        public boolean bold = false;
        public boolean italic = false;
        public boolean mono = false;
        public boolean underline = false;
        public int bgColor = 0;
        public int borderW = 0;
        public int borderColor = 0xFFCCCCCC;
        public int borderLeftW = 0;
        public int radius = 0;
        public int padL, padT, padR, padB;
        public int marginTop = 0;
        public int marginBottom = 0;
        public int gravity = -1;
        public float lineSpacing = 0f;
        public int stateColor = 0;
        public int stateBg = 0;
    }

    public static int dp(Activity a, float v) {
        return (int) (v * a.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static Result parse(String src) {
        Result r = new Result();
        Seg cur = null;
        StringBuilder body = new StringBuilder();
        String[] lines = src.split("\n");
        for (String line : lines) {
            String t = line.trim();
            if ((t.startsWith("[[web:") || t.startsWith("[[file:")) && t.endsWith("]]")) {
                boolean isWeb = t.startsWith("[[web:");
                int off = isWeb ? 6 : 7;
                if (cur != null) {
                    r.errors.add("上一段没有收尾：" + cur.name);
                    finishSeg(cur, body.toString());
                    r.segs.add(cur);
                    body = new StringBuilder();
                }
                cur = new Seg();
                cur.web = isWeb;
                cur.name = t.substring(off, t.length() - 2).trim();
                if (!isWeb && cur.name.endsWith(":java")) {
                    cur.jfile = true;
                    cur.name = cur.name.substring(0, cur.name.length() - 5).trim();
                }
                if (cur.name.length() == 0) {
                    r.errors.add("段名为空");
                }
            } else if (cur != null && ((cur.web && t.equals("[[/web]]")) || (!cur.web && t.equals("[[/file]]")))) {
                if (!cur.jfile) {
                    finishSeg(cur, body.toString());
                    r.segs.add(cur);
                }
                cur = null;
                body = new StringBuilder();
            } else if (cur != null) {
                body.append(line).append('\n');
            }
        }
        if (cur != null) {
            r.errors.add("最后一段没有收尾：" + cur.name);
            finishSeg(cur, body.toString());
            r.segs.add(cur);
        }
        if (r.segs.isEmpty()) {
            r.errors.add("一个段都没有，检查 [[file:名字]] 或 [[web:名字]]");
        }
        return r;
    }

    private static void finishSeg(Seg s, String body) {
        if (s.web) {
            s.raw = body;
            return;
        }
        String b = body;
        int a1 = b.indexOf("<style>");
        int a2 = b.indexOf("</style>");
        if (a1 >= 0 && a2 > a1) {
            parseCss(b.substring(a1 + 7, a2), s.rules);
            b = b.substring(0, a1) + b.substring(a2 + 8);
        }
        int b1 = b.indexOf("<script>");
        int b2 = b.indexOf("</script>");
        if (b1 >= 0 && b2 > b1) {
            s.script = b.substring(b1 + 8, b2);
            b = b.substring(0, b1) + b.substring(b2 + 9);
        }
        s.root = parseMarkup(b);
    }

    private static boolean voidTag(String t) {
        return t.equals("br") || t.equals("hr") || t.equals("img") || t.equals("input")
                || t.equals("meta") || t.equals("link");
    }

    private static Node parseMarkup(String s) {
        Node root = new Node();
        ArrayList<Node> stack = new ArrayList<Node>();
        stack.add(root);
        int i = 0;
        while (i < s.length()) {
            int lt = s.indexOf('<', i);
            if (lt < 0) {
                addText(stack.get(stack.size() - 1), s.substring(i));
                break;
            }
            if (lt > i) {
                addText(stack.get(stack.size() - 1), s.substring(i, lt));
            }
            int gt = s.indexOf('>', lt);
            if (gt < 0) {
                break;
            }
            String inner = s.substring(lt + 1, gt).trim();
            if (inner.startsWith("!")) {
                i = gt + 1;
                continue;
            }
            if (inner.startsWith("/")) {
                if (stack.size() > 1) {
                    stack.remove(stack.size() - 1);
                }
            } else if (inner.length() > 0) {
                boolean selfClose = inner.endsWith("/");
                if (selfClose) {
                    inner = inner.substring(0, inner.length() - 1).trim();
                }
                Node n = new Node();
                int sp = inner.indexOf(' ');
                if (sp < 0) {
                    n.tag = inner.toLowerCase();
                } else {
                    n.tag = inner.substring(0, sp).toLowerCase();
                    parseAttrs(inner.substring(sp + 1), n);
                }
                Node parent = stack.get(stack.size() - 1);
                n.parent = parent;
                parent.kids.add(n);
                if (!selfClose && !voidTag(n.tag)) {
                    stack.add(n);
                }
            }
            i = gt + 1;
        }
        return root;
    }

    private static void addText(Node parent, String raw) {
        if (raw == null) {
            return;
        }
        Node n = new Node();
        n.tag = "#text";
        n.text.append(raw);
        n.parent = parent;
        parent.kids.add(n);
    }

    private static void parseAttrs(String s, Node n) {
        int i = 0;
        while (i < s.length()) {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
            int eq = s.indexOf('=', i);
            if (eq < 0) {
                break;
            }
            String key = s.substring(i, eq).trim();
            int q = eq + 1;
            while (q < s.length() && Character.isWhitespace(s.charAt(q))) {
                q++;
            }
            String val;
            if (q < s.length() && (s.charAt(q) == '"' || s.charAt(q) == '\'')) {
                char quote = s.charAt(q);
                int end = s.indexOf(quote, q + 1);
                if (end < 0) {
                    end = s.length();
                }
                val = s.substring(q + 1, end);
                i = end + 1;
            } else {
                int end = q;
                while (end < s.length() && !Character.isWhitespace(s.charAt(end))) {
                    end++;
                }
                val = s.substring(q, end);
                i = end;
            }
            n.attrs.put(key.toLowerCase(), val);
        }
    }

    private static void parseCss(String css, List<Rule> out) {
        int i = 0;
        while (i < css.length()) {
            int lb = css.indexOf('{', i);
            if (lb < 0) {
                break;
            }
            int rb = css.indexOf('}', lb);
            if (rb < 0) {
                break;
            }
            String sel = css.substring(i, lb).trim();
            String body = css.substring(lb + 1, rb);
            if (sel.length() > 0) {
                Rule r = new Rule();
                r.sel = sel;
                for (String part : body.split(";")) {
                    int c = part.indexOf(':');
                    if (c > 0) {
                        r.props.put(part.substring(0, c).trim().toLowerCase(), part.substring(c + 1).trim());
                    }
                }
                out.add(r);
            }
            i = rb + 1;
        }
    }

    private static int nextStop(String t, int from) {
        int i = from;
        while (i < t.length()) {
            char c = t.charAt(i);
            if (c == '#' || c == '.' || c == ':' || c == '(') {
                break;
            }
            i++;
        }
        return i;
    }

    private static boolean hasClass(Node n, String cls) {
        String have = n.attrs.get("class");
        if (have == null) {
            return false;
        }
        for (String c : have.split("\\s+")) {
            if (c.equals(cls)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isElement(Node n) {
        return n.tag != null && !n.tag.startsWith("#");
    }

    private static List<Node> siblings(Node n) {
        List<Node> out = new ArrayList<Node>();
        if (n.parent == null) {
            out.add(n);
            return out;
        }
        for (Node k : n.parent.kids) {
            if (isElement(k)) {
                out.add(k);
            }
        }
        return out;
    }

    private static int childIndex(Node n) {
        List<Node> s = siblings(n);
        for (int i = 0; i < s.size(); i++) {
            if (s.get(i) == n) {
                return i + 1;
            }
        }
        return 1;
    }

    private static int childCount(Node n) {
        return siblings(n).size();
    }

    private static int typeIndex(Node n) {
        List<Node> s = siblings(n);
        int idx = 0;
        for (Node k : s) {
            if (k.tag.equals(n.tag)) {
                idx++;
                if (k == n) {
                    return idx;
                }
            }
        }
        return idx;
    }

    private static int typeCount(Node n) {
        int c = 0;
        for (Node k : siblings(n)) {
            if (k.tag.equals(n.tag)) {
                c++;
            }
        }
        return c;
    }

    private static boolean nthOk(String expr, int idx) {
        String e = expr.trim().toLowerCase();
        if (e.equals("odd")) {
            return idx % 2 == 1;
        }
        if (e.equals("even")) {
            return idx % 2 == 0;
        }
        try {
            int npos = e.indexOf('n');
            if (npos < 0) {
                return idx == Integer.parseInt(e);
            }
            String a = e.substring(0, npos).trim();
            int A = 1;
            if (a.equals("-")) {
                A = -1;
            } else if (a.length() > 0) {
                A = Integer.parseInt(a);
            }
            int B = 0;
            int plus = e.indexOf('+', npos);
            if (plus >= 0) {
                String b = e.substring(plus + 1).trim();
                if (b.length() > 0) {
                    B = Integer.parseInt(b);
                }
            }
            if (A == 0) {
                return idx == B;
            }
            int diff = idx - B;
            return diff % A == 0 && diff / A >= 0;
        } catch (Exception ex) {
            return false;
        }
    }

    private static boolean isStatePseudo(String nm) {
        return nm.equals("hover") || nm.equals("active") || nm.equals("focus")
                || nm.equals("checked") || nm.equals("disabled") || nm.equals("enabled");
    }

    private static boolean pseudo(Node n, String name, String arg, boolean statePass) {
        String nm = name.toLowerCase();
        if (isStatePseudo(nm)) {
            return statePass;
        }
        if (nm.equals("first-child")) {
            return childIndex(n) == 1;
        }
        if (nm.equals("last-child")) {
            return childIndex(n) == childCount(n);
        }
        if (nm.equals("only-child")) {
            return childCount(n) == 1;
        }
        if (nm.equals("nth-child")) {
            return nthOk(arg, childIndex(n));
        }
        if (nm.equals("first-of-type")) {
            return typeIndex(n) == 1;
        }
        if (nm.equals("last-of-type")) {
            return typeIndex(n) == typeCount(n);
        }
        if (nm.equals("nth-of-type")) {
            return nthOk(arg, typeIndex(n));
        }
        if (nm.equals("only-of-type")) {
            return typeCount(n) == 1;
        }
        if (nm.equals("empty")) {
            for (Node k : n.kids) {
                if (isElement(k) || k.text.toString().trim().length() > 0) {
                    return false;
                }
            }
            return n.text.toString().trim().length() == 0;
        }
        if (nm.equals("root") || nm.equals("first")) {
            return n.parent == null || n.parent.tag.equals("root");
        }
        if (nm.equals("not")) {
            return !matchSimple(n, arg.trim(), statePass);
        }
        if (nm.equals("has")) {
            return hasDescendant(n, arg.trim(), statePass);
        }
        return false;
    }

    private static boolean hasDescendant(Node n, String sel, boolean statePass) {
        for (Node k : n.kids) {
            if (isElement(k)) {
                if (matchSelector(k, sel, statePass)) {
                    return true;
                }
                if (hasDescendant(k, sel, statePass)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchSimple(Node n, String sel, boolean statePass) {
        String t = sel.trim();
        if (t.length() == 0) {
            return false;
        }
        int j = 0;
        while (j < t.length()) {
            char c = t.charAt(j);
            if (c == '#' || c == '.' || c == ':') {
                break;
            }
            j++;
        }
        String tag = t.substring(0, j);
        if (tag.length() > 0 && !tag.equals("*") && !tag.equalsIgnoreCase(n.tag)) {
            return false;
        }
        int i = j;
        while (i < t.length()) {
            char c = t.charAt(i);
            if (c == '#') {
                int e = nextStop(t, i + 1);
                if (!t.substring(i + 1, e).equals(n.attrs.get("id"))) {
                    return false;
                }
                i = e;
            } else if (c == '.') {
                int e = nextStop(t, i + 1);
                if (!hasClass(n, t.substring(i + 1, e))) {
                    return false;
                }
                i = e;
            } else if (c == ':') {
                int e = nextStop(t, i + 1);
                String name = t.substring(i + 1, e);
                String arg = "";
                if (e < t.length() && t.charAt(e) == '(') {
                    int close = t.indexOf(')', e);
                    if (close < 0) {
                        return false;
                    }
                    arg = t.substring(e + 1, close);
                    e = close + 1;
                }
                if (!pseudo(n, name, arg, statePass)) {
                    return false;
                }
                i = e;
            } else {
                return false;
            }
        }
        return true;
    }

    private static boolean matchSelector(Node n, String sel, boolean statePass) {
        List<String> parts = new ArrayList<String>();
        List<Character> combs = new ArrayList<Character>();
        StringBuilder cur = new StringBuilder();
        char pending = ' ';
        int depth = 0;
        int i = 0;
        while (i < sel.length()) {
            char c = sel.charAt(i);
            if (c == '(') {
                depth++;
                cur.append(c);
                i++;
                continue;
            }
            if (c == ')') {
                if (depth > 0) {
                    depth--;
                }
                cur.append(c);
                i++;
                continue;
            }
            if (depth > 0) {
                cur.append(c);
                i++;
                continue;
            }
            if (c == '>' || c == '+' || c == '~') {
                if (cur.length() > 0) {
                    parts.add(cur.toString());
                    combs.add(Character.valueOf(pending));
                    cur.setLength(0);
                    pending = ' ';
                }
                pending = c;
                i++;
            } else if (Character.isWhitespace(c)) {
                if (cur.length() > 0) {
                    parts.add(cur.toString());
                    combs.add(Character.valueOf(pending));
                    cur.setLength(0);
                    pending = ' ';
                }
                i++;
            } else {
                cur.append(c);
                i++;
            }
        }
        if (cur.length() > 0) {
            parts.add(cur.toString());
            combs.add(Character.valueOf(pending));
        }
        if (parts.size() == 0) {
            return false;
        }
        return matchFrom(n, parts, combs, parts.size() - 1, statePass);
    }

    private static boolean matchFrom(Node n, List<String> parts, List<Character> combs, int idx, boolean statePass) {
        if (n == null) {
            return false;
        }
        if (!matchSimple(n, parts.get(idx), statePass)) {
            return false;
        }
        if (idx == 0) {
            return true;
        }
        char comb = combs.size() > idx ? combs.get(idx).charValue() : ' ';
        if (comb == '>') {
            return matchFrom(n.parent, parts, combs, idx - 1, statePass);
        }
        if (comb == '+') {
            Node prev = prevSibling(n);
            return matchFrom(prev, parts, combs, idx - 1, statePass);
        }
        if (comb == '~') {
            Node prev = prevSibling(n);
            while (prev != null) {
                if (matchFrom(prev, parts, combs, idx - 1, statePass)) {
                    return true;
                }
                prev = prevSibling(prev);
            }
            return false;
        }
        Node cur = n.parent;
        while (cur != null) {
            if (matchFrom(cur, parts, combs, idx - 1, statePass)) {
                return true;
            }
            cur = cur.parent;
        }
        return false;
    }

    private static Node prevSibling(Node n) {
        List<Node> s = siblings(n);
        for (int i = 0; i < s.size(); i++) {
            if (s.get(i) == n) {
                return i > 0 ? s.get(i - 1) : null;
            }
        }
        return null;
    }

    private static int specificity(String sel) {
        String t = sel.trim();
        int sp = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c == '#') {
                sp += 100;
            } else if (c == '.') {
                sp += 10;
            } else if (c == ':') {
                sp += 10;
            }
        }
        if (sp == 0) {
            sp = 1;
        }
        return sp;
    }

    private static boolean selectorHasState(String sel) {
        String t = sel.toLowerCase();
        return t.indexOf(":hover") >= 0 || t.indexOf(":active") >= 0 || t.indexOf(":focus") >= 0
                || t.indexOf(":checked") >= 0 || t.indexOf(":disabled") >= 0 || t.indexOf(":enabled") >= 0;
    }

    public static Style resolve(Seg seg, Node n) {
        Style st = new Style();
        String tag = n.tag;

        if (tag.equals("body")) {
            st.padL = 8;
            st.padT = 8;
            st.padR = 8;
            st.padB = 8;
        } else if (tag.equals("h1")) {
            st.fontSize = 24;
            st.bold = true;
            st.marginTop = 4;
            st.marginBottom = 12;
        } else if (tag.equals("h2")) {
            st.fontSize = 19;
            st.bold = true;
            st.marginTop = 16;
            st.marginBottom = 8;
        } else if (tag.equals("h3")) {
            st.fontSize = 16;
            st.bold = true;
            st.marginTop = 12;
            st.marginBottom = 6;
        } else if (tag.equals("h4") || tag.equals("h5") || tag.equals("h6")) {
            st.fontSize = 15;
            st.bold = true;
            st.marginTop = 10;
            st.marginBottom = 4;
        } else if (tag.equals("p")) {
            st.marginBottom = 10;
        } else if (tag.equals("li")) {
            st.marginBottom = 4;
        } else if (tag.equals("blockquote")) {
            st.marginBottom = 10;
            st.padL = 12;
            st.padT = 6;
            st.padB = 6;
            st.borderLeftW = 3;
            st.borderColor = 0xFFCCCCCC;
        } else if (tag.equals("pre") || tag.equals("codeblock")) {
            st.mono = true;
            st.fontSize = 13;
            st.bgColor = 0xFFF0F0F0;
            st.padL = 10;
            st.padT = 8;
            st.padR = 10;
            st.padB = 8;
            st.marginBottom = 10;
        } else if (tag.equals("code")) {
            st.mono = true;
            st.bgColor = 0xFFF0F0F0;
        } else if (tag.equals("th")) {
            st.bold = true;
            st.padL = 8;
            st.padT = 6;
            st.padR = 8;
            st.padB = 6;
            st.borderW = 1;
        } else if (tag.equals("td")) {
            st.padL = 8;
            st.padT = 6;
            st.padR = 8;
            st.padB = 6;
            st.borderW = 1;
        } else if (tag.equals("a")) {
            st.color = 0xFF0000EE;
            st.underline = true;
        } else if (tag.equals("strong") || tag.equals("b")) {
            st.bold = true;
        } else if (tag.equals("em") || tag.equals("i")) {
            st.italic = true;
        }

        int best = -1;
        Map<String, String> acc = new LinkedHashMap<String, String>();
        for (Rule r : seg.rules) {
            for (String one : r.sel.split(",")) {
                if (selectorHasState(one)) {
                    continue;
                }
                if (!matchSelector(n, one, false)) {
                    continue;
                }
                int sp = specificity(one);
                if (sp < best) {
                    continue;
                }
                best = sp;
                for (Map.Entry<String, String> e : r.props.entrySet()) {
                    acc.put(e.getKey(), e.getValue());
                }
            }
        }
        applyProps(st, acc);

        int bestState = -1;
        Map<String, String> stAcc = new LinkedHashMap<String, String>();
        for (Rule r : seg.rules) {
            for (String one : r.sel.split(",")) {
                if (!selectorHasState(one)) {
                    continue;
                }
                if (!matchSelector(n, one, true)) {
                    continue;
                }
                int sp = specificity(one);
                if (sp < bestState) {
                    continue;
                }
                bestState = sp;
                for (Map.Entry<String, String> e : r.props.entrySet()) {
                    stAcc.put(e.getKey(), e.getValue());
                }
            }
        }
        for (Map.Entry<String, String> e : stAcc.entrySet()) {
            String k = e.getKey();
            if (k.equals("color")) {
                st.stateColor = parseColor(e.getValue(), 0);
            } else if (k.equals("background") || k.equals("background-color")) {
                st.stateBg = parseColor(e.getValue(), 0);
            }
        }
        return st;
    }

    private static void applyProps(Style st, Map<String, String> p) {
        for (Map.Entry<String, String> e : p.entrySet()) {
            String k = e.getKey();
            String v = e.getValue();
            if (k.equals("color")) {
                st.color = parseColor(v, st.color);
            } else if (k.equals("font-size")) {
                st.fontSize = parseNum(v, st.fontSize);
            } else if (k.equals("font-weight")) {
                st.bold = v.contains("700") || v.contains("bold");
            } else if (k.equals("font-style")) {
                st.italic = v.contains("italic");
            } else if (k.equals("font-family")) {
                st.mono = v.contains("mono");
            } else if (k.equals("text-decoration")) {
                st.underline = v.contains("underline");
            } else if (k.equals("background") || k.equals("background-color")) {
                st.bgColor = parseColor(v, st.bgColor);
            } else if (k.equals("border-radius")) {
                st.radius = (int) parseNum(v, st.radius);
            } else if (k.equals("border")) {
                for (String s : v.split("\\s+")) {
                    if (s.startsWith("#")) {
                        st.borderColor = parseColor(s, st.borderColor);
                    } else {
                        float w = parseNum(s, -1);
                        if (w >= 0) {
                            st.borderW = (int) w;
                        }
                    }
                }
            } else if (k.equals("border-left")) {
                for (String s : v.split("\\s+")) {
                    if (s.startsWith("#")) {
                        st.borderColor = parseColor(s, st.borderColor);
                    } else {
                        float w = parseNum(s, -1);
                        if (w >= 0) {
                            st.borderLeftW = (int) w;
                        }
                    }
                }
            } else if (k.equals("padding")) {
                String[] parts = v.split("\\s+");
                if (parts.length >= 4) {
                    st.padT = (int) parseNum(parts[0], 0);
                    st.padR = (int) parseNum(parts[1], 0);
                    st.padB = (int) parseNum(parts[2], 0);
                    st.padL = (int) parseNum(parts[3], 0);
                } else if (parts.length == 3) {
                    st.padT = (int) parseNum(parts[0], 0);
                    st.padL = st.padR = (int) parseNum(parts[1], 0);
                    st.padB = (int) parseNum(parts[2], 0);
                } else if (parts.length == 2) {
                    st.padT = st.padB = (int) parseNum(parts[0], 0);
                    st.padL = st.padR = (int) parseNum(parts[1], 0);
                } else {
                    int all = (int) parseNum(v, 0);
                    st.padL = st.padT = st.padR = st.padB = all;
                }
            } else if (k.equals("margin")) {
                String[] parts = v.split("\\s+");
                if (parts.length >= 4) {
                    st.marginTop = (int) parseNum(parts[0], 0);
                    st.marginBottom = (int) parseNum(parts[2], 0);
                } else if (parts.length == 2) {
                    st.marginTop = st.marginBottom = (int) parseNum(parts[0], 0);
                } else {
                    int all = (int) parseNum(v, 0);
                    st.marginTop = st.marginBottom = all;
                }
            } else if (k.equals("margin-top")) {
                st.marginTop = (int) parseNum(v, 0);
            } else if (k.equals("margin-bottom")) {
                st.marginBottom = (int) parseNum(v, 0);
            } else if (k.equals("line-height")) {
                st.lineSpacing = parseNum(v, 0);
            } else if (k.equals("text-align")) {
                if (v.contains("center")) {
                    st.gravity = Gravity.CENTER;
                } else if (v.contains("right")) {
                    st.gravity = Gravity.END;
                }
            }
        }
    }

    private static float parseNum(String s, float def) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c) || c == '.' || c == '-') {
                sb.append(c);
            }
        }
        if (sb.length() == 0) {
            return def;
        }
        try {
            return Float.parseFloat(sb.toString());
        } catch (Exception e) {
            return def;
        }
    }

    private static int parseColor(String s, int def) {
        try {
            String v = s.trim();
            if (v.startsWith("#")) {
                return Color.parseColor(v);
            }
        } catch (Exception e) {
            return def;
        }
        return def;
    }

    public static View render(Activity a, Seg seg, Map<String, View> ids, Nav nav) {
        seg.views = 0;
        CURRENT_NAV = nav;
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        boolean hasBody = false;
        for (Node n : seg.root.kids) {
            if (n.tag.equals("body")) {
                hasBody = true;
            }
        }
        if (!hasBody) {
            root.setPadding(dp(a, 12), dp(a, 12), dp(a, 12), dp(a, 12));
        }
        for (Node n : seg.root.kids) {
            if (n.tag.equals("#text") && n.text.toString().trim().length() == 0) {
                continue;
            }
            View v = build(a, seg, n, ids, nav);
            if (v != null) {
                root.addView(v, lp(a, seg, n));
            }
        }
        return root;
    }

    private static LinearLayout.LayoutParams lp(Activity a, Seg seg, Node n) {
        if (n.tag.equals("hr")) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(a, 1));
            p.topMargin = dp(a, 8);
            p.bottomMargin = dp(a, 8);
            return p;
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        Style st = resolve(seg, n);
        p.topMargin = dp(a, st.marginTop);
        p.bottomMargin = dp(a, st.marginBottom);
        return p;
    }

    private static boolean isInline(String t) {
        return t.equals("span") || t.equals("strong") || t.equals("b") || t.equals("em")
                || t.equals("i") || t.equals("a") || t.equals("code") || t.equals("br")
                || t.equals("small") || t.equals("u") || t.equals("#text");
    }

    private static boolean textOnly(Node n) {
        String t = n.tag;
        boolean plain = t.equals("p") || t.equals("h1") || t.equals("h2") || t.equals("h3")
                || t.equals("h4") || t.equals("h5") || t.equals("h6") || t.equals("li")
                || t.equals("td") || t.equals("th") || t.equals("pre") || t.equals("codeblock")
                || t.equals("span") || t.equals("a") || t.equals("strong") || t.equals("b")
                || t.equals("em") || t.equals("i") || t.equals("code") || t.equals("small")
                || t.equals("u") || t.equals("text");
        if (!plain) {
            return false;
        }
        for (Node k : n.kids) {
            if (!isInline(k.tag)) {
                return false;
            }
        }
        return true;
    }

    public static View build(Activity a, Seg seg, Node n, Map<String, View> ids, Nav nav) {
        String tag = n.tag;
        Style st = resolve(seg, n);
        seg.views++;

        if (tag.equals("#text")) {
            TextView tv = new TextView(a);
            tv.setText(n.text.toString());
            styleText(tv, st);
            return tv;
        }

        if (tag.equals("hr")) {
            View line = new View(a);
            int h = st.borderW > 0 ? dp(a, st.borderW) : dp(a, 1);
            line.setBackgroundColor(st.borderColor);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, h);
            p.topMargin = dp(a, 8);
            p.bottomMargin = dp(a, 8);
            line.setLayoutParams(p);
            return line;
        }

        if (tag.equals("button")) {
            TextView tv = new TextView(a);
            tv.setText(collect(n).trim());
            if (st.bgColor == 0) {
                st.bgColor = 0xFFEEEEEE;
                st.borderW = 1;
                st.borderColor = 0xFF999999;
            }
            styleText(tv, st);
            if (st.gravity < 0) {
                st.gravity = Gravity.CENTER;
            }
            tv.setGravity(st.gravity);
            tv.setClickable(true);
            paintBg(a, tv, st);
            pad(a, tv, st);
            final String target = n.attrs.get("onclick");
            final Nav navRef = nav;
            if (target != null && navRef != null) {
                tv.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        navRef.go(target);
                    }
                });
            }
            ViewGroup.LayoutParams vp = tv.getLayoutParams();
            if (vp instanceof LinearLayout.LayoutParams) {
                ((LinearLayout.LayoutParams) vp).topMargin = dp(a, st.marginTop);
            }
            bindId(n, tv, ids);
            if (target == null) {
                wireTap(n, tv);
            }
            return tv;
        }

        if (tag.equals("input")) {
            EditText et = new EditText(a);
            et.setText(collect(n));
            et.setTextSize(st.fontSize);
            et.setTextColor(st.color);
            paintBg(a, et, st);
            pad(a, et, st);
            bindId(n, et, ids);
            return et;
        }

        if (tag.equals("table")) {
            return table(a, seg, n, ids, nav, st);
        }

        if (textOnly(n) && !n.kids.isEmpty()) {
            return textBlock(a, seg, n, st, ids);
        }

        LinearLayout box = new LinearLayout(a);
        boolean row = tag.equals("row") || tag.equals("tr");
        box.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        paintBg(a, box, st);
        pad(a, box, st);
        bindId(n, box, ids);

        SpannableStringBuilder run = new SpannableStringBuilder();

        for (Node k : n.kids) {
            if (isInline(k.tag)) {
                inlineInto(run, seg, k, st);
                continue;
            }
            if (run.length() > 0) {
                box.addView(runView(a, run, st), lp(a, seg, k));
                run = new SpannableStringBuilder();
            }
            View v = build(a, seg, k, ids, nav);
            if (v != null) {
                box.addView(v, lp(a, seg, k));
            }
        }
        if (run.length() > 0) {
            box.addView(runView(a, run, st), lp(a, seg, n));
        }

        View result = box;
        if (st.borderLeftW > 0) {
            LinearLayout wrap = new LinearLayout(a);
            wrap.setOrientation(LinearLayout.HORIZONTAL);
            View strip = new View(a);
            strip.setBackgroundColor(st.borderColor);
            wrap.addView(strip, new LinearLayout.LayoutParams(dp(a, st.borderLeftW), LinearLayout.LayoutParams.MATCH_PARENT));
            wrap.addView(box, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            result = wrap;
        }
        result.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        wireTap(n, result);
        return result;
    }

    private static View table(Activity a, Seg seg, Node n, Map<String, View> ids, Nav nav, Style st) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        paintBg(a, box, st);
        pad(a, box, st);
        bindId(n, box, ids);
        wireTap(n, box);
        for (Node tr : n.kids) {
            if (!tr.tag.equals("tr")) {
                continue;
            }
            LinearLayout line = new LinearLayout(a);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (Node cell : tr.kids) {
                if (!cell.tag.equals("td") && !cell.tag.equals("th")) {
                    continue;
                }
                View v = build(a, seg, cell, ids, nav);
                line.addView(v, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            }
            box.addView(line, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        return box;
    }

    private static View textBlock(Activity a, Seg seg, Node n, Style st, Map<String, View> ids) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        inlineInto(sb, seg, n, st);
        TextView tv = new TextView(a);
        if (n.tag.equals("li")) {
            sb.insert(0, "• ");
        }
        tv.setText(sb);
        styleText(tv, st);
        paintBg(a, tv, st);
        pad(a, tv, st);
        bindId(n, tv, ids);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(a, st.marginTop);
        p.bottomMargin = dp(a, st.marginBottom);
        tv.setLayoutParams(p);
        wireTap(n, tv);
        return tv;
    }

    private static View runView(Activity a, SpannableStringBuilder sb, Style st) {
        TextView tv = new TextView(a);
        tv.setText(sb);
        styleText(tv, st);
        tv.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return tv;
    }

    private static void inlineInto(SpannableStringBuilder sb, Seg seg, Node n, Style parent) {
        if (n.tag.equals("#text")) {
            sb.append(n.text);
            return;
        }
        if (n.tag.equals("br")) {
            sb.append('\n');
            return;
        }
        Style st = resolve(seg, n);
        int start = sb.length();
        if (n.text.length() > 0) {
            sb.append(n.text);
        }
        for (Node k : n.kids) {
            inlineInto(sb, seg, k, st);
        }
        int end = sb.length();
        if (end <= start) {
            return;
        }
        if (st.color != parent.color) {
            sb.setSpan(new ForegroundColorSpan(st.color), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (st.bold) {
            sb.setSpan(new StyleSpan(Typeface.BOLD), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (st.italic) {
            sb.setSpan(new StyleSpan(Typeface.ITALIC), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (st.underline) {
            sb.setSpan(new UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (st.mono) {
            sb.setSpan(new TypefaceSpan("monospace"), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (st.bgColor != 0) {
            sb.setSpan(new BackgroundColorSpan(st.bgColor), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (st.fontSize != parent.fontSize && parent.fontSize > 0) {
            sb.setSpan(new RelativeSizeSpan(st.fontSize / parent.fontSize), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static void wireTap(final Node n, View v) {
        final String id = n.attrs.get("id");
        if (id == null || n.attrs.get("onclick") != null) {
            return;
        }
        v.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                Js j = Js.active();
                if (j != null) {
                    j.fire("tap:" + id, null);
                }
            }
        });
    }

    private static void bindId(Node n, View v, Map<String, View> ids) {
        String id = n.attrs.get("id");
        if (id != null && ids != null) {
            ids.put(id, v);
        }
    }

    private static void styleText(TextView tv, Style st) {
        tv.setTextColor(st.color);
        tv.setTextSize(st.fontSize);
        tv.setTypeface(st.mono ? Typeface.MONOSPACE : Typeface.SANS_SERIF,
                st.bold ? Typeface.BOLD : Typeface.NORMAL);
        if (st.italic) {
            tv.setTypeface(tv.getTypeface(), Typeface.ITALIC);
        }
        if (st.gravity >= 0) {
            tv.setGravity(st.gravity);
        }
        if (st.lineSpacing > 1.05f) {
            tv.setLineSpacing(0, st.lineSpacing);
        }
        if (st.stateColor != 0) {
            int[][] states = new int[][]{new int[]{android.R.attr.state_pressed}, new int[0]};
            int[] colors = new int[]{st.stateColor, st.color};
            tv.setTextColor(new ColorStateList(states, colors));
            tv.setClickable(true);
        }
    }

    private static void paintBg(Activity a, View v, Style st) {
        if (st.stateBg != 0) {
            StateListDrawable sd = new StateListDrawable();
            GradientDrawable on = new GradientDrawable();
            on.setColor(st.stateBg);
            on.setCornerRadius(dp(a, st.radius));
            if (st.borderW > 0) {
                on.setStroke(dp(a, st.borderW), st.borderColor);
            }
            GradientDrawable off = new GradientDrawable();
            off.setColor(st.bgColor);
            off.setCornerRadius(dp(a, st.radius));
            if (st.borderW > 0) {
                off.setStroke(dp(a, st.borderW), st.borderColor);
            }
            sd.addState(new int[]{android.R.attr.state_pressed}, on);
            sd.addState(new int[0], off);
            v.setBackgroundDrawable(sd);
            v.setClickable(true);
            return;
        }
        if (st.bgColor == 0 && st.borderW == 0) {
            return;
        }
        GradientDrawable d = new GradientDrawable();
        d.setColor(st.bgColor);
        d.setCornerRadius(dp(a, st.radius));
        if (st.borderW > 0) {
            d.setStroke(dp(a, st.borderW), st.borderColor);
        }
        v.setBackgroundDrawable(d);
    }

    private static void pad(Activity a, View v, Style st) {
        v.setPadding(dp(a, st.padL), dp(a, st.padT), dp(a, st.padR), dp(a, st.padB));
    }

    private static String collect(Node n) {
        StringBuilder sb = new StringBuilder();
        if (n.text.length() > 0) {
            sb.append(n.text);
        }
        for (Node k : n.kids) {
            sb.append(collect(k));
        }
        return sb.toString();
    }

    public static class Host {
        private final Activity a;
        private final Map<String, View> ids;

        public Host(Activity a, Map<String, View> ids) {
            this.a = a;
            this.ids = ids;
        }

        public void setText(String id, String v) {
            View x = ids.get(id);
            if (x instanceof TextView) {
                ((TextView) x).setText(v);
            }
        }

        public String text(String id) {
            View x = ids.get(id);
            if (x instanceof TextView) {
                return ((TextView) x).getText().toString();
            }
            return "";
        }

        public void setColor(String id, String c) {
            View x = ids.get(id);
            if (x instanceof TextView) {
                try {
                    ((TextView) x).setTextColor(Color.parseColor(c));
                } catch (Exception e) {
                    Log.w("duiyu", "setColor " + c);
                }
            }
        }

        public void setSize(String id, String s) {
            View x = ids.get(id);
            if (x instanceof TextView) {
                try {
                    ((TextView) x).setTextSize(Float.parseFloat(s));
                } catch (Exception e) {
                    Log.w("duiyu", "setSize " + s);
                }
            }
        }

        public void setBg(String id, String c) {
            View x = ids.get(id);
            if (x != null) {
                try {
                    x.setBackgroundColor(Color.parseColor(c));
                } catch (Exception e) {
                    Log.w("duiyu", "setBg " + c);
                }
            }
        }

        public void show(String id) {
            View x = ids.get(id);
            if (x != null) {
                x.setVisibility(View.VISIBLE);
            }
        }

        public void hide(String id) {
            View x = ids.get(id);
            if (x != null) {
                x.setVisibility(View.GONE);
            }
        }

        public void toggle(String id) {
            View x = ids.get(id);
            if (x != null) {
                x.setVisibility(x.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            }
        }

        public void setValue(String id, String v) {
            View x = ids.get(id);
            if (x instanceof EditText) {
                ((EditText) x).setText(v);
            }
        }

        public String value(String id) {
            View x = ids.get(id);
            if (x instanceof EditText) {
                return ((EditText) x).getText().toString();
            }
            if (x instanceof TextView) {
                return ((TextView) x).getText().toString();
            }
            return "";
        }

        public void go(String page) {
            if (Engine.CURRENT_NAV != null) {
                Engine.CURRENT_NAV.go(page);
            }
        }

        public void toast(final String s) {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    android.widget.Toast.makeText(a, s, android.widget.Toast.LENGTH_SHORT).show();
                }
            });
        }

        public void store(String k, String v) {
            a.getSharedPreferences("duiyu", 0).edit().putString(k, v).apply();
        }

        public String load(String k) {
            return a.getSharedPreferences("duiyu", 0).getString(k, "");
        }

        public void log(String s) {
            Log.i("duiyu", s);
        }
    }

    static Nav CURRENT_NAV;

    public interface NativeBridge {
        String call(String name, String[] args);
    }

    public static NativeBridge BRIDGE;

    public static class NativeNs extends ScriptableObject {
        public String getClassName() {
            return "native";
        }

        public Object get(String name, Scriptable start) {
            if (name == null || name.equals("prototype")) {
                return NOT_FOUND;
            }
            return new Fn(name);
        }

        public Object get(int index, Scriptable start) {
            return NOT_FOUND;
        }

        public boolean has(String name, Scriptable start) {
            return true;
        }

        class Fn extends BaseFunction {
            private final String fn;

            Fn(String fn) {
                this.fn = fn;
            }

            public Object call(Context cx, Scriptable scope, Scriptable thisObj, Object[] args) {
                if (BRIDGE == null) {
                    return "";
                }
                String[] a = new String[args == null ? 0 : args.length];
                for (int i = 0; i < a.length; i++) {
                    a[i] = Context.toString(args[i]);
                }
                String r = BRIDGE.call(fn, a);
                return r == null ? Undefined.instance : r;
            }
        }
    }

    public static class Js {
        private static Js active;

        private final Activity a;
        private final Map<String, View> ids;
        private Scriptable scope;

        private static final String PRELUDE =
                "var __h = {};"
                + "function onLoad(f){ __h['onLoad'] = f; }"
                + "function onTap(id,f){ __h['tap:' + id] = f; }"
                + "function onChange(id,f){ __h['change:' + id] = f; }"
                + "function __fire(k,v){ var f = __h[k]; if (typeof f === 'function') { f(v); } }"
                + "function setText(id,v){ ui.setText(String(id), String(v)); }"
                + "function text(id){ return ui.text(String(id)); }"
                + "function setColor(id,c){ ui.setColor(String(id), String(c)); }"
                + "function setSize(id,s){ ui.setSize(String(id), String(s)); }"
                + "function setBg(id,c){ ui.setBg(String(id), String(c)); }"
                + "function show(id){ ui.show(String(id)); }"
                + "function hide(id){ ui.hide(String(id)); }"
                + "function toggle(id){ ui.toggle(String(id)); }"
                + "function value(id){ return ui.value(String(id)); }"
                + "function setValue(id,v){ ui.setValue(String(id), String(v)); }"
                + "function go(p){ ui.go(String(p)); }"
                + "function toast(s){ ui.toast(String(s)); }"
                + "function store(k,v){ ui.store(String(k), String(v)); }"
                + "function load(k){ return ui.load(String(k)); }";

        public Js(Activity a, Map<String, View> ids) {
            this.a = a;
            this.ids = ids;
            active = this;
        }

        public static Js active() {
            return active;
        }

        private Scriptable scope() {
            if (scope != null) {
                return scope;
            }
            Context cx = Context.enter();
            try {
                cx.setOptimizationLevel(-1);
                cx.setLanguageVersion(Context.VERSION_ES6);
                Scriptable s = cx.initStandardObjects();
                ScriptableObject.putProperty(s, "ui", Context.javaToJS(new Host(a, ids), s));
                NativeNs ns = new NativeNs();
                ns.setParentScope(s);
                ns.setPrototype(ScriptableObject.getObjectPrototype(s));
                ScriptableObject.putProperty(s, "native", ns);
                cx.evaluateString(s, PRELUDE, "duiyu", 1, null);
                scope = s;
            } finally {
                Context.exit();
            }
            return scope;
        }

        public void load(String script) {
            if (script == null || script.trim().length() == 0) {
                return;
            }
            active = this;
            Context cx = Context.enter();
            try {
                cx.evaluateString(scope(), script, "app", 1, null);
            } catch (Throwable t) {
                Log.e("duiyu", "脚本出错: " + t);
            } finally {
                Context.exit();
            }
        }

        public void fire(String event) {
            fire(event, null);
        }

        public void fire(String event, String arg) {
            if (scope == null) {
                return;
            }
            Context cx = Context.enter();
            try {
                Object argv = arg == null ? org.mozilla.javascript.Undefined.instance : arg;
                ScriptableObject.putProperty(scope, "__arg", Context.javaToJS(argv, scope));
                cx.evaluateString(scope, "__fire(\"" + event + "\", __arg)", "fire", 1, null);
            } catch (Throwable t) {
                Log.e("duiyu", "事件出错 " + event + ": " + t);
            } finally {
                Context.exit();
            }
        }
    }
}
