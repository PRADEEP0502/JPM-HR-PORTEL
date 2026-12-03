package com.jpm.hrms.candidate;

import com.jpm.hrms.common.ApiException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedDataGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Uses a throwaway test certificate; a real e-Aadhaar is never committed. */
class EAadhaarVerifierTest {
    private static final LocalDate DOB = LocalDate.of(1997, 3, 12);

    @TempDir
    Path dir;

    private record Signer(KeyPair keys, X509Certificate certificate) {
    }

    private static Signer signer(String commonName) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keys = generator.generateKeyPair();
        X500Name name = new X500Name("CN=" + commonName);
        var builder = new JcaX509v3CertificateBuilder(name, BigInteger.ONE,
                Date.from(Instant.now().minus(1, ChronoUnit.DAYS)), Date.from(Instant.now().plus(1, ChronoUnit.DAYS)),
                name, keys.getPublic());
        ContentSigner content = new JcaContentSignerBuilder("SHA256withRSA").build(keys.getPrivate());
        return new Signer(keys, new JcaX509CertificateConverter().getCertificate(builder.build(content)));
    }

    private static byte[] signedPdf(Signer s) throws Exception {
        ByteArrayOutputStream plain = new ByteArrayOutputStream();
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream out = new PDPageContentStream(doc, page)) {
                out.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                out.beginText();
                out.setLeading(16);
                out.newLineAtOffset(50, 700);
                for (String line : List.of("Asha Kumar", "DOB: 12/03/1997", "XXXX XXXX 4321")) {
                    out.showText(line);
                    out.newLine();
                }
                out.endText();
            }
            doc.save(plain);
        }
        ByteArrayOutputStream signed = new ByteArrayOutputStream();
        try (PDDocument doc = org.apache.pdfbox.Loader.loadPDF(plain.toByteArray())) {
            PDSignature signature = new PDSignature();
            signature.setFilter(PDSignature.FILTER_ADOBE_PPKLITE);
            signature.setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED);
            doc.addSignature(signature, content -> {
                try {
                    var generator = new CMSSignedDataGenerator();
                    generator.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().build())
                            .build(new JcaContentSignerBuilder("SHA256withRSA").build(s.keys().getPrivate()), s.certificate()));
                    generator.addCertificates(new JcaCertStore(List.of(s.certificate())));
                    return generator.generate(new CMSProcessableByteArray(content.readAllBytes()), false).getEncoded();
                } catch (Exception e) {
                    throw new IOException(e);
                }
            });
            doc.saveIncremental(signed);
        }
        return signed.toByteArray();
    }

    private EAadhaarVerifier trusting(Signer s) throws Exception {
        Path pem = Files.writeString(dir.resolve("trust.pem"), "-----BEGIN CERTIFICATE-----\n"
                + Base64.getMimeEncoder().encodeToString(s.certificate().getEncoded()) + "\n-----END CERTIFICATE-----\n");
        return new EAadhaarVerifier(pem.toString());
    }

    @Test
    void acceptsAMatchingSignedPdf() throws Exception {
        Signer uidai = signer("DS Unique Identification Authority of India TEST");
        assertThat(trusting(uidai).verify(signedPdf(uidai), "", "ASHA KUMAR", DOB).last4()).isEqualTo("4321");
    }

    @Test
    void rejectsOtherDetails() throws Exception {
        Signer uidai = signer("DS Unique Identification Authority of India TEST");
        byte[] pdf = signedPdf(uidai);
        assertThatThrownBy(() -> trusting(uidai).verify(pdf, "", "Ravi Kumar", DOB))
                .isInstanceOf(ApiException.class).hasMessageContaining("Name does not match");
    }

    @Test
    void rejectsAChangedFile() throws Exception {
        Signer uidai = signer("DS Unique Identification Authority of India TEST");
        byte[] pdf = signedPdf(uidai);
        byte[] longer = java.util.Arrays.copyOf(pdf, pdf.length + 1);
        longer[pdf.length] = '\n';
        assertThatThrownBy(() -> trusting(uidai).verify(longer, "", "Asha Kumar", DOB)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsAnUntrustedOrNonUidaiSigner() throws Exception {
        Signer uidai = signer("DS Unique Identification Authority of India TEST");
        Signer forger = signer("DS Unique Identification Authority of India TEST");
        byte[] forged = signedPdf(forger);
        assertThatThrownBy(() -> trusting(uidai).verify(forged, "", "Asha Kumar", DOB)).hasMessageContaining("not trusted");
        Signer someoneElse = signer("Some Company");
        byte[] other = signedPdf(someoneElse);
        assertThatThrownBy(() -> trusting(someoneElse).verify(other, "", "Asha Kumar", DOB)).hasMessageContaining("not signed by UIDAI");
    }
}
