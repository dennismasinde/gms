package io.madden.payment;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pesapal")
class PesapalController {
    private final PaymentService payments;

    PesapalController(PaymentService payments) { this.payments = payments; }

    @GetMapping("/ipn")
    ResponseEntity<?> ipn(@RequestParam("OrderTrackingId") String id,
            @RequestParam("OrderMerchantReference") String reference) {
        int status = 200;
        try { payments.refresh(id); } catch (PesapalException e) { status = 500; }
        return ResponseEntity.status(status).body(Map.of("orderNotificationType", "IPNCHANGE",
                "orderTrackingId", id, "orderMerchantReference", reference, "status", status));
    }

    /** Loads inside the checkout frame, so it only needs to show a message. */
    @GetMapping("/callback")
    String callback(@RequestParam("OrderTrackingId") String id) {
        try { payments.refresh(id); } catch (PesapalException e) { return "Payment received. Press Verify payment to confirm."; }
        return "Done. You can return to the check-in screen.";
    }
}
