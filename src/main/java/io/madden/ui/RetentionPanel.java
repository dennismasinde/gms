package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import io.madden.domain.Member;
import io.madden.retention.*;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

class RetentionPanel extends VerticalLayout {
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("d MMM HH:mm").withZone(ZoneId.of("Africa/Nairobi"));
    private final RetentionService retention;
    private final String sender;

    RetentionPanel(RetentionService retention, String sender) {
        this.retention = retention; this.sender = sender;
        setPadding(false);
        refresh();
    }

    private void refresh() {
        removeAll();
        add(new H3("Churn radar"));
        var atRisk = retention.atRisk();
        if (atRisk.isEmpty()) add(new Paragraph("No paid-up member has been away for 10 days."));
        for (var risk : atRisk) {
            var m = risk.member();
            var first = m.getFullName().split(" ")[0];
            var row = new HorizontalLayout(new Span(m.getFullName() + " · " + risk.daysAway() + " days away"),
                    whatsApp("Check-in nudge", m, "Hi " + first + ", we have missed you at the gym. See you this week?"),
                    whatsApp("Offer PT assessment", m, "Hi " + first + ", come in for a free personal training assessment."));
            row.setAlignItems(Alignment.CENTER);
            row.getStyle().set("flex-wrap", "wrap");
            add(row);
        }
        add(new H3("Outreach log"));
        for (var o : retention.recent()) {
            var status = new Select<Outreach.Status>();
            status.setItems(Outreach.Status.values());
            status.setValue(o.getStatus());
            status.addValueChangeListener(e -> retention.update(o, e.getValue()));
            var row = new HorizontalLayout(new Span(o.getMember().getFullName() + " · "
                    + TIME.format(o.getSentAt()) + " · " + o.getSender()), status);
            row.setAlignItems(Alignment.CENTER);
            add(row);
        }
    }

    /** Opens WhatsApp with the message ready. Staff still press send there. */
    private Anchor whatsApp(String label, Member m, String message) {
        var number = m.getPhone().replaceAll("\\D", "").replaceFirst("^0", "254");
        var link = new Anchor("https://wa.me/" + number + "?text="
                + URLEncoder.encode(message, StandardCharsets.UTF_8).replace("+", "%20"), "");
        link.setTarget("_blank");
        link.add(new Button(label, e -> { retention.record(m, sender); refresh(); }));
        return link;
    }
}
