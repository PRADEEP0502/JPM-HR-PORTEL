package com.jpm.hrms.interview;

import com.jpm.hrms.audit.AuditService;
import com.jpm.hrms.candidate.CandidateRepository;
import com.jpm.hrms.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** The interview reports on a candidate's profile: questions with answers and a summary, saved by HR. */
@RestController
@RequestMapping("/api/candidates/{candidateId}/interview-reports")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
public class InterviewReportController {

    public record EntryRequest(@NotBlank @Size(max = 500) String question,
                               @Size(max = 600) String questionTa,
                               @NotBlank @Size(max = 1500) String answer) {}

    public record ReportRequest(Long interviewId,
                                @Size(max = 200) String interviewLabel,
                                @Size(max = 100) String round,
                                @Size(max = 100) String post,
                                @Size(max = 2000) String summary,
                                @Min(0) int totalQuestions,
                                @Size(max = 40) List<@Valid EntryRequest> entries) {}

    /** The corrected summary and answers: one answer for each question in the report, in the same order. */
    public record EditRequest(@Size(max = 2000) String summary,
                              @NotNull @Size(max = 40) List<@NotNull @Size(max = 1500) String> answers) {}

    public record ReportResponse(Long id, Long interviewId, String interviewLabel, String round, String post, String summary,
                                 List<InterviewReport.Entry> entries, int answered, int totalQuestions, String author, Instant createdAt) {
        static ReportResponse from(InterviewReport r) {
            return new ReportResponse(r.getId(), r.getInterviewId(), r.getInterviewLabel(), r.getRound(), r.getPost(), r.getSummary(),
                    r.getEntries(), r.getEntries().size(), r.getTotalQuestions(), r.getAuthor(), r.getCreatedAt());
        }
    }

    private final InterviewReportRepository reports;
    private final CandidateRepository candidates;
    private final AuditService audit;

    public InterviewReportController(InterviewReportRepository reports, CandidateRepository candidates, AuditService audit) {
        this.reports = reports;
        this.candidates = candidates;
        this.audit = audit;
    }

    @GetMapping
    public List<ReportResponse> list(@PathVariable Long candidateId) {
        return reports.findByCandidateIdOrderByCreatedAtDesc(candidateId).stream().map(ReportResponse::from).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReportResponse add(@PathVariable Long candidateId, @Valid @RequestBody ReportRequest req, Authentication auth) {
        if (!candidates.existsById(candidateId)) throw ApiException.notFound("Candidate");
        List<InterviewReport.Entry> entries = req.entries() == null ? List.of()
                : req.entries().stream().map(e -> new InterviewReport.Entry(e.question().trim(),
                        StringUtils.hasText(e.questionTa()) ? e.questionTa().trim() : null, e.answer().trim())).toList();
        String summary = StringUtils.hasText(req.summary()) ? req.summary().trim() : null;
        if (entries.isEmpty() && summary == null) throw ApiException.badRequest("Answer at least one question or write a summary");
        InterviewReport r = reports.save(new InterviewReport(candidateId, req.interviewId(), trim(req.interviewLabel()), trim(req.round()),
                trim(req.post()), summary, entries, Math.max(req.totalQuestions(), entries.size()), auth.getName()));
        audit.record("INTERVIEW_REPORT_ADDED", "CANDIDATE", candidateId,
                "Interview report saved (" + entries.size() + " answers" + (r.getRound() == null ? "" : ", " + r.getRound()) + ")");
        return ReportResponse.from(r);
    }

    /** Corrects the answers and the summary. A question whose answer is emptied is taken out of the report. */
    @PutMapping("/{reportId}")
    public ReportResponse edit(@PathVariable Long candidateId, @PathVariable Long reportId, @Valid @RequestBody EditRequest req,
                               Authentication auth) {
        InterviewReport r = ownReport(candidateId, reportId, auth, "edit");
        List<InterviewReport.Entry> old = r.getEntries();
        if (req.answers().size() != old.size()) {
            throw ApiException.badRequest("This report was changed by someone else. Reload the page and try again");
        }
        List<InterviewReport.Entry> entries = new ArrayList<>();
        for (int i = 0; i < old.size(); i++) {
            String answer = trim(req.answers().get(i));
            if (answer != null) entries.add(new InterviewReport.Entry(old.get(i).question(), old.get(i).questionTa(), answer));
        }
        String summary = trim(req.summary());
        if (entries.isEmpty() && summary == null) throw ApiException.badRequest("Keep at least one answer or the summary");
        r.correct(summary, entries);
        InterviewReport saved = reports.save(r);
        audit.record("INTERVIEW_REPORT_EDITED", "CANDIDATE", candidateId, "Interview report by " + r.getAuthor() + " edited");
        return ReportResponse.from(saved);
    }

    /** Only the person who wrote the report, or an administrator, can delete it. */
    @DeleteMapping("/{reportId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long candidateId, @PathVariable Long reportId, Authentication auth) {
        InterviewReport r = ownReport(candidateId, reportId, auth, "delete");
        reports.delete(r);
        audit.record("INTERVIEW_REPORT_DELETED", "CANDIDATE", candidateId, "Interview report by " + r.getAuthor() + " deleted");
    }

    /** The candidate's report, when this person may change it: its author or an administrator. */
    private InterviewReport ownReport(Long candidateId, Long reportId, Authentication auth, String action) {
        InterviewReport r = reports.findById(reportId).filter(x -> candidateId.equals(x.getCandidateId()))
                .orElseThrow(() -> ApiException.notFound("Report"));
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        if (!admin && !auth.getName().equals(r.getAuthor())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the person who wrote this report (or an administrator) can " + action + " it");
        }
        return r;
    }

    private static String trim(String s) {
        return StringUtils.hasText(s) ? s.trim() : null;
    }
}
