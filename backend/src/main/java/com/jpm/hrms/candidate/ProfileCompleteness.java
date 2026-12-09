package com.jpm.hrms.candidate;

import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Which of the basic details are still empty. It only says the fields are filled; whether they are true is HR's
 * separate Verification status, which this never changes.
 */
public final class ProfileCompleteness {
    private ProfileCompleteness() {
    }

    public static List<String> missing(Candidate c, boolean hasDepartment, boolean hasResume) {
        List<String> missing = new ArrayList<>();
        if (!StringUtils.hasText(c.getFullName())) missing.add("Name");
        if (!StringUtils.hasText(c.getMobile())) missing.add("Mobile");
        if (!StringUtils.hasText(c.getEmail())) missing.add("Email");
        if (c.getDateOfBirth() == null) missing.add("Date of birth");
        if (!StringUtils.hasText(c.getAddress())) missing.add("Address");
        if (!hasDepartment) missing.add("Department");
        if (!StringUtils.hasText(c.getQualification())) missing.add("Qualification");
        if (!hasResume) missing.add("Resume");
        return missing;
    }
}
