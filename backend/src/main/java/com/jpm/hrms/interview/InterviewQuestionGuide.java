package com.jpm.hrms.interview;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The question guide an interviewer gets with the interview details.
 * <ul>
 *   <li>By round: who takes the round (HR, AO or MD) and what that round should ask. The round is picked when the
 *       interview is scheduled and stored in {@link Interview#getRoundName()}.</li>
 *   <li>By post: the questions for the post the candidate applied for (their position, e.g. "Data Entry").</li>
 * </ul>
 * Every list is short and in simple English: only the questions that matter.
 */
public final class InterviewQuestionGuide {

    public record Guide(String key, String title, String focus, List<String> questions) {}

    public record PostGuide(String post, List<String> questions) {}

    public static final List<Guide> GUIDES = List.of(
            new Guide("HR", "HR round", "Background, attitude and fit with the company",
                    List.of(
                            "Tell me about yourself and your family.",
                            "Why did you leave your last job, or why are you looking for a job now?",
                            "Why do you want to work with us?",
                            "What is your expected salary? When can you join?",
                            "Can you work our shift timings and reach the company every day?",
                            "Is there any gap in your career? Why?")),
            new Guide("AO", "AO round", "Simple work knowledge and how the person handles the job",
                    List.of(
                            "What work did you do every day in your last job?",
                            "Which computer work do you know (Excel, Tally, typing, email)?",
                            "How do you keep your work correct? Tell one example.",
                            "How do you finish your work on time when there is a lot of work?",
                            "How do you keep bills, records and files safe and in order?",
                            "What will you do if you make a mistake or do not know something?")),
            new Guide("MD", "MD round", "Final decision: attitude, stability and salary",
                    List.of(
                            "Why should we select you?",
                            "How long will you stay with us?",
                            "What will you do in your first 3 months?",
                            "What is the lowest salary you will accept?",
                            "Do you have any question for us?")));

    /** One list for each post (sub-work) in the application form. Matched on the candidate's position. */
    public static final List<PostGuide> POSTS = List.of(
            new PostGuide("Machine Operator", List.of(
                    "Which machines have you run, and for how long?",
                    "What do you check on the machine before you start?",
                    "Which safety rules do you follow at work?",
                    "What will you do if the machine stops or makes a strange noise?",
                    "Can you work in shifts and do overtime when needed?")),
            new PostGuide("Helper", List.of(
                    "Have you done factory or helper work before? What work?",
                    "Can you lift and carry weight and stand for long hours?",
                    "How do you follow instructions from the supervisor?",
                    "Can you work in shifts and reach on time every day?",
                    "Which safety rules do you know?")),
            new PostGuide("Supervisor", List.of(
                    "How many people did you handle, and in which work?",
                    "How do you give work to the team and check it is done?",
                    "What do you do when a worker is absent or two workers fight?",
                    "How do you meet the daily production target?",
                    "What reports or records did you keep?")),
            new PostGuide("QC Inspector", List.of(
                    "How do you check the quality of a product?",
                    "Which defects do you know in this work?",
                    "What will you do when you find a defect?",
                    "Which measuring tools or instruments have you used?",
                    "How do you keep the inspection records?")),
            new PostGuide("Lab Assistant", List.of(
                    "Which tests or sample preparation have you done?",
                    "Which safety rules do you follow when you handle chemicals?",
                    "How do you write and keep the test records?",
                    "How do you clean and take care of the lab equipment?",
                    "What will you do if a test result looks wrong?")),
            new PostGuide("Electrician", List.of(
                    "Do you have ITI or a wiring licence? What work have you done (wiring, motor, panel)?",
                    "How do you make the work safe before you start (switch off, lock, test)?",
                    "How do you find the fault when a motor or machine stops?",
                    "Can you read a simple circuit diagram?",
                    "Can you come for an urgent breakdown at any time?")),
            new PostGuide("Accountant", List.of(
                    "Which accounting software do you know (Tally, Excel)?",
                    "What daily entries have you done (cash, bank, sales, purchase)?",
                    "How do you match the bank statement with your books?",
                    "What do you know about GST and TDS?",
                    "What work do you do at month end?")),
            new PostGuide("Data Entry", List.of(
                    "What is your typing speed? (Please give a small typing test.)",
                    "How well do you know Excel (sort, filter, simple formulas)?",
                    "How do you check that your entries have no mistakes?",
                    "Have you worked with private data? How do you keep it safe?",
                    "Can you finish a large amount of work on time?")),
            new PostGuide("Administrative Officer", List.of(
                    "Which office work have you done (records, attendance, letters, visitors)?",
                    "How well do you know Word, Excel and email?",
                    "How do you keep files and documents in order?",
                    "How do you work with other departments?",
                    "What do you do when many urgent works come together?")),
            new PostGuide("Receptionist", List.of(
                    "How do you welcome visitors and answer phone calls?",
                    "Can you speak clearly in Tamil and English?",
                    "What will you do if a visitor is angry?",
                    "How do you keep the visitor register, calls and courier?",
                    "How well do you know basic computer work?")),
            new PostGuide("HR", List.of(
                    "What HR work have you done (hiring, attendance, leave, salary records)?",
                    "How do you handle a complaint from an employee?",
                    "What do you know about PF, ESI and labour rules?",
                    "How do you keep employee records private?",
                    "How do you fix a problem between two employees?")));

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

    /** The questions for the post a candidate applied for (for example "Data Entry"); empty if it is not one of the posts. */
    public static Optional<PostGuide> forPost(String position) {
        if (position == null || position.isBlank()) return Optional.empty();
        String p = position.trim();
        return POSTS.stream().filter(g -> g.post().equalsIgnoreCase(p)).findFirst();
    }
}
