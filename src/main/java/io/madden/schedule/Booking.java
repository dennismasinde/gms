package io.madden.schedule;

import io.madden.domain.Member;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class Booking {
    public enum Status { BOOKED, CANCELLED }
    @Id @GeneratedValue private Long id;
    @ManyToOne(optional = false) private TrainingSession session;
    @ManyToOne(optional = false) private Member member;
    @Enumerated(EnumType.STRING) private Status status = Status.BOOKED;
    private Instant createdAt = Instant.now();

    protected Booking() {}
    Booking(TrainingSession session, Member member) { this.session = session; this.member = member; }
    public Long getId() { return id; }
    public TrainingSession getSession() { return session; }
    public Member getMember() { return member; }
    public Status getStatus() { return status; }
    void cancel() { status = Status.CANCELLED; }
}
