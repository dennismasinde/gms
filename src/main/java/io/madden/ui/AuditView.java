package io.madden.ui;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.pos.*;
import io.madden.security.*;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** Read-only. Nothing on this page can be edited or deleted. */
@Route("audit")
@Allowed({Role.OWNER})
public class AuditView extends VerticalLayout {
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("d MMM yyyy HH:mm").withZone(ZoneId.of("Africa/Nairobi"));

    public AuditView(CheckInLogRepository logs, PosSaleRepository sales, StockMovementRepository stock,
            io.madden.freeze.FreezeRequestRepository freezes,
            io.madden.payment.PaymentRepository payments) {
        var overrides = new Grid<CheckInLog>();
        overrides.addColumn(l -> time(l.getCheckInTime())).setHeader("When");
        overrides.addColumn(l -> l.getMember().getFullName()).setHeader("Member");
        overrides.addColumn(CheckInLog::getOverrideBy).setHeader("Allowed by");
        overrides.addColumn(CheckInLog::getOverrideNotes).setHeader("Reason").setFlexGrow(3);
        overrides.setItems(logs.findTop50ByOverrideByIsNotNullOrderByCheckInTimeDesc());
        overrides.setAllRowsVisible(true);

        var cash = new Grid<PosSale>();
        cash.addColumn(s -> time(s.getCreatedAt())).setHeader("When");
        cash.addColumn(s -> String.format("KES %,d", s.getTotalKes())).setHeader("Total");
        cash.addColumn(PosSale::getCashier).setHeader("Cashier");
        cash.addColumn(s -> s.getLines().stream().map(l -> l.qty() + "× " + l.name())
                .collect(java.util.stream.Collectors.joining(", "))).setHeader("Items").setFlexGrow(3);
        cash.setItems(sales.findTop50ByMethodOrderByCreatedAtDesc("CASH"));
        cash.setAllRowsVisible(true);

        var movements = new Grid<StockMovement>();
        movements.addColumn(m -> time(m.getCreatedAt())).setHeader("When");
        movements.addColumn(m -> m.getProduct().getName()).setHeader("Product");
        movements.addColumn(m -> (m.getDelta() > 0 ? "+" : "") + m.getDelta()).setHeader("Change");
        movements.addColumn(StockMovement::getReason).setHeader("Type");
        movements.addColumn(StockMovement::getStaff).setHeader("By");
        movements.addColumn(StockMovement::getNote).setHeader("Note").setFlexGrow(2);
        movements.setItems(stock.findTop50ByOrderByCreatedAtDesc());
        movements.setAllRowsVisible(true);

        var freezeGrid = new Grid<io.madden.freeze.FreezeRequest>();
        freezeGrid.addColumn(r -> time(r.getRequestedAt())).setHeader("Requested");
        freezeGrid.addColumn(r -> r.getMember().getFullName()).setHeader("Member");
        freezeGrid.addColumn(r -> r.getDays() + " days from " + r.getStartDate()).setHeader("Freeze");
        freezeGrid.addColumn(r -> r.getStatus().name()).setHeader("Status");
        freezeGrid.addColumn(r -> r.getDecidedBy() == null ? "" : r.getDecidedBy()).setHeader("Decided by");
        freezeGrid.addColumn(r -> r.getReason()).setHeader("Reason").setFlexGrow(2);
        freezeGrid.setItems(freezes.findTop50ByOrderByRequestedAtDesc());
        freezeGrid.setAllRowsVisible(true);
        var cashPaid = new Grid<io.madden.payment.Payment>();
        cashPaid.addColumn(p -> time(p.getPaidAt())).setHeader("When");
        cashPaid.addColumn(p -> p.getMember().getFullName()).setHeader("Member");
        cashPaid.addColumn(p -> p.getPlan() == null ? "" : p.getPlan().getName()).setHeader("Plan");
        cashPaid.addColumn(p -> String.format("KES %,d", p.getAmountKes())).setHeader("Amount");
        cashPaid.addColumn(p -> p.getRecordedBy()).setHeader("Recorded by");
        cashPaid.addColumn(p -> p.getNote()).setHeader("Receipt").setFlexGrow(2);
        cashPaid.setItems(payments.findTop50ByChannelAndMemberIsNotNullOrderByPaidAtDesc("Cash"));
        cashPaid.setAllRowsVisible(true);
        add(Ui.card("Cash membership payments", cashPaid), Ui.card("Membership freezes", freezeGrid), Ui.card("Manager overrides", overrides), Ui.card("Cash sales", cash),
                Ui.card("Stock restocks and write-offs", movements));
    }

    private static String time(Instant t) { return TIME.format(t); }
}
