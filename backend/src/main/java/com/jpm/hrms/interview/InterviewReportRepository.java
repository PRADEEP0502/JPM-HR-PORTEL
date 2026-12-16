package com.jpm.hrms.interview;

import com.jpm.hrms.common.CriteriaRepository;

import java.util.List;

public interface InterviewReportRepository extends CriteriaRepository<InterviewReport, Long> {
    List<InterviewReport> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    void deleteByCandidateIdIn(List<Long> candidateIds);
}
