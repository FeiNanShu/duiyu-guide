package com.feinanshu.duiyucompiler.build;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

public class Ax {

    public static final String ANDROID = "http://schemas.android.com/apk/res/android";

    private static final int TYPE_STRING = 0x03;
    private static final int TYPE_INT_DEC = 0x10;
    private static final int TYPE_INT_BOOLEAN = 0x12;

    private final List<String> pool = new ArrayList<String>();
    private final HashMap<String, Integer> poolIdx = new HashMap<String, Integer>();
    private final ByteArrayOutputStream body = new ByteArrayOutputStream();

    private final List<String> attrNames = new ArrayList<String>();
    private final List<Integer> attrIds = new ArrayList<Integer>();

    private static class Attr {
        String ns;
        String name;
        int type;
        int data;
        String text;
    }

    private static class El {
        String ns;
        String name;
        boolean started;
        List<Attr> attrs = new ArrayList<Attr>();
    }

    private final List<El> stack = new ArrayList<El>();
    private int line = 1;

    public Ax() {
        seed("versionCode", 0x0101021b);
        seed("versionName", 0x0101021c);
        seed("name", 0x01010003);
        seed("label", 0x01010001);
        seed("icon", 0x01010002);
        seed("theme", 0x01010000);
        seed("minSdkVersion", 0x0101020c);
        seed("targetSdkVersion", 0x01010270);
        seed("exported", 0x01010010);
        seed("debuggable", 0x0101000f);
        seed("allowBackup", 0x01010280);
        seed("windowSoftInputMode", 0x01010021);
        seed("screenOrientation", 0x0101001e);
        seed("hardwareAccelerated", 0x010102d3);
    }

    private void seed(String name, int id) {
        idx(name);
        attrNames.add(name);
        attrIds.add(Integer.valueOf(id));
    }

    private int idx(String s) {
        Integer i = poolIdx.get(s);
        if (i != null) {
            return i.intValue();
        }
        int id = pool.size();
        pool.add(s);
        poolIdx.put(s, Integer.valueOf(id));
        return id;
    }

    public Ax tag(String ns, String name) {
        if (!stack.isEmpty()) {
            ensureStarted(top());
        }
        El e = new El();
        e.ns = ns;
        e.name = name;
        stack.add(e);
        return this;
    }

    public Ax attrString(String ns, String name, String value) {
        Attr a = new Attr();
        a.ns = ns;
        a.name = name;
        idx(name);
        a.type = TYPE_STRING;
        a.text = value;
        a.data = idx(value);
        top().attrs.add(a);
        return this;
    }

    public Ax attrInt(String ns, String name, int value) {
        Attr a = new Attr();
        a.ns = ns;
        a.name = name;
        idx(name);
        a.type = TYPE_INT_DEC;
        a.data = value;
        top().attrs.add(a);
        return this;
    }

    public Ax attrRef(String ns, String name, int id) {
        Attr a = new Attr();
        a.ns = ns;
        a.name = name;
        idx(name);
        a.type = 0x01;
        a.data = id;
        top().attrs.add(a);
        return this;
    }

    public Ax attrBool(String ns, String name, boolean value) {
        Attr a = new Attr();
        a.ns = ns;
        a.name = name;
        idx(name);
        a.type = TYPE_INT_BOOLEAN;
        a.data = value ? -1 : 0;
        top().attrs.add(a);
        return this;
    }

    public Ax end() {
        El e = top();
        stack.remove(stack.size() - 1);
        ensureStarted(e);
        writeEnd(e);
        return this;
    }

    private void ensureStarted(El e) {
        if (!e.started) {
            writeStart(e);
            e.started = true;
        }
    }

    private El top() {
        return stack.get(stack.size() - 1);
    }

    private void flush() {
        while (!stack.isEmpty()) {
            end();
        }
    }

    private void writeStart(El e) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        le16(o, 0x0102);
        le16(o, 16);
        le32(o, 0);
        le32(o, line++);
        le32(o, -1);
        le32(o, e.ns == null ? -1 : idx(e.ns));
        le32(o, idx(e.name));
        le16(o, 20);
        le16(o, 20);
        le16(o, e.attrs.size());
        le16(o, 0);
        le16(o, 0);
        le16(o, 0);
        for (Attr a : e.attrs) {
            le32(o, a.ns == null ? -1 : idx(a.ns));
            le32(o, idx(a.name));
            le32(o, a.type == TYPE_STRING ? a.data : -1);
            le16(o, 8);
            o.write(0);
            o.write(a.type);
            le32(o, a.data);
        }
        patchSize(o);
        byte[] b = o.toByteArray();
        body.write(b, 0, b.length);
    }

    private void writeEnd(El e) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        le16(o, 0x0103);
        le16(o, 16);
        le32(o, 0);
        le32(o, line++);
        le32(o, -1);
        le32(o, e.ns == null ? -1 : idx(e.ns));
        le32(o, idx(e.name));
        patchSize(o);
        byte[] b = o.toByteArray();
        body.write(b, 0, b.length);
    }

    private void writeNs(int type, String prefix, String uri) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        le16(o, type);
        le16(o, 16);
        le32(o, 0);
        le32(o, line++);
        le32(o, -1);
        le32(o, idx(prefix));
        le32(o, idx(uri));
        patchSize(o);
        byte[] b = o.toByteArray();
        body.write(b, 0, b.length);
    }

    public byte[] build() {
        flush();
        int nsUri = idx(ANDROID);
        writeNs(0x0100, "android", ANDROID);

        ByteArrayOutputStream strings = new ByteArrayOutputStream();
        int count = pool.size();
        int dataStart = 28 + 4 * count;
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        int[] offs = new int[count];
        for (int i = 0; i < count; i++) {
            offs[i] = data.size();
            String s = pool.get(i);
            int n = s.length();
            le16(data, n);
            for (int k = 0; k < n; k++) {
                char c = s.charAt(k);
                data.write(c & 0xff);
                data.write((c >> 8) & 0xff);
            }
            data.write(0);
            data.write(0);
        }
        while (data.size() % 4 != 0) {
            data.write(0);
        }

        le16(strings, 0x0001);
        le16(strings, 28);
        le32(strings, 0);
        le32(strings, count);
        le32(strings, 0);
        le32(strings, 0);
        le32(strings, dataStart);
        le32(strings, 0);
        for (int i = 0; i < count; i++) {
            le32(strings, offs[i]);
        }
        byte[] d = data.toByteArray();
        strings.write(d, 0, d.length);
        patchSize(strings);

        ByteArrayOutputStream resmap = new ByteArrayOutputStream();
        le16(resmap, 0x0180);
        le16(resmap, 8);
        le32(resmap, 0);
        for (int i = 0; i < attrIds.size(); i++) {
            le32(resmap, attrIds.get(i).intValue());
        }
        patchSize(resmap);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        le16(out, 0x0003);
        le16(out, 8);
        le32(out, 0);
        byte[] sb = strings.toByteArray();
        out.write(sb, 0, sb.length);
        byte[] rb = resmap.toByteArray();
        out.write(rb, 0, rb.length);
        byte[] bb = body.toByteArray();
        out.write(bb, 0, bb.length);
        writeNs(0x0101, "android", ANDROID);
        patchSize(out);
        return out.toByteArray();
    }

    private void patchSize(ByteArrayOutputStream o) {
        byte[] b = o.toByteArray();
        int size = b.length;
        b[4] = (byte) (size & 0xff);
        b[5] = (byte) ((size >> 8) & 0xff);
        b[6] = (byte) ((size >> 16) & 0xff);
        b[7] = (byte) ((size >> 24) & 0xff);
        o.reset();
        o.write(b, 0, b.length);
    }

    private void le16(ByteArrayOutputStream o, int v) {
        o.write(v & 0xff);
        o.write((v >> 8) & 0xff);
    }

    private void le32(ByteArrayOutputStream o, int v) {
        o.write(v & 0xff);
        o.write((v >> 8) & 0xff);
        o.write((v >> 16) & 0xff);
        o.write((v >> 24) & 0xff);
    }
}