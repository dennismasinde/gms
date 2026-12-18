package io.madden.retention;

import io.madden.domain.Member;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
public class Outreach {
    public enum Status { SENT, RETURNED, FOLLOW_UP_NEEDED }
    @Id @GeneratedValue private Long id;
    @ManyToOne(optional = false) private Member member;
    private Instant sentAt = Instant.now();
    private String sender;
    @Enumerated(EnumType.STRING) private Status status = Status.SENT;

    protected Outreach() {}
    Outreach(Member member, String sender) { this.member = member; this.sender = sender; }
    public Member getMember() { return member; }
    public Instant getSentAt() { return sentAt; }
    public String getSender() { return sender; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}
