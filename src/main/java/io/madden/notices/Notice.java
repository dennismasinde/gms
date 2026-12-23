package io.madden.notices;

import jakarta.persistence.*;
import java.time.Instant;

/** An in-app message for one person, such as a trainer being told about a new booking. */
@Entity
public class Notice {
    @Id @GeneratedValue private Long id;
    @Column(nullable = false) private String recipient;
    @Column(length = 400) private String message;
    private Instant createdAt = Instant.now();
    private Instant readAt;

    protected Notice() {}
    Notice(String recipient, String message) { this.recipient = recipient; this.message = message; }
    public Long getId() { return id; }
    String getRecipient() { return recipient; }
    public String getMessage() { return message; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isRead() { return readAt != null; }
    void markRead() { if (readAt == null) readAt = Instant.now(); }
}
