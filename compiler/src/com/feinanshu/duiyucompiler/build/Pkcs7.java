package com.feinanshu.duiyucompiler.build;

import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.cert.X509Certificate;

class Pkcs7 {

    static byte[] sign(byte[] content, PrivateKey key, X509Certificate cert) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(content);

        byte[] algSha = Der.seq(Der.OID_SHA256, Der.nul());

        byte[] attrContentType = Der.seq(Der.OID_CONTENT_TYPE, Der.set(Der.OID_DATA));
        byte[] attrDigest = Der.seq(Der.OID_MESSAGE_DIGEST, Der.set(Der.octet(digest)));
        byte[] attrs = Der.cat(attrContentType, attrDigest);

        Signature sg = Signature.getInstance("SHA256withRSA");
        sg.initSign(key);
        sg.update(Der.set(attrs));
        byte[] sig = sg.sign();

        byte[] issuer = cert.getIssuerX500Principal().getEncoded();

        byte[] signerInfo = Der.seq(
                Der.integer(1),
                Der.seq(issuer, Der.integer(cert.getSerialNumber())),
                algSha,
                Der.ctx0(attrs),
                Der.seq(Der.OID_SHA256_RSA, Der.nul()),
                Der.octet(sig));

        byte[] signedData = Der.seq(
                Der.integer(1),
                Der.set(algSha),
                Der.seq(Der.OID_DATA),
                Der.ctx0(cert.getEncoded()),
                Der.set(signerInfo));

        return Der.seq(Der.OID_SIGNED_DATA, Der.ctx0(signedData));
    }
}