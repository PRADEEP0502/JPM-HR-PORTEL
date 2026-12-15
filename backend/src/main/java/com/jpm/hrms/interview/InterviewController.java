package com.jpm.hrms.interview;

import com.jpm.hrms.common.PageResponse;
import com.jpm.hrms.interview.InterviewDtos.GroupScheduleRequest;
import com.jpm.hrms.interview.InterviewDtos.GroupScheduleResult;
import com.jpm.hrms.interview.InterviewDtos.InterviewResponse;
import com.jpm.hrms.interview.InterviewDtos.ScheduleRequest;
import com.jpm.hrms.interview.InterviewDtos.StatusRequest;
import com.jpm.hrms.interview.InterviewDtos.UpdateDetailsRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/interviews")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
public class InterviewController {
    private final InterviewService service;
    private final GroupInterviewService groups;

    public InterviewController(InterviewService service, GroupInterviewService groups) {
        this.service = service;
        this.groups = groups;
    }

    @GetMapping
    public PageResponse<InterviewResponse> list(@RequestParam(defaultValue = "UPCOMING") InterviewService.Scope scope,
                                                @RequestParam(required = false) String q,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return service.list(scope, q, from, to, page, size);
    }

    /** The round (HR, AO, MD) and post question lists, for the Interview Q&amp;A on the candidate's profile. */
    @GetMapping("/question-guide")
    public QuestionGuideResponse questionGuide() {
        return new QuestionGuideResponse(InterviewQuestionGuide.GUIDES, InterviewQuestionGuide.POSTS);
    }

    public record QuestionGuideResponse(List<InterviewQuestionGuide.Guide> rounds, List<InterviewQuestionGuide.PostGuide> posts) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InterviewResponse schedule(@Valid @RequestBody ScheduleRequest req, Authentication auth) {
        return service.schedule(req, auth.getName());
    }

    /** Many candidates at the same date and time; each result says whether that candidate was scheduled and emailed. */
    @PostMapping("/group")
    public List<GroupScheduleResult> scheduleGroup(@Valid @RequestBody GroupScheduleRequest req, Authentication auth) {
        return groups.schedule(req, auth.getName());
    }

    @PutMapping("/{id}")
    public InterviewResponse update(@PathVariable Long id, @Valid @RequestBody UpdateDetailsRequest req) {
        return service.updateDetails(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }

    @PatchMapping("/{id}/status")
    public InterviewResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StatusRequest req) {
        return service.updateStatus(id, req);
    }
}
