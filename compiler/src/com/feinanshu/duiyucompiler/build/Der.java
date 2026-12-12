package com.feinanshu.duiyucompiler.build;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;

class Der {

    static final byte[] OID_SIGNED_DATA = {0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x07, 0x02};
    static final byte[] OID_DATA = {0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x07, 0x01};
    static final byte[] OID_SHA256 = {0x06, 0x09, 0x60, (byte) 0x86, 0x48, 0x01, 0x65, 0x03, 0x04, 0x02, 0x01};
    static final byte[] OID_CONTENT_TYPE = {0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x09, 0x03};
    static final byte[] OID_MESSAGE_DIGEST = {0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x09, 0x04};
    static final byte[] OID_SHA256_RSA = {0x06, 0x09, 0x2a, (byte) 0x86, 0x48, (byte) 0x86, (byte) 0xf7, 0x0d, 0x01, 0x01, 0x0b};

    static byte[] cat(byte[]... parts) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (byte[] p : parts) {
            o.write(p, 0, p.length);
        }
        return o.toByteArray();
    }

    static byte[] wrap(int tag, byte[] content) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        o.write(tag);
        int n = content.length;
        if (n < 0x80) {
            o.write(n);
        } else if (n < 0x100) {
            o.write(0x81);
            o.write(n);
        } else if (n < 0x10000) {
            o.write(0x82);
            o.write((n >> 8) & 0xff);
            o.write(n & 0xff);
        } else {
            o.write(0x83);
            o.write((n >> 16) & 0xff);
            o.write((n >> 8) & 0xff);
            o.write(n & 0xff);
        }
        o.write(content, 0, content.length);
        return o.toByteArray();
    }

    static byte[] seq(byte[]... parts) {
        return wrap(0x30, cat(parts));
    }

    static byte[] set(byte[]... parts) {
        return wrap(0x31, cat(parts));
    }

    static byte[] ctx0(byte[] content) {
        return wrap(0xa0, content);
    }

    static byte[] octet(byte[] b) {
        return wrap(0x04, b);
    }

    static byte[] nul() {
        return new byte[]{0x05, 0x00};
    }

    static byte[] integer(int v) {
        return integer(BigInteger.valueOf(v));
    }

    static byte[] integer(BigInteger v) {
        byte[] b = v.toByteArray();
        return wrap(0x02, b);
    }
}