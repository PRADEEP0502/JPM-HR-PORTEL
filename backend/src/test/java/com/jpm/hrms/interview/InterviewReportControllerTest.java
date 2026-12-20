package com.jpm.hrms.interview;

import com.jpm.hrms.audit.AuditService;
import com.jpm.hrms.candidate.CandidateRepository;
import com.jpm.hrms.common.ApiException;
import com.jpm.hrms.interview.InterviewReportController.EditRequest;
import com.jpm.hrms.interview.InterviewReportController.EntryRequest;
import com.jpm.hrms.interview.InterviewReportController.ReportRequest;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InterviewReportControllerTest {
    private final InterviewReportRepository reports = mock(InterviewReportRepository.class);
    private final CandidateRepository candidates = mock(CandidateRepository.class);
    private final AuditService audit = mock(AuditService.class);
    private final InterviewReportController controller = new InterviewReportController(reports, candidates, audit);

    private static Authentication user(String name, String role) {
        return new UsernamePasswordAuthenticationToken(name, "x", List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void savesTheAnsweredQuestionsAndTheSummary() {
        when(candidates.existsById(7L)).thenReturn(true);
        when(reports.save(any(InterviewReport.class))).thenAnswer(i -> i.getArgument(0));
        var res = controller.add(7L, new ReportRequest(3L, " Mon 21 Dec with Ravi ", "AO round", "Data Entry", "  Good typing  ", 11,
                List.of(new EntryRequest(" What is your typing speed? ", " உங்கள் டைப்பிங் வேகம் என்ன? ", " 40 wpm "))), user("hr1", "HR"));
        assertThat(res.entries()).containsExactly(new InterviewReport.Entry("What is your typing speed?", "உங்கள் டைப்பிங் வேகம் என்ன?", "40 wpm"));
        assertThat(res.summary()).isEqualTo("Good typing");
        assertThat(res.answered()).isEqualTo(1);
        assertThat(res.totalQuestions()).isEqualTo(11);
        assertThat(res.author()).isEqualTo("hr1");
        assertThat(res.interviewLabel()).isEqualTo("Mon 21 Dec with Ravi");
    }

    @Test
    void anEmptyReportIsRefused() {
        when(candidates.existsById(7L)).thenReturn(true);
        assertThatThrownBy(() -> controller.add(7L, new ReportRequest(null, null, null, null, "  ", 5, List.of()), user("hr1", "HR")))
                .isInstanceOf(ApiException.class);
        verify(reports, never()).save(any());
    }

    @Test
    void onlyTheAuthorOrAnAdministratorDeletes() {
        InterviewReport r = new InterviewReport(7L, null, null, "HR round", null, "ok", List.of(), 0, "hr1");
        when(reports.findById(5L)).thenReturn(Optional.of(r));
        assertThatThrownBy(() -> controller.delete(7L, 5L, user("hr2", "HR"))).isInstanceOf(ApiException.class);
        verify(reports, never()).delete(any());
        controller.delete(7L, 5L, user("hr1", "HR"));
        controller.delete(7L, 5L, user("boss", "ADMIN"));
        verify(reports, org.mockito.Mockito.times(2)).delete(r);
    }

    @Test
    void theAuthorCorrectsAnswersAndAnEmptiedAnswerIsTakenOut() {
        InterviewReport r = new InterviewReport(7L, null, null, "HR round", null, "ok",
                List.of(new InterviewReport.Entry("Q1", "T1", "wrong"), new InterviewReport.Entry("Q2", null, "noise")), 6, "hr1");
        when(reports.findById(5L)).thenReturn(Optional.of(r));
        when(reports.save(any(InterviewReport.class))).thenAnswer(i -> i.getArgument(0));
        var res = controller.edit(7L, 5L, new EditRequest(" good ", List.of(" right ", "  ")), user("hr1", "HR"));
        assertThat(res.entries()).containsExactly(new InterviewReport.Entry("Q1", "T1", "right"));
        assertThat(res.summary()).isEqualTo("good");
        assertThat(res.author()).isEqualTo("hr1");
    }

    @Test
    void editIsRefusedForOthersForAStaleReportAndWhenNothingIsLeft() {
        InterviewReport r = new InterviewReport(7L, null, null, null, null, null,
                List.of(new InterviewReport.Entry("Q1", null, "a")), 6, "hr1");
        when(reports.findById(5L)).thenReturn(Optional.of(r));
        assertThatThrownBy(() -> controller.edit(7L, 5L, new EditRequest(null, List.of("b")), user("hr2", "HR"))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> controller.edit(7L, 5L, new EditRequest(null, List.of("b", "c")), user("hr1", "HR"))).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> controller.edit(7L, 5L, new EditRequest(" ", List.of(" ")), user("hr1", "HR"))).isInstanceOf(ApiException.class);
        verify(reports, never()).save(any());
    }

    @Test
    void aReportOfAnotherCandidateIsNotFound() {
        InterviewReport r = new InterviewReport(8L, null, null, null, null, "ok", List.of(), 0, "hr1");
        when(reports.findById(5L)).thenReturn(Optional.of(r));
        assertThatThrownBy(() -> controller.delete(7L, 5L, user("hr1", "HR"))).isInstanceOf(ApiException.class);
    }
}
