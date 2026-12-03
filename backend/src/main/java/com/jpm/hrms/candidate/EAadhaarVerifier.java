package com.jpm.hrms.candidate;

import com.jpm.hrms.common.ApiException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.text.PDFTextStripper;
import org.bouncycastle.asn1.x500.RDN;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.asn1.x500.style.BCStyle;
import org.bouncycastle.asn1.x500.style.IETFUtils;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.CertPathBuilder;
import java.security.cert.CertStore;
import java.security.cert.CertificateFactory;
import java.security.cert.CollectionCertStoreParameters;
import java.security.cert.PKIXBuilderParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509CertSelector;
import java.security.cert.X509Certificate;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Checks an e-Aadhaar PDF downloaded from UIDAI. It passes only when the whole file carries a valid digital signature
 * by UIDAI that chains to a configured trusted certificate, and the name and date of birth in it match the application.
 * The PDF and its password are used in memory only; nothing is stored.
 */
@Component
public class EAadhaarVerifier {
    private static final String UIDAI = "UNIQUE IDENTIFICATION AUTHORITY OF INDIA";
    private static final Pattern MASKED = Pattern.compile("[Xx]{4}\\s?[Xx]{4}\\s?(\\d{4})(?!\\d)");
    /** A 12 digit number in groups of 4; the lookarounds skip the 16 digit Virtual ID. */
    private static final Pattern FULL = Pattern.compile("(?<!\\d)(?<!\\d )\\d{4} \\d{4} (\\d{4})(?! ?\\d)");

    /** Last 4 digits of the Aadhaar number, or null when they could not be read. */
    public record Result(String last4) {
    }

    private final String trustPath;
    private final BouncyCastleProvider provider = new BouncyCastleProvider();

    @Autowired
    public EAadhaarVerifier(@Value("${AADHAAR_TRUST_CERT:}") String trustPath) {
        this.trustPath = trustPath;
    }

    public Result verify(byte[] pdf, String password, String fullName, LocalDate dateOfBirth) {
        Set<TrustAnchor> anchors = trustAnchors();
        if (dateOfBirth == null) throw ApiException.badRequest("Add the candidate's date of birth to the application first");
        try (PDDocument doc = Loader.loadPDF(pdf, password == null ? "" : password)) {
            checkSignature(doc, pdf, anchors);
            String text = new PDFTextStripper().getText(doc);
            checkDetails(text, fullName, dateOfBirth);
            return new Result(last4(text));
        } catch (InvalidPasswordException e) {
            throw ApiException.badRequest("Wrong PDF password");
        } catch (IOException e) {
            throw ApiException.badRequest("This file could not be read as a PDF");
        }
    }

    private Set<TrustAnchor> trustAnchors() {
        if (!StringUtils.hasText(trustPath)) {
            throw ApiException.badRequest("e-Aadhaar checking is not set up: set AADHAAR_TRUST_CERT on the server");
        }
        try (InputStream in = Files.newInputStream(Path.of(trustPath.trim()))) {
            Set<TrustAnchor> anchors = CertificateFactory.getInstance("X.509").generateCertificates(in).stream()
                    .map(c -> new TrustAnchor((X509Certificate) c, null))
                    .collect(Collectors.toSet());
            if (anchors.isEmpty()) throw ApiException.badRequest("AADHAAR_TRUST_CERT holds no certificate");
            return anchors;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("The certificate file in AADHAAR_TRUST_CERT could not be read");
        }
    }

    private void checkSignature(PDDocument doc, byte[] pdf, Set<TrustAnchor> anchors) throws IOException {
        List<PDSignature> signatures = doc.getSignatureDictionaries();
        if (signatures.size() != 1) {
            throw ApiException.badRequest("This is not an original e-Aadhaar PDF: it has no single digital signature");
        }
        PDSignature signature = signatures.get(0);
        int[] range = signature.getByteRange();
        // The signature must cover every byte except itself, so nothing can have been added or changed.
        if (range.length != 4 || range[0] != 0 || range[1] <= 0 || range[2] <= range[1] || range[3] < 0
                || (long) range[2] + range[3] != pdf.length || pdf[range[1]] != '<' || pdf[range[2] - 1] != '>') {
            throw ApiException.badRequest("The PDF was changed after it was signed");
        }
        try {
            CMSSignedData cms = new CMSSignedData(new CMSProcessableByteArray(signature.getSignedContent(pdf)),
                    signature.getContents(pdf));
            SignerInformation signer = cms.getSignerInfos().getSigners().iterator().next();
            @SuppressWarnings("unchecked")
            X509CertificateHolder holder = (X509CertificateHolder) cms.getCertificates().getMatches(signer.getSID()).iterator().next();
            JcaX509CertificateConverter converter = new JcaX509CertificateConverter().setProvider(provider);
            X509Certificate certificate = converter.getCertificate(holder);
            if (!signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider(provider).build(certificate))) {
                throw ApiException.badRequest("The PDF's digital signature is not valid");
            }
            List<X509Certificate> included = new ArrayList<>();
            for (X509CertificateHolder h : cms.getCertificates().getMatches(null)) included.add(converter.getCertificate(h));
            checkTrusted(certificate, included, anchors);
            if (!isUidai(holder.getSubject())) throw ApiException.badRequest("The PDF is not signed by UIDAI");
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("The PDF's digital signature is not valid");
        }
    }

    private static void checkTrusted(X509Certificate signer, List<X509Certificate> included, Set<TrustAnchor> anchors) {
        try {
            signer.checkValidity();
            if (anchors.stream().anyMatch(a -> a.getTrustedCert().equals(signer))) return;
            X509CertSelector target = new X509CertSelector();
            target.setCertificate(signer);
            PKIXBuilderParameters params = new PKIXBuilderParameters(anchors, target);
            params.addCertStore(CertStore.getInstance("Collection", new CollectionCertStoreParameters(included)));
            params.setRevocationEnabled(false);
            CertPathBuilder.getInstance("PKIX").build(params);
        } catch (Exception e) {
            throw ApiException.badRequest("The PDF's signing certificate is not trusted or has expired");
        }
    }

    private static boolean isUidai(X500Name subject) {
        return Arrays.stream(new org.bouncycastle.asn1.ASN1ObjectIdentifier[]{BCStyle.O, BCStyle.CN})
                .flatMap(type -> Arrays.stream(subject.getRDNs(type)))
                .map(RDN::getFirst)
                .anyMatch(v -> IETFUtils.valueToString(v.getValue()).toUpperCase(Locale.ROOT).contains(UIDAI));
    }

    static void checkDetails(String text, String fullName, LocalDate dateOfBirth) {
        String name = letters(fullName);
        // A whole line must be the name, so a relative named in the address does not count.
        boolean nameFound = !name.isEmpty() && text.lines().anyMatch(line -> letters(line).equals(name));
        String dob = dateOfBirth.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        boolean dobFound = Pattern.compile("(?i)(DOB|Date of Birth)\\D{0,15}" + Pattern.quote(dob)).matcher(text).find();
        if (nameFound && dobFound) return;
        String what = !nameFound && !dobFound ? "Name and date of birth do" : !nameFound ? "Name does" : "Date of birth does";
        throw ApiException.badRequest(what + " not match the application. Nothing was saved; check by hand");
    }

    static String last4(String text) {
        for (Pattern p : List.of(MASKED, FULL)) {
            Matcher m = p.matcher(text);
            if (m.find()) return m.group(1);
        }
        return null;
    }

    private static String letters(String s) {
        return s == null ? "" : s.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
    }
}
