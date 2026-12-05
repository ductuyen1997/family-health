package com.familyhealth.health;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

interface MedicationRepository extends JpaRepository<Medication, Long> {
    List<Medication> findByMemberIdOrderByStartDateDesc(Long memberId);

    List<Medication> findByRemindersEnabledTrue();

    void deleteByMemberId(Long memberId);
}

interface VitalSignRepository extends JpaRepository<VitalSign, Long> {
    List<VitalSign> findByMemberIdOrderByMeasuredAtDesc(Long memberId, Pageable pageable);

    List<VitalSign> findByMemberIdAndTypeOrderByMeasuredAtDesc(Long memberId, MetricType type, Pageable pageable);

    List<VitalSign> findByMemberIdAndTypeAndMeasuredAtAfterOrderByMeasuredAtDesc(Long memberId, MetricType type,
                                                                                LocalDateTime after, Pageable pageable);

    Optional<VitalSign> findFirstByMemberIdAndTypeOrderByMeasuredAtDesc(Long memberId, MetricType type);

    void deleteByMemberId(Long memberId);
}

interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    List<Appointment> findByMemberIdOrderByScheduledAtDesc(Long memberId);

    List<Appointment> findByMemberIdAndScheduledAtAfterOrderByScheduledAtAsc(Long memberId, LocalDateTime after);

    List<Appointment> findByStatusAndRemindersEnabledTrueAndScheduledAtBetween(String status, LocalDateTime from,
                                                                              LocalDateTime to);

    void deleteByMemberId(Long memberId);
}

interface VaccinationRepository extends JpaRepository<Vaccination, Long> {
    List<Vaccination> findByMemberIdOrderByDueDateAsc(Long memberId);

    List<Vaccination> findByDateGivenIsNullAndRemindersEnabledTrueAndDueDateBetween(LocalDate from, LocalDate to);

    void deleteByMemberId(Long memberId);
}
