package com.familyhealth.member;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Seeds a demo family for the demo account (id 1, created by user-service) on first start (disable with app.seed-sample-data=false). */
@Component
@ConditionalOnProperty(name = "app.seed-sample-data", havingValue = "true", matchIfMissing = true)
public class SampleDataLoader implements CommandLineRunner {

    private final FamilyMemberRepository repository;

    public SampleDataLoader(FamilyMemberRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) return;
        repository.save(member("Alex Nguyen", "SELF", LocalDate.of(1988, 3, 14), "MALE", "O+", "penicillin"));
        repository.save(member("Mai Nguyen", "SPOUSE", LocalDate.of(1990, 7, 2), "FEMALE", "A+", null));
        repository.save(member("Bao Nguyen", "CHILD", LocalDate.of(2018, 11, 20), "MALE", "O+", "peanuts"));
    }

    private static FamilyMember member(String name, String relationship, LocalDate dob, String gender,
                                       String bloodType, String allergies) {
        FamilyMember m = new FamilyMember();
        m.setAccountId(1L);
        m.setFullName(name);
        m.setRelationship(relationship);
        m.setDateOfBirth(dob);
        m.setGender(gender);
        m.setBloodType(bloodType);
        m.setAllergies(allergies);
        return m;
    }
}
