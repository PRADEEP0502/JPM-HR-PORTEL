package com.jpm.hrms.communication;

import com.jpm.hrms.audit.AuditService;
import com.jpm.hrms.candidate.Candidate;
import com.jpm.hrms.candidate.CandidateRepository;
import com.jpm.hrms.common.ApiException;
import com.jpm.hrms.department.Department;
import com.jpm.hrms.department.DepartmentDirectory;
import com.jpm.hrms.communication.Communication.Channel;
import com.jpm.hrms.communication.Communication.Status;
import com.jpm.hrms.communication.CommunicationDtos.CallStarted;
import com.jpm.hrms.communication.CommunicationDtos.CommunicationResponse;
import com.jpm.hrms.communication.CommunicationDtos.ComposeResponse;
import com.jpm.hrms.communication.CommunicationDtos.ContactInfo;
import com.jpm.hrms.communication.CommunicationDtos.EmailDraft;
import com.jpm.hrms.communication.CommunicationDtos.EmailServiceStatus;
import com.jpm.hrms.communication.CommunicationDtos.InterviewSummary;
import com.jpm.hrms.communication.CommunicationDtos.InterviewerDraft;
import com.jpm.hrms.communication.CommunicationDtos.PreviewResponse;
import com.jpm.hrms.communication.CommunicationDtos.PurposeTemplates;
import com.jpm.hrms.communication.CommunicationDtos.SettingsRequest;
import com.jpm.hrms.communication.CommunicationDtos.SettingsResponse;
import com.jpm.hrms.communication.CommunicationDtos.TemplateRequest;
import com.jpm.hrms.communication.CommunicationDtos.TemplateResponse;
import com.jpm.hrms.communication.CommunicationDtos.TemplatesOverview;
import com.jpm.hrms.communication.CommunicationDtos.TestEmailResult;
import com.jpm.hrms.communication.CommunicationDtos.WhatsAppDraft;
import com.jpm.hrms.communication.CommunicationDtos.WhatsAppPrepared;
import com.jpm.hrms.communication.ContactValidator.EmailCheck;
import com.jpm.hrms.communication.ContactValidator.PhoneCheck;
import com.jpm.hrms.communication.MessageTemplate.TemplateChannel;
import com.jpm.hrms.communication.TemplateRenderer.MissingValuesException;
import com.jpm.hrms.geo.HomeDistanceService;
import com.jpm.hrms.interview.Interview;
import com.jpm.hrms.interview.InterviewQuestionGuide;
import com.jpm.hrms.interview.InterviewRepository;
import com.jpm.hrms.user.AppUser;
import com.jpm.hrms.user.AppUserRepository;
import org.springframework.data.mongodb.core.MongoOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.Objects;

@Service
public class CommunicationService {

    /** Approved default wording (the company name, venue, location link and signature come from settings). */
    static final String DEFAULT_EMAIL_SUBJECT = "Interview Invitation – JPM";
    static final String DEFAULT_EMAIL_BODY = """
            Dear {{CandidateName}},

            Greetings from {{CompanyName}}!

            Your interview has been scheduled for the {{Department}} Department.

            Interview Details

            📅 Date: {{InterviewDate}}
            ⏰ Time: {{InterviewTime}}
            📍 Venue: {{Venue}}
            🏢 Department: {{Department}}

            📌 Company Location:
            {{LocationLink}}

            Please use the Google Maps link above to find the company location and plan your visit accordingly.

            Kindly confirm your availability for the interview.

            📞 Contact: 7825945863

            Best regards,
            {{HRSignature}}""";
    /** Same wording; the greeting, heading and labels are bold using WhatsApp's *text* formatting. */
    static final String DEFAULT_WHATSAPP_BODY = DEFAULT_EMAIL_BODY
            .replace("Dear {{CandidateName}},", "*Dear {{CandidateName}},*")
            .replace("\nInterview Details\n", "\n*Interview Details*\n")
            .replaceAll("(?m)^(\\S+ )(Date|Time|Venue|Department|Company Location|Contact):", "$1*$2:*");

    /** The wording before the contact number was added. Live templates still on it are upgraded on start. */
    static final String NO_CONTACT_EMAIL_BODY = DEFAULT_EMAIL_BODY.replace("📞 Contact: 7825945863\n\n", "");
    static final String NO_CONTACT_WHATSAPP_BODY = DEFAULT_WHATSAPP_BODY.replace("📞 *Contact:* 7825945863\n\n", "");

    /** The first invitation wording, before the location link. Live templates still on it are upgraded on start. */
    static final String PREVIOUS_EMAIL_BODY = """
            Dear {{CandidateName}},

            Greetings from {{CompanyName}}!

            Your interview has been scheduled for the {{Department}} department.

            Interview Details

            Date: {{InterviewDate}}
            Time: {{InterviewTime}}
            Venue: {{Venue}}
            Department: {{Department}}

            Please confirm your availability for the interview.

            Best regards,
            {{HRSignature}}""";
    static final String PREVIOUS_WHATSAPP_BODY = PREVIOUS_EMAIL_BODY.replace("\nInterview Details\n", "\n*Interview Details*\n");

    private static final Map<String, String> FRIENDLY = Map.of(
            TemplateRenderer.CANDIDATE_NAME, "candidate name",
            TemplateRenderer.DEPARTMENT, "department (assign one on the candidate's profile)",
            TemplateRenderer.POSITION, "post (set the sub-work or department on the candidate's profile)",
            TemplateRenderer.INTERVIEW_DATE, "interview date",
            TemplateRenderer.INTERVIEW_TIME, "interview time",
            TemplateRenderer.VENUE, "interview venue (Settings → Communication)",
            TemplateRenderer.LOCATION_LINK, "company location link (Settings → Communication)",
            TemplateRenderer.COMPANY_NAME, "company name (Settings → Communication)",
            TemplateRenderer.HR_SIGNATURE, "HR signature (Settings → Communication)",
            TemplateRenderer.JOINING_DATE, "joining date (set it on the candidate's profile, or with the status Selected / Joined)");

    private static final DateTimeFormatter JOINING_DATE_FMT = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH);

    private final CommunicationSettingsRepository settingsRepo;
    private final MessageTemplateRepository templates;
    private final CommunicationRepository communications;
    private final CandidateRepository candidates;
    private final DepartmentDirectory depts;
    private final InterviewRepository interviews;
    private final AppUserRepository users;
    private final EmailSender email;
    private final HomeDistanceService homes;
    private final AuditService audit;
    private final MongoOperations mongo;
    private final Clock clock;
    private final DateTimeFormatter dateFmt;
    private final DateTimeFormatter timeFmt;
    private final ZoneId zone;

    public CommunicationService(CommunicationSettingsRepository settingsRepo, MessageTemplateRepository templates,
                                CommunicationRepository communications, CandidateRepository candidates,
                                DepartmentDirectory depts, InterviewRepository interviews, EmailSender email,
                                HomeDistanceService homes, AuditService audit, MongoOperations mongo, Clock clock, ZoneId businessZone,
                                AppUserRepository users) {
        this.users = users;
        this.mongo = mongo;
        this.settingsRepo = settingsRepo;
        this.templates = templates;
        this.communications = communications;
        this.candidates = candidates;
        this.depts = depts;
        this.interviews = interviews;
        this.email = email;
        this.homes = homes;
        this.audit = audit;
        this.clock = clock;
        this.zone = businessZone;
        this.dateFmt = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH).withZone(businessZone);
        this.timeFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH).withZone(businessZone);
    }

    // ================================================================ settings & templates

    /**
     * Creates the settings document and version 1 of every purpose's templates on first start. Templates saved
     * before purposes existed are interview invitations.
     */
    public void ensureDefaults() {
        if (!settingsRepo.existsById(CommunicationSettings.SINGLETON_ID)) {
            CommunicationSettings s = new CommunicationSettings();
            s.setUpdatedBy(AuditService.SYSTEM_ACTOR);
            settingsRepo.save(s);
        }
        mongo.updateMulti(new Query(Criteria.where("purpose").exists(false)),
                new Update().set("purpose", TemplatePurpose.INTERVIEW_INVITATION.name()), MessageTemplate.class);
        for (TemplatePurpose p : TemplatePurpose.values()) {
            DefaultTemplates.Wording w = DefaultTemplates.ALL.get(p);
            if (templates.maxVersion(p, TemplateChannel.WHATSAPP) == 0) {
                templates.save(new MessageTemplate(p, TemplateChannel.WHATSAPP, 1, null, w.whatsappBody(), AuditService.SYSTEM_ACTOR));
            }
            if (templates.maxVersion(p, TemplateChannel.EMAIL) == 0) {
                templates.save(new MessageTemplate(p, TemplateChannel.EMAIL, 1, w.emailSubject(), w.body(), AuditService.SYSTEM_ACTOR));
            }
        }
        TemplatePurpose invite = TemplatePurpose.INTERVIEW_INVITATION;
        upgradeUnchanged(invite, TemplateChannel.WHATSAPP, PREVIOUS_WHATSAPP_BODY, DEFAULT_WHATSAPP_BODY, null, "adds the company location link");
        upgradeUnchanged(invite, TemplateChannel.EMAIL, PREVIOUS_EMAIL_BODY, DEFAULT_EMAIL_BODY, null, "adds the company location link");
        upgradeUnchanged(invite, TemplateChannel.WHATSAPP, NO_CONTACT_WHATSAPP_BODY, DEFAULT_WHATSAPP_BODY, null, "adds the contact number");
        upgradeUnchanged(invite, TemplateChannel.EMAIL, NO_CONTACT_EMAIL_BODY, DEFAULT_EMAIL_BODY, null, "adds the contact number");
        DefaultTemplates.Wording joining = DefaultTemplates.ALL.get(TemplatePurpose.JOINING);
        for (String previous : DefaultTemplates.PREVIOUS_JOINING_BODIES) {
            String previousWhatsapp = new DefaultTemplates.Wording(null, previous).whatsappBody();
            upgradeUnchanged(TemplatePurpose.JOINING, TemplateChannel.WHATSAPP, previousWhatsapp, joining.whatsappBody(), null,
                    "adds the joining date in a more formal wording");
            upgradeUnchanged(TemplatePurpose.JOINING, TemplateChannel.EMAIL, previous, joining.body(), joining.emailSubject(),
                    "adds the joining date in a more formal wording");
        }
    }

    /**
     * Moves a template still on an old default wording to the new default; wording an admin changed is kept.
     * {@code nextSubject} replaces the subject only when it is still the original default one (null keeps the subject).
     */
    private void upgradeUnchanged(TemplatePurpose p, TemplateChannel channel, String previous, String next, String nextSubject, String what) {
        templates.findFirstByPurposeAndChannelAndActiveTrueOrderByVersionDesc(p, channel)
                .filter(t -> normalized(t.getBody()).equals(normalized(previous)))
                .ifPresent(current -> {
                    current.setActive(false);
                    templates.save(current);
                    MessageTemplate upgraded = templates.save(new MessageTemplate(p, channel, templates.maxVersion(p, channel) + 1,
                            nextSubject != null && DefaultTemplates.PREVIOUS_JOINING_SUBJECT.equals(current.getSubject()) ? nextSubject : current.getSubject(),
                            next, AuditService.SYSTEM_ACTOR));
                    audit.recordAs(AuditService.SYSTEM_ACTOR, "TEMPLATE_UPDATED", "TEMPLATE", upgraded.getId(), p.label + " " + channel
                            + " template version " + upgraded.getVersion() + " " + what + " (replaces version "
                            + current.getVersion() + ")");
                });
    }

    /** Wording compared without line-ending or trailing-space differences. */
    private static String normalized(String text) {
        return text == null ? "" : text.replace("\r\n", "\n").lines().map(String::stripTrailing).collect(Collectors.joining("\n")).strip();
    }

    CommunicationSettings settings() {
        return settingsRepo.findById(CommunicationSettings.SINGLETON_ID)
                .orElseThrow(() -> new ApiException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE, "Communication settings are not initialised"));
    }

    MessageTemplate activeTemplate(TemplatePurpose purpose, TemplateChannel channel) {
        return templates.findFirstByPurposeAndChannelAndActiveTrueOrderByVersionDesc(purpose, channel)
                .orElseThrow(() -> ApiException.badRequest("No approved " + channel.name().toLowerCase() + " template exists for "
                        + purpose.label.toLowerCase()));
    }

    public SettingsResponse getSettings() {
        return SettingsResponse.from(settings());
    }

    public SettingsResponse updateSettings(SettingsRequest req, String actor) {
        CommunicationSettings s = settings();
        s.setCompanyName(req.companyName().trim());
        s.setDefaultVenue(req.defaultVenue().trim());
        s.setLocationLink(req.locationLink() == null || req.locationLink().isBlank() ? null : req.locationLink().trim());
        String pinLink = trimToNull(req.companyPinLink());
        if (pinLink != null && !pinLink.equals(s.getCompanyPinLink())) {
            var pin = homes.resolve(pinLink);
            if (!pin.found()) throw ApiException.badRequest("Map pin for distances: " + pin.problem());
        }
        s.setCompanyPinLink(pinLink);
        String scriptUrl = trimToNull(req.roadScriptUrl());
        boolean scriptChanged = !Objects.equals(scriptUrl, s.getRoadScriptUrl());
        if (scriptChanged && scriptUrl != null) {
            String problem = homes.checkRoadScript(scriptUrl);
            if (problem != null) throw ApiException.badRequest("Google road distance link: " + problem);
        }
        s.setRoadScriptUrl(scriptUrl);
        s.setHrSignature(req.hrSignature().trim().replace("\r\n", "\n"));
        s.setDefaultCountryCode(req.defaultCountryCode().trim());
        s.setUpdatedBy(actor);
        settingsRepo.save(s);
        // a new location link moves the company pin, so every candidate's distance is worked out again
        if (!Objects.equals(s.getCompanyPinSource(), s.pinSource())) homes.refreshCompanyPin(s);
        else if (scriptChanged) homes.redoRoads();
        audit.record("COMM_SETTINGS_UPDATED", "SETTINGS", s.getId(),
                "Company \"" + s.getCompanyName() + "\", venue \"" + s.getDefaultVenue() + "\", country code +" + s.getDefaultCountryCode());
        return SettingsResponse.from(s);
    }

    public TemplatesOverview overview() {
        List<PurposeTemplates> purposes = new ArrayList<>();
        for (TemplatePurpose p : TemplatePurpose.values()) {
            purposes.add(new PurposeTemplates(p, p.label, p.needsInterview, p.required(),
                    TemplateResponse.from(activeTemplate(p, TemplateChannel.WHATSAPP)),
                    TemplateResponse.from(activeTemplate(p, TemplateChannel.EMAIL))));
        }
        return new TemplatesOverview(purposes, SettingsResponse.from(settings()), TemplateRenderer.PLACEHOLDERS,
                TemplateRenderer.INTERVIEW_PLACEHOLDERS, emailStatus());
    }

    public EmailServiceStatus emailStatus() {
        return new EmailServiceStatus(email.isConfigured(), email.providerName(), email.fromAddress(), email.fromName());
    }

    public List<TemplateResponse> history(TemplatePurpose purpose, TemplateChannel channel) {
        return templates.findByPurposeAndChannelOrderByVersionDesc(purpose, channel).stream().map(TemplateResponse::from).toList();
    }

    /** Saves a new approved version. Earlier versions stay in the database for the communication history. */
    public TemplateResponse saveTemplate(TemplateRequest req, String actor) {
        TemplatePurpose purpose = req.purposeOrDefault();
        String subject = req.channel() == TemplateChannel.EMAIL ? trimToNull(req.subject()) : null;
        if (req.channel() == TemplateChannel.EMAIL && subject == null) throw ApiException.badRequest("Email subject is required");
        String body = req.body().replace("\r\n", "\n").strip();
        List<String> problems = TemplateRenderer.validate(purpose, subject, body);
        if (!problems.isEmpty()) throw ApiException.badRequest(String.join("; ", problems));
        MessageTemplate current = activeTemplate(purpose, req.channel());
        if (current.getBody().equals(body) && Objects.equals(current.getSubject(), subject)) {
            throw ApiException.badRequest("No changes to save - this is already the approved template");
        }
        current.setActive(false);
        templates.save(current);
        MessageTemplate next = templates.save(new MessageTemplate(purpose, req.channel(),
                templates.maxVersion(purpose, req.channel()) + 1, subject, body, actor));
        audit.record("TEMPLATE_UPDATED", "TEMPLATE", next.getId(), purpose.label + " " + req.channel() + " template version "
                + next.getVersion() + " approved (replaces version " + current.getVersion() + ")");
        return TemplateResponse.from(next);
    }

    /** Renders a draft with clearly-marked sample data so admins can review wording before approving it. */
    public PreviewResponse previewDraft(TemplatePurpose purpose, TemplateChannel channel, String subject, String body) {
        List<String> problems = new ArrayList<>(TemplateRenderer.validate(purpose, channel == TemplateChannel.EMAIL ? subject : null, body));
        Map<String, String> values = baseValues(settings());
        LocalDate nextMonday = LocalDate.now(clock).with(TemporalAdjusters.next(DayOfWeek.MONDAY));
        Instant sampleTime = nextMonday.atTime(10, 30).atZone(zone).toInstant();
        values.put(TemplateRenderer.CANDIDATE_NAME, "Priya Sharma");
        values.put(TemplateRenderer.DEPARTMENT, "Engineering");
        values.put(TemplateRenderer.POSITION, "Site Engineer");
        values.put(TemplateRenderer.INTERVIEW_DATE, dateFmt.format(sampleTime));
        values.put(TemplateRenderer.INTERVIEW_TIME, timeFmt.format(sampleTime));
        values.put(TemplateRenderer.JOINING_DATE, JOINING_DATE_FMT.format(nextMonday.plusWeeks(2)));
        String renderedSubject = null;
        String renderedBody = null;
        if (problems.isEmpty()) {
            try {
                renderedSubject = channel == TemplateChannel.EMAIL ? TemplateRenderer.render(subject, values) : null;
                renderedBody = TemplateRenderer.render(body.replace("\r\n", "\n").strip(), values);
            } catch (MissingValuesException e) {
                problems.add("Missing: " + friendly(e.getMissing()));
            }
        }
        return new PreviewResponse(renderedSubject, renderedBody, problems, true);
    }

    // ================================================================ compose for a candidate

    private record Context(Candidate candidate, Interview interview, CommunicationSettings settings, PhoneCheck phone,
                           EmailCheck email, List<String> interviewProblems, Map<String, String> values) {
    }

    private Context context(Long candidateId, Long interviewId, TemplatePurpose purpose) {
        Candidate c = candidates.findById(candidateId).orElseThrow(() -> ApiException.notFound("Candidate"));
        CommunicationSettings s = settings();
        Instant now = clock.instant();
        Interview interview;
        List<String> problems = new ArrayList<>();
        if (!purpose.needsInterview) {
            // Acknowledgement, selection, rejection and joining messages are not about a specific interview.
            interview = null;
        } else if (interviewId != null) {
            interview = interviews.findById(interviewId).orElseThrow(() -> ApiException.notFound("Interview"));
            if (!interview.getCandidateId().equals(c.getId())) throw ApiException.badRequest("Interview does not belong to this candidate");
        } else {
            interview = interviews.findByCandidateIdOrderByScheduledAtDesc(c.getId()).stream()
                    .filter(i -> i.getStatus().isActive() && i.getScheduledAt().isAfter(now))
                    .min(Comparator.comparing(Interview::getScheduledAt)).orElse(null);
        }
        if (purpose.needsInterview) {
            String what = purpose.label.toLowerCase();
            if (interview == null) {
                problems.add("No upcoming interview is scheduled for this candidate - schedule one first");
            } else if (!interview.getStatus().isActive()) {
                problems.add("This interview is " + interview.getStatus().label.toLowerCase() + " - an " + what + " is only sent for scheduled interviews");
            } else if (!interview.getScheduledAt().isAfter(now)) {
                problems.add("This interview's time has already passed - reschedule it before sending an " + what);
            }
        }
        Map<String, String> values = baseValues(s);
        values.put(TemplateRenderer.CANDIDATE_NAME, c.getFullName());
        values.put(TemplateRenderer.DEPARTMENT, departmentName(c));
        values.put(TemplateRenderer.POSITION, StringUtils.hasText(c.getPosition()) ? c.getPosition().trim() : departmentName(c));
        if (interview != null) {
            values.put(TemplateRenderer.INTERVIEW_DATE, dateFmt.format(interview.getScheduledAt()));
            values.put(TemplateRenderer.INTERVIEW_TIME, timeFmt.format(interview.getScheduledAt()));
        }
        if (c.getJoiningDate() != null) values.put(TemplateRenderer.JOINING_DATE, JOINING_DATE_FMT.format(c.getJoiningDate()));
        return new Context(c, interview, s, ContactValidator.checkPhone(c.getMobile(), s.getDefaultCountryCode()),
                ContactValidator.checkEmail(c.getEmail()), problems, values);
    }

    private Map<String, String> baseValues(CommunicationSettings s) {
        Map<String, String> v = new HashMap<>();
        v.put(TemplateRenderer.COMPANY_NAME, s.getCompanyName());
        v.put(TemplateRenderer.VENUE, s.getDefaultVenue());
        v.put(TemplateRenderer.LOCATION_LINK, s.getLocationLink());
        v.put(TemplateRenderer.HR_SIGNATURE, s.getHrSignature());
        return v;
    }

    private record Rendered(String subject, String body, List<String> problems) {
    }

    private Rendered render(MessageTemplate t, Context ctx) {
        List<String> problems = new ArrayList<>(ctx.interviewProblems());
        if (!problems.isEmpty()) return new Rendered(null, null, problems);
        try {
            String subject = t.getSubject() == null ? null : TemplateRenderer.render(t.getSubject(), ctx.values());
            return new Rendered(subject, TemplateRenderer.render(t.getBody(), ctx.values()), problems);
        } catch (MissingValuesException e) {
            problems.add("Missing " + friendly(e.getMissing()));
            return new Rendered(null, null, problems);
        }
    }

    public ComposeResponse compose(Long candidateId, Long interviewId, TemplatePurpose purpose) {
        Context ctx = context(candidateId, interviewId, purpose);
        MessageTemplate wa = activeTemplate(purpose, TemplateChannel.WHATSAPP);
        MessageTemplate em = activeTemplate(purpose, TemplateChannel.EMAIL);

        Rendered waText = render(wa, ctx);
        List<String> waProblems = new ArrayList<>(waText.problems());
        if (!ctx.phone().valid()) waProblems.add(0, ctx.phone().reason());
        boolean waReady = waProblems.isEmpty();
        String url = waReady ? ContactValidator.whatsAppUrl(ctx.phone().international(), waText.body()) : null;

        Rendered emText = render(em, ctx);
        List<String> emProblems = new ArrayList<>(emText.problems());
        if (!ctx.email().valid()) emProblems.add(0, ctx.email().reason());
        boolean configured = email.isConfigured();

        Candidate c = ctx.candidate();
        Interview i = ctx.interview();
        InterviewSummary summary = i == null ? null : new InterviewSummary(i.getId(), i.getScheduledAt(), dateFmt.format(i.getScheduledAt()),
                timeFmt.format(i.getScheduledAt()), i.getRoundName(), i.getInterviewer(), i.getStatus().name(),
                ctx.settings().getDefaultVenue(), i.getLocation());
        return new ComposeResponse(purpose, purpose.label, c.getId(), c.getCandidateCode(), c.getFullName(),
                departmentName(c),
                new ContactInfo(c.getMobile(), ctx.phone().valid(), ctx.phone().display(), ctx.phone().reason(),
                        c.getEmail(), ctx.email().valid(), ctx.email().reason()),
                summary,
                new WhatsAppDraft(waReady, waText.body(), url, wa.getVersion(), waProblems),
                new EmailDraft(emProblems.isEmpty(), ctx.email().address(), emText.subject(), emText.body(), em.getVersion(),
                        emProblems, configured));
    }

    // ================================================================ interviewer

    /**
     * The interview details for the interviewer, for HR to send on WhatsApp. It never includes the candidate's phone,
     * email or address: interviewers do not see those anywhere else in the portal either.
     */
    public InterviewerDraft composeInterviewer(Long candidateId, Long interviewId, String phoneOverride) {
        Context ctx = context(candidateId, interviewId, TemplatePurpose.INTERVIEW_INVITATION);
        Interview i = ctx.interview();
        List<String> problems = new ArrayList<>(ctx.interviewProblems());
        String name = i == null ? null : i.getInterviewer();
        String accountMobile = i == null || !StringUtils.hasText(i.getInterviewerUsername()) ? null
                : users.findByUsernameIgnoreCase(i.getInterviewerUsername()).map(AppUser::getMobile).orElse(null);
        String raw = StringUtils.hasText(phoneOverride) ? phoneOverride : accountMobile;
        PhoneCheck phone = ContactValidator.checkPhone(raw, ctx.settings().getDefaultCountryCode());
        String message = null;
        String url = null;
        if (problems.isEmpty() && i != null) {
            if (!StringUtils.hasText(raw)) {
                problems.add("No mobile number for the interviewer. Add it to their user account or type it here");
            } else if (!phone.valid()) {
                problems.add(phone.reason());
            }
            Candidate c = ctx.candidate();
            message = interviewerMessage(name, c.getFullName(),
                    StringUtils.hasText(c.getPosition()) ? c.getPosition().trim() : departmentName(c),
                    i.getRoundName(), dateFmt.format(i.getScheduledAt()), timeFmt.format(i.getScheduledAt()), i.getDurationMinutes(),
                    i.getMode(), StringUtils.hasText(i.getLocation()) ? i.getLocation().trim() : ctx.settings().getDefaultVenue(),
                    i.getMode() == Interview.Mode.IN_PERSON ? ctx.settings().getLocationLink() : null,
                    ctx.settings().getCompanyName(), ctx.settings().getHrSignature());
            if (problems.isEmpty()) url = ContactValidator.whatsAppUrl(phone.international(), message);
        }
        return new InterviewerDraft(name, accountMobile, phone.valid() ? phone.display() : null, problems.isEmpty() && i != null,
                message, url, problems);
    }

    /** Records the prepared message for the interviewer and returns the click-to-chat link. Nothing is sent by the server. */
    public WhatsAppPrepared prepareInterviewerWhatsApp(Long candidateId, Long interviewId, String phoneOverride, String actor) {
        InterviewerDraft d = composeInterviewer(candidateId, interviewId, phoneOverride);
        if (!d.ready()) throw ApiException.badRequest(d.problems().isEmpty() ? "No interview to send" : String.join("; ", d.problems()));
        Context ctx = context(candidateId, interviewId, TemplatePurpose.INTERVIEW_INVITATION);
        Communication comm = base(ctx, Channel.WHATSAPP, d.number(), actor);
        comm.setPurpose(TemplatePurpose.INTERVIEW_INVITATION);
        comm.setContent(d.message());
        comm.setStatus(Status.PREPARED);
        comm.setProvider("WhatsApp click-to-chat");
        comm.setNotes("Sent to the interviewer, " + d.interviewerName());
        communications.save(comm);
        audit.record("WHATSAPP_PREPARED", "CANDIDATE", ctx.candidate().getId(),
                "Interview details prepared for WhatsApp to the interviewer " + d.interviewerName() + " - HR to review and send");
        return new WhatsAppPrepared(CommunicationResponse.from(comm), d.url());
    }

    static String interviewerMessage(String interviewer, String candidate, String position, String round, String date, String time,
                                     int durationMinutes, Interview.Mode mode, String where, String mapLink, String company, String signature) {
        StringBuilder m = new StringBuilder("*Interview scheduled*\n\nHello ").append(interviewer).append(",\n\n")
                .append("You have an interview to take").append(StringUtils.hasText(company) ? " at " + company.trim() : "").append(".\n\n");
        m.append("*Candidate:* ").append(candidate).append('\n');
        if (StringUtils.hasText(position)) m.append("*Position:* ").append(position).append('\n');
        if (StringUtils.hasText(round) && !"Interview".equalsIgnoreCase(round.trim())) m.append("*Round:* ").append(round.trim()).append('\n');
        m.append("*Date:* ").append(date).append('\n');
        m.append("*Time:* ").append(time).append(durationMinutes > 0 ? " (" + durationMinutes + " min)" : "").append('\n');
        if (mode != null) {
            m.append("*Mode:* ").append(mode == Interview.Mode.IN_PERSON ? "In person" : mode == Interview.Mode.VIDEO ? "Video call" : "Phone call").append('\n');
        }
        if (StringUtils.hasText(where)) m.append("*Where:* ").append(where.trim()).append('\n');
        if (StringUtils.hasText(mapLink)) m.append("*Map:* ").append(mapLink.trim()).append('\n');
        InterviewQuestionGuide.forRound(round).ifPresent(g -> {
            m.append("\n*Questions for ").append(g.key()).append(" to ask*\n_").append(g.focus()).append("_\n");
            int n = 1;
            for (String q : g.questions()) m.append(n++).append(". ").append(q).append('\n');
        });
        InterviewQuestionGuide.forPost(position).ifPresent(g -> {
            m.append("\n*Questions for the ").append(g.post()).append(" post*\n");
            int n = 1;
            for (String q : g.questions()) m.append(n++).append(". ").append(q).append('\n');
        });
        if (StringUtils.hasText(signature)) m.append('\n').append(signature.trim());
        return m.toString().stripTrailing();
    }

    // ================================================================ actions

    /** Records the prepared WhatsApp message and returns the click-to-chat link. Nothing is sent by the server. */
    public WhatsAppPrepared prepareWhatsApp(Long candidateId, Long interviewId, TemplatePurpose purpose, String actor) {
        Context ctx = context(candidateId, interviewId, purpose);
        if (!ctx.phone().valid()) throw ApiException.badRequest(ctx.phone().reason());
        MessageTemplate t = activeTemplate(purpose, TemplateChannel.WHATSAPP);
        Rendered r = render(t, ctx);
        if (!r.problems().isEmpty()) throw ApiException.badRequest(String.join("; ", r.problems()));
        Communication comm = base(ctx, Channel.WHATSAPP, ctx.phone().display(), actor);
        comm.setPurpose(purpose);
        comm.setTemplateId(t.getId());
        comm.setTemplateVersion(t.getVersion());
        comm.setContent(r.body());
        comm.setStatus(Status.PREPARED);
        comm.setProvider("WhatsApp click-to-chat");
        communications.save(comm);
        audit.record("WHATSAPP_PREPARED", "CANDIDATE", ctx.candidate().getId(),
                purpose.label + " prepared for WhatsApp (template v" + t.getVersion() + ") - HR to review and send");
        return new WhatsAppPrepared(CommunicationResponse.from(comm), ContactValidator.whatsAppUrl(ctx.phone().international(), r.body()));
    }

    /** Sends the email for the purpose. The record is kept whether the provider accepts or rejects it. */
    public CommunicationResponse sendEmail(Long candidateId, Long interviewId, TemplatePurpose purpose, String actor) {
        Context ctx = context(candidateId, interviewId, purpose);
        if (!ctx.email().valid()) throw ApiException.badRequest(ctx.email().reason());
        MessageTemplate t = activeTemplate(purpose, TemplateChannel.EMAIL);
        Rendered r = render(t, ctx);
        if (!r.problems().isEmpty()) throw ApiException.badRequest(String.join("; ", r.problems()));
        if (!email.isConfigured()) {
            throw ApiException.badRequest("Email service is not configured on the server - ask an administrator to set the MAIL_* settings");
        }
        Communication comm = base(ctx, Channel.EMAIL, ctx.email().address(), actor);
        comm.setPurpose(purpose);
        comm.setTemplateId(t.getId());
        comm.setTemplateVersion(t.getVersion());
        comm.setSubject(r.subject());
        comm.setContent(r.body());
        return deliver(comm);
    }

    /** Re-sends the exact stored content of a failed email as a new attempt (the failed record is kept). */
    public CommunicationResponse retry(Long communicationId, String actor) {
        Communication failed = communications.findById(communicationId).orElseThrow(() -> ApiException.notFound("Communication"));
        if (failed.getChannel() != Channel.EMAIL || failed.getStatus() != Status.FAILED) {
            throw ApiException.badRequest("Only failed emails can be retried");
        }
        if (!email.isConfigured()) throw ApiException.badRequest("Email service is not configured on the server");
        Communication comm = new Communication();
        comm.setCandidateId(failed.getCandidateId());
        comm.setInterviewId(failed.getInterviewId());
        comm.setChannel(Channel.EMAIL);
        comm.setRecipient(failed.getRecipient());
        comm.setCandidateName(failed.getCandidateName());
        comm.setPurpose(failed.getPurpose());
        comm.setTemplateId(failed.getTemplateId());
        comm.setTemplateVersion(failed.getTemplateVersion());
        comm.setSubject(failed.getSubject());
        comm.setContent(failed.getContent());
        comm.setRetryOfId(failed.getId());
        comm.setInitiatedBy(actor);
        return deliver(comm);
    }

    private CommunicationResponse deliver(Communication comm) {
        comm.setStatus(Status.PREPARED);
        comm.setProvider(email.providerName());
        communications.save(comm);
        try {
            String messageId = email.send(comm.getRecipient(), comm.getSubject(), comm.getContent());
            comm.setStatus(Status.ACCEPTED);
            comm.setProviderMessageId(messageId);
            comm.setErrorMessage(null);
            audit.record("EMAIL_ACCEPTED", "CANDIDATE", comm.getCandidateId(),
                    purposeLabel(comm) + " email accepted by " + comm.getProvider() + " (template v" + comm.getTemplateVersion() + ")"
                            + (comm.getRetryOfId() != null ? " - retry of #" + comm.getRetryOfId() : ""));
        } catch (EmailSender.EmailException e) {
            comm.setStatus(Status.FAILED);
            comm.setErrorMessage(e.getMessage());
            audit.record("EMAIL_FAILED", "CANDIDATE", comm.getCandidateId(), purposeLabel(comm) + " email failed: " + e.getMessage());
        }
        communications.save(comm);
        return CommunicationResponse.from(comm);
    }

    public CallStarted logCall(Long candidateId, String actor) {
        Candidate c = candidates.findById(candidateId).orElseThrow(() -> ApiException.notFound("Candidate"));
        PhoneCheck phone = ContactValidator.checkPhone(c.getMobile(), settings().getDefaultCountryCode());
        if (!phone.valid()) throw ApiException.badRequest(phone.reason());
        Communication comm = new Communication();
        comm.setCandidateId(c.getId());
        comm.setCandidateName(c.getFullName());
        comm.setChannel(Channel.CALL);
        comm.setRecipient(phone.display());
        comm.setStatus(Status.CALL_INITIATED);
        comm.setInitiatedBy(actor);
        communications.save(comm);
        audit.record("CALL_INITIATED", "CANDIDATE", c.getId(), "Phone call started");
        return new CallStarted(CommunicationResponse.from(comm), "tel:+" + phone.international());
    }

    public CommunicationResponse recordCallOutcome(Long id, Communication.CallOutcome outcome, String notes) {
        Communication comm = communications.findById(id).orElseThrow(() -> ApiException.notFound("Communication"));
        if (comm.getChannel() != Channel.CALL) throw ApiException.badRequest("Only calls have an outcome");
        comm.setCallOutcome(outcome);
        comm.setNotes(trimToNull(notes));
        communications.save(comm);
        audit.record("CALL_OUTCOME", "CANDIDATE", comm.getCandidateId(), "Call outcome: " + outcome.name().replace('_', ' ').toLowerCase()
                + (StringUtils.hasText(notes) ? " - " + notes.trim() : ""));
        return CommunicationResponse.from(comm);
    }

    /** HR confirms they pressed send in WhatsApp. This is HR's confirmation, not a delivery receipt. */
    public CommunicationResponse markWhatsAppSent(Long id, String actor) {
        Communication comm = communications.findById(id).orElseThrow(() -> ApiException.notFound("Communication"));
        if (comm.getChannel() != Channel.WHATSAPP || comm.getStatus() != Status.PREPARED) {
            throw ApiException.badRequest("Only prepared WhatsApp messages can be marked as sent");
        }
        comm.setStatus(Status.MARKED_SENT);
        comm.setNotes("Marked as sent by " + actor + " (manual confirmation - delivery is not verified)");
        communications.save(comm);
        audit.record("WHATSAPP_MARKED_SENT", "CANDIDATE", comm.getCandidateId(), "WhatsApp invitation marked as sent by HR");
        return CommunicationResponse.from(comm);
    }

    public List<CommunicationResponse> historyFor(Long candidateId) {
        if (!candidates.existsById(candidateId)) throw ApiException.notFound("Candidate");
        return communications.findByCandidateIdOrderByCreatedAtDesc(candidateId).stream().map(CommunicationResponse::from).toList();
    }

    public TestEmailResult sendTestEmail(String to, String actor) {
        if (!email.isConfigured()) return new TestEmailResult(false, null, "Email service is not configured on the server");
        try {
            String id = email.send(to, "JPM HR Portal – test email", "This is a test email from JPM HR Portal.\n\nIf you received it, outgoing email is configured correctly.\n\n" + settings().getHrSignature());
            audit.record("EMAIL_TEST", "SETTINGS", null, "Test email accepted by " + email.providerName());
            return new TestEmailResult(true, id, null);
        } catch (EmailSender.EmailException e) {
            audit.record("EMAIL_TEST", "SETTINGS", null, "Test email failed: " + e.getMessage());
            return new TestEmailResult(false, null, e.getMessage());
        }
    }

    // ================================================================ helpers

    private Communication base(Context ctx, Channel channel, String recipient, String actor) {
        Communication comm = new Communication();
        comm.setCandidateId(ctx.candidate().getId());
        comm.setInterviewId(ctx.interview() == null ? null : ctx.interview().getId());
        comm.setChannel(channel);
        comm.setRecipient(recipient);
        comm.setCandidateName(ctx.candidate().getFullName());
        comm.setInitiatedBy(actor);
        return comm;
    }

    /** Configured department name, or the department text the candidate submitted. */
    private String departmentName(Candidate c) {
        return depts.find(c.getDepartmentId()).map(Department::getName).orElse(c.getDepartmentRaw());
    }

    /** Messages saved before purposes existed were interview invitations. */
    private static String purposeLabel(Communication comm) {
        return (comm.getPurpose() == null ? TemplatePurpose.INTERVIEW_INVITATION : comm.getPurpose()).label;
    }

    private static String friendly(List<String> missing) {
        return String.join(", ", missing.stream().map(m -> FRIENDLY.getOrDefault(m, m)).toList());
    }

    private static String trimToNull(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
