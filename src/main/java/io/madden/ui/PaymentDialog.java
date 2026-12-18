package io.madden.ui;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.IFrame;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import io.madden.payment.*;

final class PaymentDialog {
    private PaymentDialog() {}

    static void open(PaymentService payments, PaymentService.Checkout checkout, int amount, Runnable onPaid) {
        var ref = checkout.reference();
        var dialog = new Dialog();
        dialog.setHeaderTitle("Pay KES " + amount);
        dialog.setWidth("min(95vw, 36rem)");
        if (checkout.simulated()) {
            dialog.add(new Paragraph("Simulated payment. No money moves."));
            dialog.getFooter().add(new Button("Simulate successful payment", e -> payments.simulateSuccess(ref)));
        } else {
            var frame = new IFrame(checkout.redirectUrl());
            frame.setWidth("100%");
            frame.setHeight("60vh");
            dialog.add(frame);
            dialog.getFooter().add(new Button("Verify payment", e -> {
                try { payments.verify(ref); } catch (PesapalException ex) { Notification.show(ex.getMessage()); }
            }));
        }
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        var ui = UI.getCurrent();
        ui.setPollInterval(2000);
        var poll = ui.addPollListener(e -> {
            var status = payments.status(ref);
            if (status == Payment.Status.PENDING) return;
            dialog.close();
            if (status == Payment.Status.COMPLETED) {
                Notification.show("Payment confirmed");
                onPaid.run();
            } else {
                Notification.show("Payment not completed. Status: " + status);
            }
        });
        dialog.addOpenedChangeListener(e -> {
            if (!e.isOpened()) { poll.remove(); ui.setPollInterval(-1); }
        });
        dialog.open();
    }
}
