package com.familyhealth.member;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "family_members", indexes = @Index(columnList = "accountId"))
@Getter
@Setter
@NoArgsConstructor
public class FamilyMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Owning user account (user-service id). Every query is scoped by this. */
    @NotNull
    private Long accountId;

    @NotBlank
    private String fullName;

    /** e.g. SELF, SPOUSE, CHILD, PARENT */
    @NotBlank
    private String relationship;

    @NotNull
    @PastOrPresent
    private LocalDate dateOfBirth;

    private String gender;
    private String bloodType;

    /** Comma-separated list, e.g. "penicillin, peanuts" */
    private String allergies;

    @Column(length = 2000)
    private String notes;
}
