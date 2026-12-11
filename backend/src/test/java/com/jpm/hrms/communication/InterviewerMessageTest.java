package com.jpm.hrms.communication;

import com.jpm.hrms.interview.Interview;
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
            assertThat(m).contains("*" + key + " round - what to cover*", "1. ").endsWith("HR Team");
        }
        assertThat(CommunicationService.interviewerMessage("Ravi", "Asha", null, "Technical", "d", "t", 0, null, null, null, null, null))
                .doesNotContain("what to cover");
    }

    @Test
    void leavesOutWhatIsNotKnown() {
        String m = CommunicationService.interviewerMessage("Ravi", "Asha Kumar", null, null, "d", "t", 0, null, null, null, null, null);
        assertThat(m).doesNotContain("Position", "Mode", "Where", "Map").endsWith("*Time:* t").doesNotContain("min)");
    }
}
