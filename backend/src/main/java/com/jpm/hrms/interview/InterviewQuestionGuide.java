package com.jpm.hrms.interview;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The question guide an interviewer gets with the interview details: who takes the round (HR, AO or MD) and what
 * that round should cover. The round is picked when the interview is scheduled and stored in {@link Interview#getRoundName()}.
 */
public final class InterviewQuestionGuide {

    public record Guide(String key, String title, String focus, List<String> questions) {}

    public static final List<Guide> GUIDES = List.of(
            new Guide("HR", "HR round", "Background, attitude, stability and fit with the company",
                    List.of(
                            "Tell me about yourself and your family background.",
                            "Why do you want to leave your current job (or why are you looking now)?",
                            "Why do you want to join us, and what do you know about the company?",
                            "Current salary, expected salary and notice period.",
                            "Are you comfortable with the shift timings, the location and travel?",
                            "Any gap in your career? What were you doing?",
                            "What are your strengths and weaknesses?",
                            "How do you handle pressure, conflict or a difficult colleague?",
                            "Where do you see yourself in 3 years?",
                            "Can you join on time, and can you bring your documents and references?")),
            new Guide("AO", "AO round", "Work knowledge, accuracy and day-to-day handling of the job",
                    List.of(
                            "Walk me through your last role: daily work, reports and who you reported to.",
                            "Which tools, software or systems have you used (Excel, Tally, ERP, etc.)?",
                            "How do you plan and track your daily and monthly work?",
                            "Give an example of a mistake you found and how you fixed it.",
                            "How do you handle a deadline when you have too much work?",
                            "How do you keep records, files and documents in order?",
                            "A small practical task or scenario from this job: how would you do it?",
                            "How do you work with other departments and follow company rules?",
                            "Rate your own skills for this position, and what do you still need to learn?")),
            new Guide("MD", "MD round", "Final decision: attitude, long-term fit, responsibility and the offer",
                    List.of(
                            "Why should we select you for this position?",
                            "What will you achieve in your first 3 to 6 months?",
                            "What was your biggest achievement and your biggest failure?",
                            "How will you take responsibility and take decisions without being told?",
                            "How long do you plan to stay with the company?",
                            "How would you handle a decision you disagree with?",
                            "Salary expectation: what is the minimum you will accept, and are you open to growth based on performance?",
                            "Any questions you have for us?")));

    private static final Pattern ROUND = Pattern.compile("(?<![A-Za-z])(HR|AO|MD)(?![A-Za-z])", Pattern.CASE_INSENSITIVE);

    private InterviewQuestionGuide() {}

    /** The guide for a round name such as "HR", "AO round" or "MD - final"; empty for anything else. */
    public static Optional<Guide> forRound(String roundName) {
        if (roundName == null) return Optional.empty();
        Matcher m = ROUND.matcher(roundName);
        if (!m.find()) return Optional.empty();
        String key = m.group(1).toUpperCase();
        return GUIDES.stream().filter(g -> g.key().equals(key)).findFirst();
    }
}
