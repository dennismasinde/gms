package io.madden.ui;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.security.*;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;

@Route("my-pass")
@Allowed({Role.MEMBER})
public class MemberPassView extends VerticalLayout {
    private final VerticalLayout pass = new VerticalLayout();
    private final ProgressRecordRepository progress;

    public MemberPassView(MemberRepository members, ProgressRecordRepository progress,
            CurrentRole current) {
        this.progress = progress;
        if (!current.isDemo()) {
            add(pass);
            members.findByEmailIgnoreCase(current.email()).ifPresentOrElse(this::show,
                    () -> pass.add(new Paragraph("No membership is linked to this email. Ask at the front desk.")));
            return;
        }
        // Demo only: Google sign-in will pick the member from the verified email
        var member = new Select<Member>();
        member.setLabel("Demo member");
        member.setItems(members.findAll());
        member.setItemLabelGenerator(Member::getFullName);
        member.addValueChangeListener(e -> show(e.getValue()));
        add(member, pass);
    }

    private void show(Member m) {
        pass.removeAll();
        var qr = new Image("data:image/png;base64," + qr(m.getQrToken()), "Entry QR code");
        qr.setWidth("240px");
        pass.add(qr, new H3("My progress"));
        var records = progress.findByMemberOrderByRecordedAt(m);
        if (records.isEmpty()) {
            pass.add(new Paragraph("No assessments yet."));
            return;
        }
        var first = records.get(0).values();
        var date = DateTimeFormatter.ofPattern("d MMM yyyy HH:mm").withZone(ZoneId.of("Africa/Nairobi"));
        for (var record : records.reversed()) {
            pass.add(new H4(date.format(record.getRecordedAt())));
            var values = record.values();
            for (int i = 0; i < values.length; i++) {
                if (values[i] == null) continue;
                var change = first[i] == null ? "" : String.format(" (%+.1f since first)", values[i] - first[i]);
                pass.add(new Span(OperationsView.METRICS[i] + ": " + values[i] + change));
            }
        }
    }

    private static String qr(String token) {
        try (var out = new ByteArrayOutputStream()) {
            MatrixToImageWriter.writeToStream(
                    new QRCodeWriter().encode(token, BarcodeFormat.QR_CODE, 320, 320), "PNG", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (com.google.zxing.WriterException | java.io.IOException e) {
            throw new IllegalStateException("Could not draw the QR code", e);
        }
    }
}
