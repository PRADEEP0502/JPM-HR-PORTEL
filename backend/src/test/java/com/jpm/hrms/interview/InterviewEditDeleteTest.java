package com.jpm.hrms.interview;

import com.jpm.hrms.audit.AuditService;
import com.jpm.hrms.candidate.Candidate;
import com.jpm.hrms.candidate.CandidateEnums.InterviewStatus;
import com.jpm.hrms.candidate.CandidateRepository;
import com.jpm.hrms.common.ApiException;
import com.jpm.hrms.interview.InterviewDtos.UpdateDetailsRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InterviewEditDeleteTest {
    private static final Instant NOW = Instant.parse("2026-12-10T05:00:00Z");

    InterviewRepository interviews = mock(InterviewRepository.class);
    CandidateRepository candidates = mock(CandidateRepository.class);
    AuditService audit = mock(AuditService.class);
    InterviewerService interviewerService = mock(InterviewerService.class);
    InterviewService service;
    Interview interview;

    @BeforeEach
    void setUp() {
        service = new InterviewService(interviews, candidates, mock(InterviewViews.class), interviewerService, audit,
                Clock.fixed(NOW, ZoneOffset.UTC), ZoneId.of("Asia/Kolkata"));
        Candidate c = new Candidate();
        c.assignId(5L);
        interview = new Interview();
        interview.assignId(9L);
        interview.setCandidate(c);
        interview.setInterviewer("Ravi");
        interview.setDurationMinutes(30);
        interview.setScheduledAt(NOW.plus(2, ChronoUnit.DAYS));
        interview.setStatus(InterviewStatus.SCHEDULED);
        when(interviewerService.resolve(any(), any())).thenAnswer(a -> new InterviewerService.Interviewer(((String) a.getArgument(0)).trim(), (String) a.getArgument(1)));
        when(interviews.findById(9L)).thenReturn(Optional.of(interview));
        when(candidates.findById(5L)).thenReturn(Optional.of(c));
    }

    @Test
    void deleteRemovesTheInterviewAndLogsIt() {
        service.delete(9L);
        verify(interviews).delete(interview);
        verify(audit).record(eq("INTERVIEW_DELETED"), any(), any(), any());
    }

    @Test
    void deleteKeepsAnInterviewThatHasFeedback() {
        interview.setRecommendation(Interview.Recommendation.RECOMMEND);
        interview.setFeedback("Good");
        assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(ApiException.class).hasMessageContaining("cannot be deleted");
        verify(interviews, never()).delete(any(Interview.class));
    }

    @Test
    void editCanMoveTheInterviewToAnotherTime() {
        Instant later = NOW.plus(3, ChronoUnit.DAYS);
        service.updateDetails(9L, new UpdateDetailsRequest(later, 45, null, "Ravi", Interview.Mode.VIDEO, null, null, null));
        assertThat(interview.getScheduledAt()).isEqualTo(later);
        assertThat(interview.getDurationMinutes()).isEqualTo(45);
        assertThat(interview.getMode()).isEqualTo(Interview.Mode.VIDEO);
    }

    @Test
    void editWithoutATimeKeepsTheCurrentOne() {
        Instant before = interview.getScheduledAt();
        service.updateDetails(9L, new UpdateDetailsRequest(null, 30, null, "Ravi", Interview.Mode.IN_PERSON, null, "note", null));
        assertThat(interview.getScheduledAt()).isEqualTo(before);
        assertThat(interview.getRemarks()).isEqualTo("note");
    }

    @Test
    void editCannotMoveItIntoThePast() {
        assertThatThrownBy(() -> service.updateDetails(9L, new UpdateDetailsRequest(NOW.minus(1, ChronoUnit.HOURS), 30, null, "Ravi",
                Interview.Mode.IN_PERSON, null, null, null))).isInstanceOf(ApiException.class).hasMessageContaining("future");
        assertThat(interview.getScheduledAt()).isAfter(NOW);
    }
}
