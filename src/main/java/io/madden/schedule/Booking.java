package io.madden.schedule;

import io.madden.domain.Member;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
public class Booking {
    public enum Status { PENDING, BOOKED, CANCELLED }
    @Id @GeneratedValue private Long id;
    @ManyToOne(optional = false) private TrainingSession session;
    @ManyToOne(optional = false) private Member member;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) private Status status = Status.BOOKED;
    private Instant createdAt = Instant.now();

    protected Booking() {}
    Booking(TrainingSession session, Member member) { this.session = session; this.member = member; }
    public Long getId() { return id; }
    public TrainingSession getSession() { return session; }
    public Member getMember() { return member; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    void hold() { status = Status.PENDING; }
    void confirm() { status = Status.BOOKED; }
    void cancel() { status = Status.CANCELLED; }
}
