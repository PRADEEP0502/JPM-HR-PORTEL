package com.jpm.hrms.candidate;

import com.jpm.hrms.audit.AuditService;
import com.jpm.hrms.common.ApiException;
import com.jpm.hrms.candidate.CandidateDtos.AadhaarOtpConfirmRequest;
import com.jpm.hrms.candidate.CandidateDtos.AadhaarVerifyRequest;
import com.jpm.hrms.candidate.CandidateDtos.ArchiveRequest;
import com.jpm.hrms.candidate.CandidateDtos.CandidateDetail;
import com.jpm.hrms.candidate.CandidateDtos.CandidateListItem;
import com.jpm.hrms.candidate.CandidateDtos.DocumentResponse;
import com.jpm.hrms.candidate.CandidateDtos.RatingRequest;
import com.jpm.hrms.candidate.CandidateDtos.RemarkRequest;
import com.jpm.hrms.candidate.CandidateDtos.RemarkResponse;
import com.jpm.hrms.candidate.CandidateDtos.StatusUpdateRequest;
import com.jpm.hrms.candidate.CandidateDtos.UpdateCandidateRequest;
import com.jpm.hrms.common.PageResponse;
import com.jpm.hrms.department.DepartmentDirectory;
import com.jpm.hrms.document.CandidateDocument.DocType;
import com.jpm.hrms.document.DocumentService;
import com.jpm.hrms.report.TableExporter;
import jakarta.validation.Valid;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
public class CandidateController {
    private final CandidateService service;
    private final DocumentService documents;
    private final AuditService audit;
    private final DepartmentDirectory depts;
    private final CandidateResetService reset;

    public CandidateController(CandidateService service, DocumentService documents, AuditService audit,
                               DepartmentDirectory depts, CandidateResetService reset) {
        this.reset = reset;
        this.depts = depts;
        this.service = service;
        this.documents = documents;
        this.audit = audit;
    }

    @GetMapping("/candidates")
    public PageResponse<CandidateListItem> list(CandidateQuery query,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "10") int size,
                                                @RequestParam(defaultValue = "applicationDate") String sort,
                                                @RequestParam(defaultValue = "desc") String dir) {
        return service.list(query.toFilter(), page, size, sort, dir);
    }

    /**
     * Exports the currently filtered list as Excel or CSV ({@code format=csv}). Personal details beyond contact info
     * (DOB, address, salary), internal rating notes and credentials are never exported.
     */
    @GetMapping("/candidates/export")
    public ResponseEntity<byte[]> export(CandidateQuery query,
                                         @RequestParam(defaultValue = "applicationDate") String sort,
                                         @RequestParam(defaultValue = "desc") String dir,
                                         @RequestParam(defaultValue = "xlsx") String format) {
        List<Candidate> all = service.listAll(query.toFilter(), sort, dir);
        DepartmentDirectory.Names names = depts.snapshot();
        List<List<Object>> rows = new ArrayList<>();
        for (Candidate c : all) {
            List<Object> r = new ArrayList<>();
            r.add(c.getCandidateCode());
            r.add(c.getFullName());
            r.add(c.getMobile());
            r.add(c.getEmail());
            r.add(names.nameOrRaw(c));
            r.add(c.getPosition());
            r.add(c.getHiringSource());
            r.add(c.getQualification());
            r.add(c.getExperienceYears());
            r.add(c.getApplicationDate());
            r.add(c.getJoiningDate() == null ? "—" : c.getJoiningDate());
            r.add(c.getProfileRating() == null ? "Not Rated" : c.getProfileRating());
            r.add(c.getApplicationStatus().label);
            r.add(c.getInterviewStatus().label);
            r.add(c.getVerificationStatus().label);
            r.add(c.getAadhaarVerification() == null ? "Not checked" : c.getAadhaarVerification().getResult().label);
            r.add(c.getAddress());
            r.add(c.getCity());
            r.add(c.getDistrict());
            r.add(c.getState());
            r.add(c.getPincode());
            r.add(c.getTravelMode());
            r.add(c.getCurrentLocation());
            r.add(c.getHomeMapLink());
            r.add(c.getHomeDistanceKm());
            r.add(c.getHomeRoadKm());
            rows.add(r);
        }
        var response = TableExporter.export(format, "Candidates", "JPM HR Portal - Candidate List (" + all.size() + ")",
                List.of("Candidate ID", "Name", "Mobile", "Email", "Department", "Sub-work", "Source", "Qualification", "Experience (yrs)",
                        "Application Date", "Joining Date", "Rating Scale", "Application Status", "Interview Status", "Verification", "Aadhaar",
                        "Address", "City / Town", "District", "State", "PIN code", "Mode of travel", "Current location", "Home map link", "Straight-line distance (km)", "Road distance (km)"),
                rows, "candidates");
        audit.record("EXPORT", "CANDIDATE", null, "Exported " + all.size() + " candidates to " + format.toUpperCase());
        return response;
    }

    /** Archives (hides from the active list) or restores a candidate. Nothing is deleted. */
    @PatchMapping("/candidates/{id}/archive")
    public CandidateDetail archive(@PathVariable Long id, @Valid @RequestBody ArchiveRequest req, Authentication auth) {
        return service.archive(id, req, auth.getName());
    }

    /** Recruitment pipeline board: active candidates per status (newest first). */
    @GetMapping("/pipeline")
    public List<CandidateService.PipelineColumn> pipeline(@RequestParam(required = false) Long departmentId,
                                                          @RequestParam(defaultValue = "25") int limit) {
        return service.pipeline(departmentId, limit);
    }

    @GetMapping("/candidates/{id}")
    public CandidateDetail detail(@PathVariable Long id) {
        return service.detail(id);
    }

    /** Adds an applicant by hand (source MANUAL); the Google Form is not needed. */
    @PostMapping("/candidates")
    @ResponseStatus(HttpStatus.CREATED)
    public CandidateDetail create(@Valid @RequestBody UpdateCandidateRequest req, Authentication auth) {
        return service.create(req, auth.getName());
    }

    public record ResetRequest(String confirm) {
    }

    /** Permanently deletes every candidate. The caller must send {"confirm": "DELETE ALL"}. */
    @PostMapping("/admin/candidates/reset")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, Integer> resetAll(@RequestBody ResetRequest req, Authentication auth) {
        if (req == null || !"DELETE ALL".equals(req.confirm())) {
            throw ApiException.badRequest("Type DELETE ALL to confirm");
        }
        return Map.of("removed", reset.deleteAll(auth.getName()));
    }

    @PutMapping("/candidates/{id}")
    public CandidateDetail update(@PathVariable Long id, @Valid @RequestBody UpdateCandidateRequest req) {
        return service.update(id, req);
    }

    @PatchMapping("/candidates/{id}/status")
    public CandidateDetail updateStatus(@PathVariable Long id, @Valid @RequestBody StatusUpdateRequest req, Authentication auth) {
        return service.updateStatus(id, req, auth.getName());
    }

    public record JoiningDateRequest(java.time.LocalDate joiningDate) {
    }

    @PatchMapping("/candidates/{id}/joining-date")
    public CandidateDetail updateJoiningDate(@PathVariable Long id, @RequestBody JoiningDateRequest req, Authentication auth) {
        return service.updateJoiningDate(id, req == null ? null : req.joiningDate(), auth.getName());
    }

    /** Profile Match Rating (1-10), set by HR / admin after reviewing the application. Never exposed to candidates. */
    @PatchMapping("/candidates/{id}/rating")
    public CandidateDetail rate(@PathVariable Long id, @Valid @RequestBody RatingRequest req, Authentication auth) {
        return service.rate(id, req, auth.getName());
    }

    /** HR records that they checked the candidate's Aadhaar by hand, and what they found. */
    @PutMapping("/candidates/{id}/aadhaar-verification")
    public CandidateDetail verifyAadhaar(@PathVariable Long id, @Valid @RequestBody AadhaarVerifyRequest req, Authentication auth) {
        return service.verifyAadhaar(id, req, auth.getName());
    }

    /** The PDF is checked in memory and not stored. */
    @PostMapping(value = "/candidates/{id}/aadhaar-verification/e-aadhaar", consumes = "multipart/form-data")
    public CandidateDetail verifyEAadhaar(@PathVariable Long id,
                                          @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
                                          @RequestParam(value = "password", defaultValue = "") String password,
                                          @RequestParam("consent") boolean consent,
                                          Authentication auth) throws java.io.IOException {
        if (!consent) throw ApiException.badRequest("The candidate's consent is required");
        if (file.isEmpty() || file.getSize() > 5 * 1024 * 1024) throw ApiException.badRequest("Upload the e-Aadhaar PDF (up to 5 MB)");
        return service.verifyEAadhaar(id, file.getBytes(), password, auth.getName());
    }

    @PostMapping("/candidates/{id}/aadhaar-otp")
    public AadhaarOtpService.OtpSent sendAadhaarOtp(@PathVariable Long id) {
        return service.sendAadhaarOtp(id);
    }

    @PostMapping("/candidates/{id}/aadhaar-otp/confirm")
    public AadhaarOtpService.Confirmation confirmAadhaarOtp(@PathVariable Long id, @Valid @RequestBody AadhaarOtpConfirmRequest req) {
        return service.confirmAadhaarOtp(id, req.code());
    }

    @DeleteMapping("/candidates/{id}/aadhaar-verification")
    public CandidateDetail clearAadhaarVerification(@PathVariable Long id, Authentication auth) {
        return service.clearAadhaarVerification(id, auth.getName());
    }

    @PostMapping("/candidates/{id}/remarks")
    @ResponseStatus(HttpStatus.CREATED)
    public RemarkResponse addRemark(@PathVariable Long id, @Valid @RequestBody RemarkRequest req, Authentication auth) {
        return service.addRemark(id, req, auth.getName());
    }

    @PutMapping("/candidates/{id}/remarks/{remarkId}")
    public RemarkResponse editRemark(@PathVariable Long id, @PathVariable Long remarkId, @Valid @RequestBody RemarkRequest req,
                                     Authentication auth) {
        return service.editRemark(id, remarkId, req, auth.getName(), isAdmin(auth));
    }

    @DeleteMapping("/candidates/{id}/remarks/{remarkId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRemark(@PathVariable Long id, @PathVariable Long remarkId, Authentication auth) {
        service.deleteRemark(id, remarkId, auth.getName(), isAdmin(auth));
    }

    private static boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @PostMapping(value = "/candidates/{id}/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse upload(@PathVariable Long id, @RequestParam DocType type,
                                   @RequestParam(defaultValue = "false") boolean consent,
                                   @RequestPart("file") MultipartFile file, Authentication auth) {
        return documents.upload(id, type, file, consent, auth.getName());
    }

    @GetMapping("/candidates/{id}/resume")
    public ResponseEntity<InputStreamResource> resume(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean inline) {
        return documents.latestResume(id, inline);
    }

    @DeleteMapping("/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@PathVariable Long documentId) {
        documents.delete(documentId);
    }

    @GetMapping("/documents/{documentId}/download")
    /** {@code inline=true} returns PDF / images with their real type for the in-browser resume viewer. */
    public ResponseEntity<InputStreamResource> download(@PathVariable Long documentId, @RequestParam(defaultValue = "false") boolean inline) {
        return documents.download(documentId, inline);
    }
}
