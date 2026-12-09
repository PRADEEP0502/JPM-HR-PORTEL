package com.jpm.hrms.candidate;

import com.jpm.hrms.audit.AuditLogRepository;
import com.jpm.hrms.audit.AuditService;
import com.jpm.hrms.candidate.CandidateDtos.AadhaarCheck;
import com.jpm.hrms.candidate.CandidateDtos.AadhaarVerifyRequest;
import com.jpm.hrms.candidate.CandidateDtos.ArchiveRequest;
import com.jpm.hrms.candidate.CandidateDtos.ActivityResponse;
import com.jpm.hrms.candidate.CandidateDtos.CandidateDetail;
import com.jpm.hrms.candidate.CandidateDtos.CandidateListItem;
import com.jpm.hrms.candidate.CandidateDtos.DocumentResponse;
import com.jpm.hrms.candidate.CandidateDtos.RatingChangeResponse;
import com.jpm.hrms.candidate.CandidateDtos.RatingRequest;
import com.jpm.hrms.candidate.CandidateDtos.RemarkRequest;
import com.jpm.hrms.candidate.CandidateDtos.RemarkResponse;
import com.jpm.hrms.candidate.CandidateDtos.StatusChangeResponse;
import com.jpm.hrms.candidate.CandidateDtos.StatusUpdateRequest;
import com.jpm.hrms.candidate.CandidateDtos.UpdateCandidateRequest;
import com.jpm.hrms.candidate.CandidateEnums.ApplicationStatus;
import com.jpm.hrms.candidate.CandidateEnums.CandidateSource;
import com.jpm.hrms.candidate.CandidateSpecifications.Filter;
import com.jpm.hrms.common.ApiException;
import com.jpm.hrms.common.PageResponse;
import com.jpm.hrms.geo.GeoPoint;
import com.jpm.hrms.geo.HomeDistanceService;
import com.jpm.hrms.geo.MapLinkResolver;
import com.jpm.hrms.department.Department;
import com.jpm.hrms.department.DepartmentDirectory;
import com.jpm.hrms.department.DepartmentRepository;
import com.jpm.hrms.document.CandidateDocument;
import com.jpm.hrms.document.CandidateDocumentRepository;
import com.jpm.hrms.interview.InterviewDtos.InterviewResponse;
import com.jpm.hrms.interview.InterviewRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.aggregation.ArrayOperators;
import org.springframework.data.mongodb.core.aggregation.ComparisonOperators;
import org.springframework.data.mongodb.core.aggregation.ConditionalOperators;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CandidateService {
    /** API sort keys → entity paths. Anything else is rejected. */
    private static final Map<String, String> SORTABLE = Map.of(
            "candidateCode", "id",
            "fullName", "fullName",
            "mobile", "mobile",
            "department", "department.name",
            "qualification", "qualification",
            "experience", "experienceYears",
            "applicationDate", "appliedAt",
            "joiningDate", "joiningDate",
            "applicationStatus", "applicationStatus",
            "interviewStatus", "interviewStatus");

    private final CandidateRepository repo;
    private final HomeDistanceService homes;
    private final DepartmentRepository departments;
    private final DepartmentDirectory depts;
    private final CandidateDocumentRepository documents;
    private final InterviewRepository interviews;
    private final HrRemarkRepository remarks;
    private final StatusChangeRepository statusHistory;
    private final RatingChangeRepository ratingHistory;
    private final AuditLogRepository auditLogs;
    private final AuditService audit;
    private final AadhaarOtpService otp;
    private final EAadhaarVerifier eAadhaar;
    private final Clock clock;
    private final ZoneId zone;

    public CandidateService(CandidateRepository repo, DepartmentRepository departments, DepartmentDirectory depts,
                            CandidateDocumentRepository documents, InterviewRepository interviews, HrRemarkRepository remarks,
                            StatusChangeRepository statusHistory, RatingChangeRepository ratingHistory,
                            AuditLogRepository auditLogs, AuditService audit, HomeDistanceService homes, Clock clock, ZoneId businessZone,
                            AadhaarOtpService otp, EAadhaarVerifier eAadhaar) {
        this.otp = otp;
        this.eAadhaar = eAadhaar;
        this.homes = homes;
        this.clock = clock;
        this.zone = businessZone;
        this.statusHistory = statusHistory;
        this.ratingHistory = ratingHistory;
        this.repo = repo;
        this.departments = departments;
        this.depts = depts;
        this.documents = documents;
        this.interviews = interviews;
        this.remarks = remarks;
        this.auditLogs = auditLogs;
        this.audit = audit;
    }

    public PageResponse<CandidateListItem> list(Filter filter, int page, int size, String sort, String dir) {
        PageRequest pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Criteria criteria = CandidateSpecifications.matching(filter);
        boolean asc = "asc".equalsIgnoreCase(dir);
        Page<Candidate> result = computedOrder(sort, asc)
                .map(o -> repo.findAllOrdered(criteria, o.key(), o.sort(), pr))
                .orElseGet(() -> repo.findAll(criteria, pr.withSort(toSort(sort, dir))));
        DepartmentDirectory.Names names = depts.snapshot();
        Set<Long> withResume = documents
                .findByCandidateIdInAndDocType(result.getContent().stream().map(Candidate::getId).toList(), CandidateDocument.DocType.RESUME)
                .stream().map(CandidateDocument::getCandidateId).collect(Collectors.toSet());
        return PageResponse.of(result, c -> CandidateListItem.from(c, names).withDetailsComplete(
                ProfileCompleteness.missing(c, names.name(c) != null, withResume.contains(c.getId())).isEmpty()));
    }

    public List<Candidate> listAll(Filter filter, String sort, String dir) {
        Criteria criteria = CandidateSpecifications.matching(filter);
        boolean asc = "asc".equalsIgnoreCase(dir);
        return computedOrder(sort, asc)
                .map(o -> repo.findAllOrdered(criteria, o.key(), o.sort()))
                .orElseGet(() -> repo.findAll(criteria, toSort(sort, dir)));
    }

    private record ComputedOrder(AggregationOperation key, Sort sort) {
    }

    /**
     * Orders that need a computed key: rating keeps unrated candidates last in both directions; department sorts
     * by department name (the name lives in the departments collection) with unassigned candidates last.
     */
    private Optional<ComputedOrder> computedOrder(String sort, boolean asc) {
        if ("rating".equals(sort)) {
            var unrated = ConditionalOperators.when(ComparisonOperators.valueOf("profileRating").greaterThanValue(0)).then(0).otherwise(1);
            return Optional.of(new ComputedOrder(Aggregation.addFields().addField("sortGroup").withValue(unrated).build(),
                    Sort.by(Sort.Order.asc("sortGroup"), asc ? Sort.Order.asc("profileRating") : Sort.Order.desc("profileRating"),
                            Sort.Order.desc("_id"))));
        }
        if ("distance".equals(sort)) {
            // road km when known, otherwise the straight line; candidates without a home pin last
            var km = ConditionalOperators.ifNull("homeRoadKm").thenValueOf("homeDistanceKm");
            var unknown = ConditionalOperators.when(ComparisonOperators.valueOf("homeDistanceKm").greaterThanEqualToValue(0)).then(0).otherwise(1);
            return Optional.of(new ComputedOrder(Aggregation.addFields().addField("sortGroup").withValue(unknown)
                    .addField("sortKm").withValue(km).build(),
                    Sort.by(Sort.Order.asc("sortGroup"), asc ? Sort.Order.asc("sortKm") : Sort.Order.desc("sortKm"), Sort.Order.desc("_id"))));
        }
        if ("department".equals(sort)) {
            List<Long> idsByName = departments.findAllByOrderByNameAsc().stream().map(Department::getId).toList();
            var position = ConditionalOperators.when(Criteria.where("departmentId").in(idsByName))
                    .thenValueOf(ArrayOperators.IndexOfArray.arrayOf(idsByName).indexOf("$departmentId"))
                    .otherwise(Integer.MAX_VALUE);
            return Optional.of(new ComputedOrder(Aggregation.addFields().addField("sortGroup").withValue(position).build(),
                    Sort.by(asc ? Sort.Order.asc("sortGroup") : Sort.Order.desc("sortGroup"), Sort.Order.desc("_id"))));
        }
        return Optional.empty();
    }

    /** One pipeline column: a recruitment status, how many active candidates have it, and the newest of them. */
    public record PipelineColumn(ApplicationStatus status, String label, long count, List<CandidateListItem> candidates) {
    }

    /** Active (non-archived) candidates grouped by recruitment status for the pipeline board. */
    public List<PipelineColumn> pipeline(Long departmentId, int limit) {
        int size = Math.min(Math.max(limit, 1), 50);
        DepartmentDirectory.Names names = depts.snapshot();
        List<PipelineColumn> columns = new ArrayList<>();
        for (ApplicationStatus s : ApplicationStatus.values()) {
            Criteria criteria = CandidateSpecifications.matching(new Filter(null, departmentId, null, s, null, null));
            Page<Candidate> page = repo.findAll(criteria, PageRequest.of(0, size, Sort.by(Sort.Direction.DESC, "updatedAt")));
            columns.add(new PipelineColumn(s, s.label, page.getTotalElements(),
                    page.getContent().stream().map(c -> CandidateListItem.from(c, names)).toList()));
        }
        return columns;
    }

    static Sort toSort(String sort, String dir) {
        String path = SORTABLE.getOrDefault(sort == null ? "applicationDate" : sort, "appliedAt");
        Sort.Direction d = "asc".equalsIgnoreCase(dir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(d, path).and(Sort.by(Sort.Direction.DESC, "id"));
    }

    public CandidateDetail detail(Long id) {
        Candidate c = get(id);
        Department d = depts.find(c.getDepartmentId()).orElse(null);
        return new CandidateDetail(c.getId(), c.getCandidateCode(),
                c.getFullName(), c.getDateOfBirth(), c.getMobile(), c.getEmail(), c.getAddress(),
                c.getCity(), c.getDistrict(), c.getState(), c.getPincode(), c.getTravelMode(), c.getCurrentLocation(),
                c.getHomeMapLink(), c.getHomeLat() != null, c.getHomeDistanceKm(), homes.directionsUrl(c).orElse(null),
                c.getHomeRoadKm(), c.getHomeRoadMinutes(), c.getHomeRoadSource(),
                c.getQualification(), c.getInstitution(), c.getPassingYear(),
                c.getPreviousCompany(), c.getExperienceYears(), c.getPreviousDesignation(), c.getSkills(), c.getExpectedSalary(),
                d == null ? null : d.getId(), d == null ? null : d.getName(), c.getDepartmentRaw(), c.getPosition(), c.getHiringSource(),
                c.getApplicationDate(), c.getAppliedAt(), c.getJoiningDate(),
                c.getExitDate(), c.getExitReason(),
                c.getApplicationStatus(), c.getInterviewStatus(), c.getVerificationStatus(),
                c.getReferenceName(), c.getReferenceRelation(), c.getReferenceContact(),
                c.getFamilyRefName(), c.getFamilyRefRelation(), c.getFamilyRefContact(),
                c.getProfileRating(), c.getRatingRemark(), c.getRatedBy(), c.getRatedAt(),
                c.isArchived(), c.getArchivedAt(), c.getArchivedBy(), c.getArchiveReason(),
                c.getSource(), c.getDataIssues(), c.getVersion(), c.getUpdatedAt(),
                documents.findByCandidateIdOrderByCreatedAtDesc(id).stream().map(DocumentResponse::from).toList(),
                interviews.findByCandidateIdOrderByScheduledAtDesc(id).stream()
                        .map(i -> InterviewResponse.from(i, c, d == null ? c.getDepartmentRaw() : d.getName())).toList(),
                remarks.findByCandidateIdOrderByCreatedAtDesc(id).stream().map(RemarkResponse::from).toList(),
                auditLogs.findByEntityTypeAndEntityIdOrderByOccurredAtDesc("CANDIDATE", id).stream()
                        .filter(a -> !"DOCUMENT_DOWNLOADED".equals(a.getAction()) && !"DOCUMENT_VIEWED".equals(a.getAction()))
                        .limit(50).map(ActivityResponse::from).toList(),
                statusHistory.findByCandidateIdOrderByChangedAtDesc(id).stream().map(StatusChangeResponse::from).toList(),
                ratingHistory.findByCandidateIdOrderByRatedAtDesc(id).stream().map(RatingChangeResponse::from).toList(),
                AadhaarCheck.from(c.getAadhaarVerification()),
                ProfileCompleteness.missing(c, d != null,
                        documents.findFirstByCandidateIdAndDocTypeOrderByCreatedAtDesc(id, CandidateDocument.DocType.RESUME).isPresent()));
    }

    /** Adds an applicant HR received outside the Google Form (walk-in, phone, referral). */
    public CandidateDetail create(UpdateCandidateRequest req, String actor) {
        if (!StringUtils.hasText(req.mobile())) throw ApiException.badRequest("Mobile number is required");
        String mobile = FieldParsers.normalizeMobile(req.mobile());
        if (mobile != null && repo.existsByMobile(mobile)) {
            throw ApiException.conflict("A candidate with this mobile number already exists");
        }
        Candidate c = new Candidate();
        c.setSource(CandidateSource.MANUAL);
        c.setApplicationDate(LocalDate.now(clock.withZone(zone)));
        c.setAppliedAt(clock.instant());
        apply(c, req);
        repo.save(c);
        assignCode(c, repo);
        repo.save(c);
        audit.record("CANDIDATE_CREATED", "CANDIDATE", c.getId(), "Added manually by " + actor);
        return detail(c.getId());
    }

    public CandidateDetail update(Long id, UpdateCandidateRequest req) {
        Candidate c = get(id);
        if (c.getVersion() != req.version()) {
            throw new OptimisticLockingFailureException("Candidate " + id + " was changed by someone else");
        }
        List<String> changed = apply(c, req);
        if (!changed.isEmpty()) {
            audit.record("CANDIDATE_UPDATED", "CANDIDATE", c.getId(), "Edited: " + String.join(", ", changed));
            repo.save(c);
        }
        return detail(id);
    }

    /** Copies the editable fields onto the candidate and returns the names of those that changed. */
    private List<String> apply(Candidate c, UpdateCandidateRequest req) {
        List<String> changed = new ArrayList<>();
        String mobile = null;
        if (StringUtils.hasText(req.mobile())) {
            mobile = FieldParsers.normalizeMobile(req.mobile());
            if (mobile == null) throw ApiException.badRequest("Mobile number must have 10–15 digits");
        }
        Department dept = null;
        if (req.departmentId() != null) {
            dept = departments.findById(req.departmentId()).orElseThrow(() -> ApiException.badRequest("Unknown department"));
        }
        set(changed, "Full name", c.getFullName(), req.fullName().trim(), c::setFullName);
        set(changed, "Date of birth", c.getDateOfBirth(), req.dateOfBirth(), c::setDateOfBirth);
        set(changed, "Mobile", c.getMobile(), mobile, c::setMobile);
        set(changed, "Email", c.getEmail(), trim(req.email()), c::setEmail);
        set(changed, "Address", c.getAddress(), trim(req.address()), c::setAddress);
        set(changed, "City", c.getCity(), trim(req.city()), c::setCity);
        set(changed, "District", c.getDistrict(), trim(req.district()), c::setDistrict);
        set(changed, "State", c.getState(), trim(req.state()), c::setState);
        set(changed, "PIN code", c.getPincode(), trim(req.pincode()), c::setPincode);
        set(changed, "Mode of travel", c.getTravelMode(), trim(req.travelMode()), c::setTravelMode);
        set(changed, "Current location", c.getCurrentLocation(), trim(req.currentLocation()), c::setCurrentLocation);
        String homeLink = trim(req.homeMapLink());
        if (!Objects.equals(homeLink, c.getHomeMapLink())) {
            GeoPoint home = null;
            if (homeLink != null) {
                MapLinkResolver.Result r = homes.resolve(homeLink);
                if (!r.found()) throw ApiException.badRequest("Home location: " + r.problem());
                home = r.point();
            }
            homes.setHome(c, homeLink, home);
            changed.add("Home location");
        }
        set(changed, "Qualification", c.getQualification(), trim(req.qualification()), c::setQualification);
        set(changed, "Institution", c.getInstitution(), trim(req.institution()), c::setInstitution);
        set(changed, "Passing year", c.getPassingYear(), req.passingYear(), c::setPassingYear);
        set(changed, "Previous company", c.getPreviousCompany(), trim(req.previousCompany()), c::setPreviousCompany);
        BigDecimal exp = req.experienceYears() == null ? null : req.experienceYears().setScale(1, java.math.RoundingMode.HALF_UP);
        if (!(c.getExperienceYears() == null ? exp == null : exp != null && c.getExperienceYears().compareTo(exp) == 0)) {
            changed.add("Experience");
            c.setExperienceYears(exp);
        }
        set(changed, "Previous designation", c.getPreviousDesignation(), trim(req.previousDesignation()), c::setPreviousDesignation);
        set(changed, "Skills", c.getSkills(), trim(req.skills()), c::setSkills);
        set(changed, "Expected salary", c.getExpectedSalary(), trim(req.expectedSalary()), c::setExpectedSalary);
        if (!Objects.equals(c.getDepartmentId(), req.departmentId())) {
            changed.add("Department");
            c.setDepartment(dept);
        }
        set(changed, "Sub-work", c.getPosition(), trim(req.position()), c::setPosition);
        set(changed, "Source", c.getHiringSource(), trim(req.hiringSource()), c::setHiringSource);
        set(changed, "Joining date", c.getJoiningDate(), req.joiningDate(), c::setJoiningDate);
        set(changed, "Reference name", c.getReferenceName(), trim(req.referenceName()), c::setReferenceName);
        set(changed, "Reference relation", c.getReferenceRelation(), trim(req.referenceRelation()), c::setReferenceRelation);
        set(changed, "Reference contact", c.getReferenceContact(), trim(req.referenceContact()), c::setReferenceContact);
        set(changed, "Friends and family name", c.getFamilyRefName(), trim(req.familyRefName()), c::setFamilyRefName);
        set(changed, "Friends and family relationship", c.getFamilyRefRelation(), trim(req.familyRefRelation()), c::setFamilyRefRelation);
        set(changed, "Friends and family contact", c.getFamilyRefContact(), trim(req.familyRefContact()), c::setFamilyRefContact);
        return changed;
    }

    public CandidateDetail updateStatus(Long id, StatusUpdateRequest req, String actor) {
        Candidate c = get(id);
        if (req.applicationStatus() == null && req.verificationStatus() == null && req.joiningDate() == null) {
            throw ApiException.badRequest("Provide an application status, verification status, or joining date");
        }
        if (req.applicationStatus() == ApplicationStatus.EXITED && c.getApplicationStatus() != ApplicationStatus.EXITED
                && c.getApplicationStatus() != ApplicationStatus.JOINED) {
            throw ApiException.badRequest("Only a candidate who has joined can be marked as Exit");
        }
        if (req.applicationStatus() == ApplicationStatus.EXITED && req.exitDate() != null && c.getJoiningDate() != null
                && req.exitDate().isBefore(c.getJoiningDate())) {
            throw ApiException.badRequest("The exit date cannot be before the joining date");
        }
        boolean changed = false;
        if (req.joiningDate() != null && !Objects.equals(c.getJoiningDate(), req.joiningDate())) {
            audit.record("JOINING_DATE_UPDATED", "CANDIDATE", c.getId(), "Joining date: "
                    + (c.getJoiningDate() == null ? "Not set" : c.getJoiningDate()) + " → " + req.joiningDate());
            c.setJoiningDate(req.joiningDate());
            changed = true;
        }
        if (req.applicationStatus() != null && req.applicationStatus() != c.getApplicationStatus()) {
            audit.record("STATUS_CHANGED", "CANDIDATE", c.getId(), "Application status: " + c.getApplicationStatus().label
                    + " → " + req.applicationStatus().label + (StringUtils.hasText(req.note()) ? " - " + req.note().trim() : ""));
            statusHistory.save(new StatusChange(c.getId(), c.getApplicationStatus(), req.applicationStatus(), actor,
                    StringUtils.hasText(req.note()) ? req.note().trim() : null));
            c.setApplicationStatus(req.applicationStatus());
            if (req.applicationStatus() == ApplicationStatus.EXITED) {
                c.setExitDate(req.exitDate() != null ? req.exitDate() : LocalDate.now(clock.withZone(zone)));
                c.setExitReason(trim(req.exitReason()));
            } else {
                c.setExitDate(null);
                c.setExitReason(null);
            }
            if (req.applicationStatus() == ApplicationStatus.JOINED && c.getJoiningDate() == null) {
                c.setJoiningDate(LocalDate.now(clock.withZone(zone)));
            }
            changed = true;
        }
        if (req.verificationStatus() != null && req.verificationStatus() != c.getVerificationStatus()) {
            audit.record("VERIFICATION_CHANGED", "CANDIDATE", c.getId(), "Verification: " + c.getVerificationStatus().label
                    + " → " + req.verificationStatus().label);
            c.setVerificationStatus(req.verificationStatus());
            changed = true;
        }
        if (!changed) throw ApiException.badRequest("No changes were made to candidate status or joining date");
        repo.save(c);
        if (StringUtils.hasText(req.note())) remarks.save(new HrRemark(c, actor, req.note().trim()));
        return detail(id);
    }

    /** Sets, updates or clears the candidate's joining date. */
    public CandidateDetail updateJoiningDate(Long id, LocalDate joiningDate, String actor) {
        Candidate c = get(id);
        LocalDate old = c.getJoiningDate();
        if (Objects.equals(old, joiningDate)) {
            return detail(id);
        }
        c.setJoiningDate(joiningDate);
        audit.record("JOINING_DATE_UPDATED", "CANDIDATE", c.getId(), "Joining date: "
                + (old == null ? "Not set" : old) + " → " + (joiningDate == null ? "Cleared" : joiningDate));
        repo.save(c);
        return detail(id);
    }

    /** Sets or changes the Profile Match Rating. The remark (optional) is also kept in the HR remarks history. */
    public CandidateDetail rate(Long id, RatingRequest req, String actor) {
        Candidate c = get(id);
        int rating = req.rating().intValueExact();
        String remark = trim(req.remark());
        if (Objects.equals(c.getProfileRating(), rating) && Objects.equals(c.getRatingRemark(), remark)) {
            throw ApiException.badRequest("The candidate already has this rating");
        }
        Integer old = c.getProfileRating();
        audit.record("RATING_UPDATED", "CANDIDATE", c.getId(), "Rating scale: "
                + (old == null ? "Not rated" : old + "/10") + " → " + rating + "/10 (" + ratingLabel(rating) + ")");
        c.setProfileRating(rating);
        c.setRatingRemark(remark);
        c.setRatedBy(actor);
        c.setRatedAt(Instant.now());
        repo.save(c);
        ratingHistory.save(new RatingChange(c.getId(), old, rating, remark, actor));
        if (remark != null) remarks.save(new HrRemark(c, actor, "Rating scale " + rating + "/10: " + remark));
        return detail(id);
    }

    /**
     * Records that HR checked the candidate's Aadhaar by hand (original card, uploaded copy, DigiLocker or QR code)
     * and what they found. Recording again replaces the earlier check; every change is in the activity log.
     */
    public CandidateDetail verifyAadhaar(Long id, AadhaarVerifyRequest req, String actor) {
        if (req.method() == AadhaarVerification.Method.E_AADHAAR_SIGNED) {
            throw ApiException.badRequest("Upload the e-Aadhaar PDF to use this method");
        }
        Candidate c = get(id);
        String last4 = trim(req.last4());
        String note = trim(req.note());
        if (req.result() == AadhaarVerification.Result.MISMATCH && note == null) {
            throw ApiException.badRequest("Write what did not match");
        }
        boolean again = c.getAadhaarVerification() != null;
        AadhaarVerification previous = c.getAadhaarVerification();
        AadhaarVerification check = new AadhaarVerification(req.result(), req.method(), last4, note, actor, Instant.now());
        // Only a code confirmed on the server counts; updating a check keeps an earlier confirmation.
        AadhaarOtpService.Confirmation confirmation = otp.take(id);
        if (confirmation != null) {
            check.setOtpConfirmation(confirmation.sentTo(), confirmation.confirmedAt());
        } else if (previous != null) {
            check.setOtpConfirmation(previous.getOtpSentTo(), previous.getOtpConfirmedAt());
        }
        c.setAadhaarVerification(check);
        repo.save(c);
        audit.record(req.result() == AadhaarVerification.Result.VERIFIED ? "AADHAAR_VERIFIED" : "AADHAAR_MISMATCH", "CANDIDATE", c.getId(),
                (again ? "Aadhaar check updated: " : "Aadhaar check: ") + req.result().label.toLowerCase()
                        + " (" + req.method().label + (last4 == null ? "" : ", ending " + last4) + ")"
                        + (note == null ? "" : " - " + note)
                        + (confirmation == null ? "" : " - candidate confirmed by emailed code"));
        return detail(id);
    }

    /** Marks Aadhaar verified when the uploaded e-Aadhaar PDF passes every check; otherwise nothing changes. */
    public CandidateDetail verifyEAadhaar(Long id, byte[] pdf, String password, String actor) {
        Candidate c = get(id);
        EAadhaarVerifier.Result result = eAadhaar.verify(pdf, password, c.getFullName(), c.getDateOfBirth());
        AadhaarVerification previous = c.getAadhaarVerification();
        AadhaarVerification check = new AadhaarVerification(AadhaarVerification.Result.VERIFIED,
                AadhaarVerification.Method.E_AADHAAR_SIGNED, result.last4(), null, actor, Instant.now());
        if (previous != null) check.setOtpConfirmation(previous.getOtpSentTo(), previous.getOtpConfirmedAt());
        c.setAadhaarVerification(check);
        repo.save(c);
        audit.record("AADHAAR_VERIFIED", "CANDIDATE", c.getId(), "Aadhaar verified from a UIDAI signed e-Aadhaar PDF"
                + (result.last4() == null ? "" : ", ending " + result.last4()));
        return detail(id);
    }

    /** Emails the candidate a one-time code to confirm they agree to the Aadhaar check. */
    public AadhaarOtpService.OtpSent sendAadhaarOtp(Long id) {
        Candidate c = get(id);
        AadhaarOtpService.OtpSent sent = otp.send(c);
        audit.record("AADHAAR_OTP_SENT", "CANDIDATE", c.getId(), "Confirmation code for the Aadhaar check emailed to the candidate");
        return sent;
    }

    public AadhaarOtpService.Confirmation confirmAadhaarOtp(Long id, String code) {
        Candidate c = get(id);
        AadhaarOtpService.Confirmation confirmation = otp.confirm(c.getId(), code);
        audit.record("AADHAAR_OTP_CONFIRMED", "CANDIDATE", c.getId(), "Candidate confirmed the Aadhaar check with the emailed code");
        return confirmation;
    }

    /** Removes a recorded Aadhaar check (e.g. recorded on the wrong candidate). */
    public CandidateDetail clearAadhaarVerification(Long id, String actor) {
        Candidate c = get(id);
        if (c.getAadhaarVerification() == null) throw ApiException.badRequest("Aadhaar has not been checked yet");
        c.setAadhaarVerification(null);
        repo.save(c);
        audit.record("AADHAAR_CHECK_REMOVED", "CANDIDATE", c.getId(), "Aadhaar check removed; it is not verified any more");
        return detail(id);
    }

    /** Archives (hides from the active list) or restores a candidate. Records are never deleted. */
    public CandidateDetail archive(Long id, ArchiveRequest req, String actor) {
        Candidate c = get(id);
        if (c.isArchived() == req.archived()) {
            throw ApiException.badRequest(req.archived() ? "The candidate is already archived" : "The candidate is not archived");
        }
        String reason = trim(req.reason());
        c.setArchived(req.archived());
        c.setArchivedAt(req.archived() ? Instant.now() : null);
        c.setArchivedBy(req.archived() ? actor : null);
        c.setArchiveReason(req.archived() ? reason : null);
        repo.save(c);
        audit.record(req.archived() ? "CANDIDATE_ARCHIVED" : "CANDIDATE_RESTORED", "CANDIDATE", c.getId(),
                (req.archived() ? "Archived" : "Restored from archive") + (reason != null ? " - " + reason : ""));
        return detail(id);
    }

    /** Guideline label for a rating; HR makes the final call. */
    public static String ratingLabel(int rating) {
        if (rating <= 2) return "Not Suitable";
        if (rating <= 4) return "Low Match";
        if (rating <= 6) return "Average Match";
        if (rating <= 8) return "Good Match";
        return "Excellent Match";
    }

    public RemarkResponse addRemark(Long id, RemarkRequest req, String actor) {
        Candidate c = get(id);
        HrRemark.NoteType type = req.type() == null ? HrRemark.NoteType.GENERAL : req.type();
        String ref = noteReference(type, req.referenceNo());
        HrRemark r = remarks.save(new HrRemark(c, actor, req.remark().trim(), type, ref));
        audit.record("REMARK_ADDED", "CANDIDATE", c.getId(), noteLabel(type) + " note added" + (ref == null ? "" : " (ref " + ref + ")"));
        return RemarkResponse.from(r);
    }

    /** Only the note's author or an administrator may change or delete it. */
    public RemarkResponse editRemark(Long id, Long remarkId, RemarkRequest req, String actor, boolean admin) {
        HrRemark r = ownNote(id, remarkId, actor, admin);
        HrRemark.NoteType type = req.type() == null ? r.getType() : req.type();
        String ref = noteReference(type, req.referenceNo());
        r.edit(req.remark().trim(), type, ref, actor);
        remarks.save(r);
        audit.record("REMARK_EDITED", "CANDIDATE", id, noteLabel(type) + " note edited");
        return RemarkResponse.from(r);
    }

    public void deleteRemark(Long id, Long remarkId, String actor, boolean admin) {
        HrRemark r = ownNote(id, remarkId, actor, admin);
        remarks.delete(r);
        audit.record("REMARK_DELETED", "CANDIDATE", id, noteLabel(r.getType()) + " note by " + r.getAuthor() + " deleted");
    }

    private HrRemark ownNote(Long candidateId, Long remarkId, String actor, boolean admin) {
        HrRemark r = remarks.findById(remarkId).filter(x -> candidateId.equals(x.getCandidateId()))
                .orElseThrow(() -> ApiException.notFound("Note"));
        if (!admin && !actor.equals(r.getAuthor())) {
            throw new ApiException(org.springframework.http.HttpStatus.FORBIDDEN, "Only the person who wrote this note (or an administrator) can change it");
        }
        return r;
    }

    private static String noteReference(HrRemark.NoteType type, String referenceNo) {
        String ref = StringUtils.hasText(referenceNo) ? referenceNo.trim() : null;
        if (type == HrRemark.NoteType.REFERENCE && ref == null) throw ApiException.badRequest("Enter the reference number");
        return ref;
    }

    private static String noteLabel(HrRemark.NoteType type) {
        return switch (type) {
            case GENERAL -> "General";
            case CALL -> "Phone call";
            case INTERVIEW -> "Interview";
            case REFERENCE -> "Reference";
        };
    }

    /**
     * Assigns the human-readable ID after the row has its database id: a per-year serial and two-digit year (N-YY, e.g. 1-26)
     * for real applicants, DEMO-N for demo rows so they never use up real serial numbers.
     */
    public static void assignCode(Candidate c, CandidateRepository repo) {
        if (c.getSource() == CandidateSource.DEMO) {
            c.setCandidateCode("DEMO-" + c.getId());
            return;
        }
        int year = (c.getApplicationDate() == null ? LocalDate.now() : c.getApplicationDate()).getYear();
        long serial = repo.countBySourceNotAndApplicationDateBetweenAndIdLessThanEqual(
                CandidateSource.DEMO, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), c.getId());
        c.setCandidateCode(serial + "-" + String.format("%02d", year % 100));
    }

    private Candidate get(Long id) {
        return repo.findById(id).orElseThrow(() -> ApiException.notFound("Candidate"));
    }

    private static String trim(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }

    private static <T> void set(List<String> changed, String label, T oldValue, T newValue, java.util.function.Consumer<T> setter) {
        if (!Objects.equals(oldValue, newValue)) {
            changed.add(label);
            setter.accept(newValue);
        }
    }
}
