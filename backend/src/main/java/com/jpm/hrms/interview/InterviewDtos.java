package com.jpm.hrms.interview;

import com.jpm.hrms.candidate.Candidate;
import com.jpm.hrms.candidate.CandidateEnums.InterviewStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class InterviewDtos {
    private InterviewDtos() {
    }

    public record InterviewResponse(Long id, Long candidateId, String candidateCode, String candidateName,
                                    String departmentName, Instant scheduledAt, int durationMinutes, String roundName,
                                    String interviewer, Interview.Mode mode, String location, InterviewStatus status,
                                    String remarks, String createdBy, Instant updatedAt, String interviewerUsername,
                                    Interview.Recommendation recommendation, String feedback, String feedbackBy,
                                    Instant feedbackAt) {
        /** {@code departmentName} is the configured department's name or the submitted department text. */
        public static InterviewResponse from(Interview i, Candidate c, String departmentName) {
            return new InterviewResponse(i.getId(), i.getCandidateId(), c == null ? null : c.getCandidateCode(),
                    c == null ? "(candidate not found)" : c.getFullName(), departmentName,
                    i.getScheduledAt(), i.getDurationMinutes(), i.getRoundName(), i.getInterviewer(), i.getMode(),
                    i.getLocation(), i.getStatus(), i.getRemarks(), i.getCreatedBy(), i.getUpdatedAt(), i.getInterviewerUsername(),
                    i.getRecommendation(), i.getFeedback(), i.getFeedbackBy(), i.getFeedbackAt());
        }
    }

    public record ScheduleRequest(@NotNull Long candidateId,
                                  @NotNull Instant scheduledAt,
                                  @Min(15) @Max(480) int durationMinutes,
                                  @Size(max = 100) String roundName,
                                  @NotBlank @Size(max = 150) String interviewer,
                                  @NotNull Interview.Mode mode,
                                  @Size(max = 300) String location,
                                  @Size(max = 2000) String remarks,
                                  /* the picked interviewer account; null when the interviewer was typed */
                                  @Size(max = 100) String interviewerUsername) {
    }

    /** Several candidates at the same date and time (group interview). sendEmail = email each invitation right away. */
    public record GroupScheduleRequest(@NotEmpty @Size(max = 100) List<@NotNull Long> candidateIds,
                                       @NotNull Instant scheduledAt,
                                       @Min(15) @Max(480) int durationMinutes,
                                       @Size(max = 100) String roundName,
                                       @NotBlank @Size(max = 150) String interviewer,
                                       @NotNull Interview.Mode mode,
                                       @Size(max = 300) String location,
                                       @Size(max = 2000) String remarks,
                                       boolean sendEmail,
                                       @Size(max = 100) String interviewerUsername) {
    }

    /** One per candidate: the interview, or why it was not scheduled; emailError is set when the email failed. */
    public record GroupScheduleResult(Long candidateId, String candidateName, InterviewResponse interview, String error,
                                      boolean emailSent, String emailError) {
    }

    /** scheduledAt is optional: when given and different, the interview moves to that date and time. */
    public record UpdateDetailsRequest(Instant scheduledAt,
                                       @Min(15) @Max(480) int durationMinutes,
                                       @Size(max = 100) String roundName,
                                       @NotBlank @Size(max = 150) String interviewer,
                                       @NotNull Interview.Mode mode,
                                       @Size(max = 300) String location,
                                       @Size(max = 2000) String remarks,
                                       @Size(max = 100) String interviewerUsername) {
    }

    /** newScheduledAt is required when status = RESCHEDULED. */
    public record StatusRequest(@NotNull InterviewStatus status, @Size(max = 2000) String remarks, Instant newScheduledAt) {
    }
}
