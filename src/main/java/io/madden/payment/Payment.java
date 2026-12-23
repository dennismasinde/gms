package io.madden.payment;

import io.madden.domain.*;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
public class Payment {
    public enum Status { PENDING, COMPLETED, FAILED, REVIEW }
    @Id @GeneratedValue private Long id;
    @Column(unique = true, nullable = false) private String txRef;
    private String orderTrackingId;
    private String confirmationCode;
    @ManyToOne private Member member;
    @ManyToOne private MembershipPlan plan;
    private int amountKes;
    @Enumerated(EnumType.STRING) @JdbcTypeCode(SqlTypes.VARCHAR) private Status status = Status.PENDING;
    private Instant createdAt = Instant.now();

    protected Payment() {}
    Payment(String txRef, Member member, MembershipPlan plan) {
        this.txRef = txRef; this.member = member; this.plan = plan; this.amountKes = plan.getPriceKes();
    }
    @ManyToOne private io.madden.pos.PosSale sale;
    Payment(String txRef, io.madden.pos.PosSale sale) {
        this.txRef = txRef; this.sale = sale; this.amountKes = sale.getTotalKes();
    }
    public io.madden.pos.PosSale getSale() { return sale; }
    private String channel;
    private Instant paidAt;
    @ManyToOne private io.madden.schedule.Booking booking;
    Payment(String txRef, io.madden.schedule.Booking booking) {
        this.txRef = txRef; this.booking = booking; this.member = booking.getMember();
        this.amountKes = booking.getSession().getPriceKes();
    }
    /** A finished payment, used to load sample history. */
    public static Payment completed(Member member, MembershipPlan plan, String channel, Instant paidAt) {
        var p = new Payment("SEED-" + java.util.UUID.randomUUID().toString().substring(0, 12), member, plan);
        p.channel = channel;
        p.status = Status.COMPLETED;
        p.paidAt = paidAt;
        p.confirmationCode = "SEED";
        return p;
    }
    public io.madden.schedule.Booking getBooking() { return booking; }
    private String recordedBy;
    private String note;
    void setRecordedBy(String by, String note) { recordedBy = by; this.note = note; }
    public String getRecordedBy() { return recordedBy; }
    public String getNote() { return note; }
    void setChannel(String channel) { this.channel = channel; }
    public String getChannel() { return channel == null || channel.isBlank() ? "Other" : channel; }
    public Instant getPaidAt() { return paidAt; }
    public String getTxRef() { return txRef; }
    public String getOrderTrackingId() { return orderTrackingId; }
    public Member getMember() { return member; }
    public MembershipPlan getPlan() { return plan; }
    public int getAmountKes() { return amountKes; }
    public Status getStatus() { return status; }
    void setOrderTrackingId(String id) { orderTrackingId = id; }
    void finish(Status status, String code) { this.status = status; this.confirmationCode = code;
        if (status == Status.COMPLETED) paidAt = Instant.now();
    }
}
