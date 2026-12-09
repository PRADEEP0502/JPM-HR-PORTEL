package com.jpm.hrms.candidate;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileCompletenessTest {

    @Test
    void nothingIsMissingWhenEverythingIsFilled() {
        Candidate c = new Candidate();
        c.setFullName("Asha Kumar");
        c.setMobile("9876543210");
        c.setEmail("asha@example.com");
        c.setDateOfBirth(LocalDate.of(1997, 3, 12));
        c.setAddress("12 Main Street");
        c.setQualification("B.Sc");
        assertThat(ProfileCompleteness.missing(c, true, true)).isEmpty();
    }

    @Test
    void namesEveryEmptyDetail() {
        assertThat(ProfileCompleteness.missing(new Candidate(), false, false))
                .containsExactly("Name", "Mobile", "Email", "Date of birth", "Address", "Department", "Qualification", "Resume");
    }
}
