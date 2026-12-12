package com.feinanshu.duiyucompiler.build;

import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class Apk {

    private final LinkedHashMap<String, byte[]> entries = new LinkedHashMap<String, byte[]>();

    public void put(String name, byte[] data) {
        entries.put(name, data);
    }

    public boolean has(String name) {
        return entries.containsKey(name);
    }

    public int size() {
        return entries.size();
    }

    public byte[] build(PrivateKey key, X509Certificate cert) throws Exception {
        String main = "Manifest-Version: 1.0\r\nCreated-By: Duiyu Compiler\r\n\r\n";

        StringBuilder mf = new StringBuilder(main);
        List<String> sections = new ArrayList<String>();

        for (Map.Entry<String, byte[]> e : entries.entrySet()) {
            String section = "Name: " + e.getKey() + "\r\nSHA-256-Digest: " + b64(sha256(e.getValue())) + "\r\n\r\n";
            sections.add(section);
            mf.append(section);
        }

        byte[] manifest = utf8(mf.toString());

        StringBuilder sf = new StringBuilder();
        sf.append("Signature-Version: 1.0\r\n");
        sf.append("Created-By: Duiyu Compiler\r\n");
        sf.append("SHA-256-Digest-Manifest: ").append(b64(sha256(manifest))).append("\r\n");
        sf.append("SHA-256-Digest-Manifest-Main-Attributes: ").append(b64(sha256(utf8(main)))).append("\r\n\r\n");
        for (String s : sections) {
            sf.append("Name: ").append(s.substring(6, s.indexOf("\r\n"))).append("\r\n");
            sf.append("SHA-256-Digest: ").append(b64(sha256(utf8(s)))).append("\r\n\r\n");
        }
        byte[] sfBytes = utf8(sf.toString());

        byte[] sig = Pkcs7.sign(sfBytes, key, cert);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ZipOutputStream zip = new ZipOutputStream(out);
        for (Map.Entry<String, byte[]> e : entries.entrySet()) {
            ZipEntry ze = new ZipEntry(e.getKey());
            ze.setTime(1577836800000L);
            zip.putNextEntry(ze);
            zip.write(e.getValue());
            zip.closeEntry();
        }
        String[] names = {"META-INF/MANIFEST.MF", "META-INF/CERT.SF", "META-INF/CERT.RSA"};
        byte[][] datas = {manifest, sfBytes, sig};
        for (int i = 0; i < names.length; i++) {
            ZipEntry ze = new ZipEntry(names[i]);
            ze.setTime(1577836800000L);
            zip.putNextEntry(ze);
            zip.write(datas[i]);
            zip.closeEntry();
        }
        zip.finish();
        zip.close();
        return out.toByteArray();
    }

    static byte[] sha256(byte[] b) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(b);
    }

    static String b64(byte[] b) {
        return encode(b);
    }

    private static final char[] B64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray();

    static String encode(byte[] data) {
        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i + 2 < data.length) {
            int v = ((data[i] & 0xff) << 16) | ((data[i + 1] & 0xff) << 8) | (data[i + 2] & 0xff);
            sb.append(B64[(v >> 18) & 63]).append(B64[(v >> 12) & 63]).append(B64[(v >> 6) & 63]).append(B64[v & 63]);
            i += 3;
        }
        int left = data.length - i;
        if (left == 1) {
            int v = (data[i] & 0xff) << 16;
            sb.append(B64[(v >> 18) & 63]).append(B64[(v >> 12) & 63]).append("==");
        } else if (left == 2) {
            int v = ((data[i] & 0xff) << 16) | ((data[i + 1] & 0xff) << 8);
            sb.append(B64[(v >> 18) & 63]).append(B64[(v >> 12) & 63]).append(B64[(v >> 6) & 63]).append('=');
        }
        return sb.toString();
    }

    static byte[] utf8(String s) throws Exception {
        return s.getBytes("UTF-8");
    }
}