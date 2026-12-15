package com.jpm.hrms.communication;

import com.jpm.hrms.interview.Interview;
import com.jpm.hrms.interview.InterviewQuestionGuide;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InterviewerMessageTest {

    @Test
    void listsTheInterviewDetailsWithoutAnyCandidateContact() {
        String m = CommunicationService.interviewerMessage("Ravi", "Asha Kumar", "Clerk", "Interview", "Friday, 12 December 2026",
                "11:00 AM", 30, Interview.Mode.IN_PERSON, "Head office, Salem", "https://maps.example/x", "JPM", "HR Team");
        assertThat(m).startsWith("*Interview scheduled*\n\nHello Ravi,")
                .contains("*Candidate:* Asha Kumar", "*Position:* Clerk", "*Date:* Friday, 12 December 2026",
                        "*Time:* 11:00 AM (30 min)", "*Mode:* In person", "*Where:* Head office, Salem", "*Map:* https://maps.example/x")
                .endsWith("HR Team")
                .doesNotContain("*Round:*");
    }

    @Test
    void addsTheQuestionsForTheRound() {
        for (String round : new String[]{"HR", "AO round", "md"}) {
            String m = CommunicationService.interviewerMessage("Ravi", "Asha Kumar", "Clerk", round, "d", "t", 30, null, null, null, null, "HR Team");
            String key = round.substring(0, 2).toUpperCase();
            assertThat(m).contains("*Questions for " + key + " to ask*", "1. ").endsWith("HR Team");
        }
        assertThat(CommunicationService.interviewerMessage("Ravi", "Asha", null, "Technical", "d", "t", 0, null, null, null, null, null))
                .doesNotContain("Questions for");
    }

    @Test
    void addsTheQuestionsForThePost() {
        String m = CommunicationService.interviewerMessage("Ravi", "Asha Kumar", "Data Entry", "AO round", "d", "t", 30, null, null, null, null, "HR Team");
        assertThat(m).contains("*Questions for AO to ask*", "*Questions for the Data Entry post*", "typing speed").endsWith("HR Team");
        // no round chosen: still the post questions
        assertThat(CommunicationService.interviewerMessage("Ravi", "Asha", "electrician", null, "d", "t", 0, null, null, null, null, null))
                .contains("*Questions for the Electrician post*").doesNotContain("to ask");
        // a position that is not one of the posts adds nothing
        assertThat(CommunicationService.interviewerMessage("Ravi", "Asha", "Office", null, "d", "t", 0, null, null, null, null, null))
                .doesNotContain("Questions for");
    }

    @Test
    void everyPostHasItsOwnShortQuestionList() {
        assertThat(InterviewQuestionGuide.POSTS).extracting(InterviewQuestionGuide.PostGuide::post)
                .containsExactlyInAnyOrder("Machine Operator", "Helper", "Supervisor", "QC Inspector", "Lab Assistant", "Electrician",
                        "Accountant", "Data Entry", "Administrative Officer", "Receptionist", "HR");
        InterviewQuestionGuide.POSTS.forEach(p -> assertThat(p.questions()).hasSizeBetween(4, 6));
        InterviewQuestionGuide.GUIDES.forEach(g -> assertThat(g.questions()).hasSizeBetween(4, 6));
        // the Tamil list matches the English list one to one
        InterviewQuestionGuide.POSTS.forEach(p -> assertThat(p.questionsTa()).hasSameSizeAs(p.questions()).doesNotContain(""));
        InterviewQuestionGuide.GUIDES.forEach(g -> assertThat(g.questionsTa()).hasSameSizeAs(g.questions()).doesNotContain(""));
    }

    @Test
    void leavesOutWhatIsNotKnown() {
        String m = CommunicationService.interviewerMessage("Ravi", "Asha Kumar", null, null, "d", "t", 0, null, null, null, null, null);
        assertThat(m).doesNotContain("Position", "Mode", "Where", "Map").endsWith("*Time:* t").doesNotContain("min)");
    }
}
