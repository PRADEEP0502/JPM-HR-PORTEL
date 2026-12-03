package com.jpm.hrms.candidate;

import com.jpm.hrms.common.ApiException;
import com.jpm.hrms.communication.EmailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * One-time code the portal itself emails to the candidate, so they confirm they agree to the Aadhaar check.
 * This is NOT UIDAI's Aadhaar OTP: it proves the candidate can read their own email, nothing about the Aadhaar number.
 * Codes live only in memory (a restart just means sending a new one).
 */
@Service
public class AadhaarOtpService {
    static final Duration CODE_LIFETIME = Duration.ofMinutes(5);
    static final Duration RESEND_AFTER = Duration.ofSeconds(30);
    /** How long a confirmed code can still be attached to the check HR saves. */
    static final Duration CONFIRMATION_LIFETIME = Duration.ofMinutes(30);
    static final int MAX_ATTEMPTS = 5;

    public record OtpSent(String sentTo, long expiresInSeconds, long resendInSeconds) {
    }

    public record Confirmation(String sentTo, Instant confirmedAt) {
    }

    private static final class Pending {
        final byte[] code;
        final String email;
        final Instant sentAt;
        int attempts;

        Pending(String code, String email, Instant sentAt) {
            this.code = code.getBytes(StandardCharsets.UTF_8);
            this.email = email;
            this.sentAt = sentAt;
        }
    }

    private record Confirmed(String email, Instant at) {
    }

    private final Map<Long, Pending> pending = new ConcurrentHashMap<>();
    private final Map<Long, Confirmed> confirmed = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final EmailSender email;
    private final Clock clock;

    public AadhaarOtpService(EmailSender email, Clock clock) {
        this.email = email;
        this.clock = clock;
    }

    public synchronized OtpSent send(Candidate c) {
        String to = c.getEmail() == null ? null : c.getEmail().trim();
        if (!StringUtils.hasText(to)) throw ApiException.badRequest("The candidate has no email address");
        if (!email.isConfigured()) throw ApiException.badRequest("Email service is not configured on the server");
        Instant now = clock.instant();
        Pending previous = pending.get(c.getId());
        if (previous != null && now.isBefore(previous.sentAt.plus(RESEND_AFTER))) {
            long wait = Duration.between(now, previous.sentAt.plus(RESEND_AFTER)).toSeconds() + 1;
            throw ApiException.badRequest("Please wait " + wait + " seconds before sending another code");
        }
        String code = String.format("%06d", random.nextInt(1_000_000));
        try {
            email.send(to, "Your confirmation code: " + code,
                    "Hello " + c.getFullName() + ",\n\n"
                            + "Your confirmation code for the Aadhaar document check by our HR team is " + code + ".\n"
                            + "It is valid for " + CODE_LIFETIME.toMinutes() + " minutes. Tell it to HR only if you agree to the check.\n\n"
                            + "This code is sent by the company's HR portal. It is not an Aadhaar / UIDAI OTP.\n\n"
                            + email.fromName());
        } catch (EmailSender.EmailException e) {
            throw ApiException.badRequest(e.getMessage());
        }
        pending.put(c.getId(), new Pending(code, to, now));
        confirmed.remove(c.getId());
        return new OtpSent(mask(to), CODE_LIFETIME.toSeconds(), RESEND_AFTER.toSeconds());
    }

    public synchronized Confirmation confirm(Long candidateId, String code) {
        Instant now = clock.instant();
        Pending p = pending.get(candidateId);
        if (p == null) throw ApiException.badRequest("Send a code first");
        if (now.isAfter(p.sentAt.plus(CODE_LIFETIME))) {
            pending.remove(candidateId);
            throw ApiException.badRequest("The code has expired. Send a new one");
        }
        if (!MessageDigest.isEqual(p.code, code.getBytes(StandardCharsets.UTF_8))) {
            if (++p.attempts >= MAX_ATTEMPTS) {
                pending.remove(candidateId);
                throw ApiException.badRequest("Too many wrong attempts. Send a new code");
            }
            throw ApiException.badRequest("Wrong code. " + (MAX_ATTEMPTS - p.attempts) + " attempts left");
        }
        pending.remove(candidateId);
        confirmed.put(candidateId, new Confirmed(p.email, now));
        return new Confirmation(mask(p.email), now);
    }

    /** The recent confirmation for this candidate, if any; it can be used only once. */
    synchronized Confirmation take(Long candidateId) {
        Confirmed c = confirmed.remove(candidateId);
        if (c == null || clock.instant().isAfter(c.at().plus(CONFIRMATION_LIFETIME))) return null;
        return new Confirmation(mask(c.email()), c.at());
    }

    static String mask(String address) {
        int at = address.indexOf('@');
        if (at < 1) return "***";
        return address.substring(0, Math.min(2, at)) + "***" + address.substring(at);
    }
}
