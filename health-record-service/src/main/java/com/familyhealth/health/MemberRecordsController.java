package com.familyhealth.health;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Removes every record of a member; called by web-app when a family member is deleted. */
@RestController
public class MemberRecordsController {

    private final MedicationRepository medications;
    private final VitalSignRepository vitals;
    private final AppointmentRepository appointments;
    private final VaccinationRepository vaccinations;
    private final MemberAccess access;

    public MemberRecordsController(MedicationRepository medications, VitalSignRepository vitals,
                                   AppointmentRepository appointments, VaccinationRepository vaccinations,
                                   MemberAccess access) {
        this.access = access;
        this.medications = medications;
        this.vitals = vitals;
        this.appointments = appointments;
        this.vaccinations = vaccinations;
    }

    @DeleteMapping("/api/records/member/{memberId}")
    @Transactional
    public ResponseEntity<Void> deleteAll(@PathVariable Long memberId) {
        access.check(memberId);
        medications.deleteByMemberId(memberId);
        vitals.deleteByMemberId(memberId);
        appointments.deleteByMemberId(memberId);
        vaccinations.deleteByMemberId(memberId);
        return ResponseEntity.noContent().build();
    }
}
