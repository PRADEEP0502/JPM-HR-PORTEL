package com.jpm.hrms.candidate;

import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Which of the candidate's details are still empty. "Details complete" needs all of them: personal details, the full
 * address, education, the job details, both references and the resume. Previous company and designation are only
 * asked when the candidate has experience, so a fresher can still be complete. It only says the fields are filled;
 * whether they are true is HR's separate Verification status, which this never changes.
 */
public final class ProfileCompleteness {
    private ProfileCompleteness() {
    }

    public static List<String> missing(Candidate c, boolean hasDepartment, boolean hasResume) {
        List<String> missing = new ArrayList<>();
        need(missing, c.getFullName(), "Name");
        need(missing, c.getMobile(), "Mobile");
        need(missing, c.getEmail(), "Email");
        if (c.getDateOfBirth() == null) missing.add("Date of birth");
        need(missing, c.getAddress(), "Address");
        need(missing, c.getCity(), "City");
        need(missing, c.getDistrict(), "District");
        need(missing, c.getState(), "State");
        need(missing, c.getPincode(), "Pincode");
        if (!hasDepartment) missing.add("Department");
        need(missing, c.getPosition(), "Post");
        need(missing, c.getQualification(), "Qualification");
        need(missing, c.getInstitution(), "Institution");
        if (c.getPassingYear() == null) missing.add("Passing year");
        need(missing, c.getSkills(), "Skills");
        need(missing, c.getExpectedSalary(), "Expected salary");
        need(missing, c.getTravelMode(), "Travel mode");
        if (c.getExperienceYears() != null && c.getExperienceYears().compareTo(BigDecimal.ZERO) > 0) {
            need(missing, c.getPreviousCompany(), "Previous company");
            need(missing, c.getPreviousDesignation(), "Previous designation");
        }
        need(missing, c.getReferenceName(), "Reference name");
        need(missing, c.getReferenceRelation(), "Reference relation");
        need(missing, c.getReferenceContact(), "Reference contact");
        need(missing, c.getFamilyRefName(), "Family reference name");
        need(missing, c.getFamilyRefRelation(), "Family reference relation");
        need(missing, c.getFamilyRefContact(), "Family reference contact");
        if (!hasResume) missing.add("Resume");
        return missing;
    }

    private static void need(List<String> missing, String value, String label) {
        if (!StringUtils.hasText(value)) missing.add(label);
    }
}
