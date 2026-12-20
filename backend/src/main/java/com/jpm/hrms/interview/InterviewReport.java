package com.jpm.hrms.interview;

import com.jpm.hrms.common.SequencedEntity;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * The report HR saves after an interview from the candidate's profile: the questions that were asked with the answers,
 * and a short summary. It is kept apart from the notes because the answers can be long.
 */
@Document("interview_reports")
public class InterviewReport implements SequencedEntity {

    /** One question that was asked and what the candidate answered (the Tamil wording is kept when it was used). */
    public record Entry(String question, String questionTa, String answer) {}

    @Id
    private Long id;

    private Long candidateId;

    /** The interview this report is about, when one was chosen. */
    private Long interviewId;

    /** For example "Mon, 21 Dec 2026, 10:30 AM with Ravi". */
    private String interviewLabel;

    private String round;

    private String post;

    private String summary;

    private List<Entry> entries;

    /** How many questions were on the screen (answered or not). */
    private int totalQuestions;

    private String author;

    private Instant createdAt;

    protected InterviewReport() {
    }

    public InterviewReport(Long candidateId, Long interviewId, String interviewLabel, String round, String post, String summary,
                           List<Entry> entries, int totalQuestions, String author) {
        this.candidateId = candidateId;
        this.interviewId = interviewId;
        this.interviewLabel = interviewLabel;
        this.round = round;
        this.post = post;
        this.summary = summary;
        this.entries = entries;
        this.totalQuestions = totalQuestions;
        this.author = author;
        this.createdAt = Instant.now();
    }

    /** Corrects the answers and the summary; the questions, the author and the date stay as they were. */
    public void correct(String summary, List<Entry> entries) {
        this.summary = summary;
        this.entries = entries;
    }

    public Long getId() { return id; }
    @Override
    public void assignId(Long id) { this.id = id; }
    public Long getCandidateId() { return candidateId; }
    public Long getInterviewId() { return interviewId; }
    public String getInterviewLabel() { return interviewLabel; }
    public String getRound() { return round; }
    public String getPost() { return post; }
    public String getSummary() { return summary; }
    public List<Entry> getEntries() { return entries == null ? List.of() : entries; }
    public int getTotalQuestions() { return totalQuestions; }
    public String getAuthor() { return author; }
    public Instant getCreatedAt() { return createdAt; }
}
