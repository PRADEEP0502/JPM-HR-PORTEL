package com.jpm.hrms.candidate;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileCompletenessTest {

    /** A fresher with every detail filled. */
    private static Candidate full() {
        Candidate c = new Candidate();
        c.setFullName("Asha Kumar");
        c.setMobile("9876543210");
        c.setEmail("asha@example.com");
        c.setDateOfBirth(LocalDate.of(1997, 3, 12));
        c.setAddress("12 Main Street");
        c.setCity("Erode");
        c.setDistrict("Erode");
        c.setState("Tamil Nadu");
        c.setPincode("638001");
        c.setPosition("Data Entry");
        c.setQualification("B.Sc");
        c.setInstitution("Govt Arts College");
        c.setPassingYear(2019);
        c.setSkills("Typing, Excel");
        c.setExpectedSalary("15000");
        c.setTravelMode("Bus");
        c.setReferenceName("Ravi");
        c.setReferenceRelation("Friend");
        c.setReferenceContact("9876500000");
        c.setFamilyRefName("Kumar");
        c.setFamilyRefRelation("Father");
        c.setFamilyRefContact("9876511111");
        return c;
    }

    @Test
    void nothingIsMissingWhenEverythingIsFilled() {
        assertThat(ProfileCompleteness.missing(full(), true, true)).isEmpty();
    }

    @Test
    void onlyTheBasicDetailsAreNotEnough() {
        Candidate c = full();
        c.setPincode(" ");
        c.setFamilyRefContact(null);
        assertThat(ProfileCompleteness.missing(c, true, true)).containsExactly("Pincode", "Family reference contact");
    }

    @Test
    void previousJobIsAskedOnlyWhenTheCandidateHasExperience() {
        Candidate c = full();
        c.setExperienceYears(BigDecimal.ZERO);
        assertThat(ProfileCompleteness.missing(c, true, true)).isEmpty();
        c.setExperienceYears(new BigDecimal("2"));
        assertThat(ProfileCompleteness.missing(c, true, true)).containsExactly("Previous company", "Previous designation");
    }

    @Test
    void namesEveryEmptyDetail() {
        assertThat(ProfileCompleteness.missing(new Candidate(), false, false)).containsExactly(
                "Name", "Mobile", "Email", "Date of birth", "Address", "City", "District", "State", "Pincode", "Department", "Post",
                "Qualification", "Institution", "Passing year", "Skills", "Expected salary", "Travel mode",
                "Reference name", "Reference relation", "Reference contact",
                "Family reference name", "Family reference relation", "Family reference contact", "Resume");
    }
}
