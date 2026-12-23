package io.madden.domain;

import jakarta.persistence.*;
import java.time.*;

@Entity
public class Member {
    @Id @GeneratedValue
    private Long id;
    private String fullName;
    private String phone;
    private String email;
    @Column(unique = true, nullable = false)
    private String qrToken = java.util.UUID.randomUUID().toString();
    private LocalDate lastVisit;
    private int streakDays;

    private String emergencyContact;
    private String fitnessGoal;
    private Instant consentAt;
    /** Records that the member accepted the health declaration and gym rules. */
    public void setStreakDays(int days) { streakDays = days; }
    public void consent() { consentAt = Instant.now(); }
    public Instant getConsentAt() { return consentAt; }
    public String getEmergencyContact() { return emergencyContact; }
    public String getFitnessGoal() { return fitnessGoal; }
    public void setFullName(String v) { fullName = v; }
    public void setPhone(String v) { phone = v; }
    public void setEmail(String v) { email = v; }
    public void setEmergencyContact(String v) { emergencyContact = v; }
    public void setFitnessGoal(String v) { fitnessGoal = v; }

    protected Member() {}
    public Member(String fullName, String phone, String email, LocalDate lastVisit) {
        this.fullName = fullName; this.phone = phone; this.email = email; this.lastVisit = lastVisit;
    }
    public void visit(LocalDate today) {
        if (today.equals(lastVisit)) return;
        streakDays = today.minusDays(1).equals(lastVisit) ? streakDays + 1 : 1;
        lastVisit = today;
    }
    public String getEmail() { return email; }
    public int getStreakDays() { return streakDays; }
    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getQrToken() { return qrToken; }
    public LocalDate getLastVisit() { return lastVisit; }
}
