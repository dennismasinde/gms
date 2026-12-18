package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.TextField;
import io.madden.domain.*;
import io.madden.payment.*;
import io.madden.pos.PosService;
import io.madden.security.CurrentRole;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;

/** The shop counter, used on its own page and beside the check-in terminal. */
class PosPanel extends Div {
    private static final String[][] TABS = {{"All", ""}, {"Drinks", "DRINK"}, {"Supplements", "SUPPLEMENT"},
            {"Merch", "MERCH"}, {"Day pass", "DAY_PASS"}};
    private final ProductRepository products;
    private final PosService pos;
    private final PaymentService payments;
    private final CurrentRole current;
    private final Map<Long, Integer> cart = new LinkedHashMap<>();
    private final Tabs tabs = new Tabs();
    private final Div catalog = Ui.grid();
    private final Div basket = new Div();
    private final TextField phone = new TextField("Customer phone (for M-Pesa or card)");
    private final Button online = new Button("M-Pesa / Card (Pesapal)");
    private final Button cashButton = new Button("Cash");
    private boolean cash;

    PosPanel(ProductRepository products, PosService pos, PaymentService payments, CurrentRole current) {
        this.products = products; this.pos = pos; this.payments = payments; this.current = current;
        for (var t : TABS) tabs.add(new Tab(t[0]));
        tabs.setSelectedIndex(0);
        tabs.addSelectedChangeListener(e -> refresh());
        catalog.getStyle().set("grid-template-columns", "repeat(auto-fill, minmax(9.5rem, 1fr))");
        online.addClickListener(e -> choose(false));
        cashButton.addClickListener(e -> choose(true));
        var confirm = new Button("Confirm payment", e -> checkout());
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        confirm.setWidthFull();
        phone.setWidthFull();
        add(Ui.card("Point of sale", tabs, catalog, basket, new Span("Payment options"),
                new Div(online, cashButton), phone, confirm));
        choose(false);
        refresh();
    }

    private void choose(boolean cash) {
        this.cash = cash;
        online.removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
        cashButton.removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
        (cash ? cashButton : online).addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        phone.setVisible(!cash);
    }

    private void refresh() {
        catalog.removeAll();
        basket.removeAll();
        var wanted = TABS[Math.max(0, tabs.getSelectedIndex())][1];
        int total = 0;
        var all = products.findAll().stream().filter(Product::isActive)
                .sorted(Comparator.comparing(Product::getCategory).thenComparing(Product::getName)).toList();
        for (var p : all) {
            int inCart = cart.getOrDefault(p.getId(), 0);
            if (wanted.isEmpty() || wanted.equals(p.getCategory())) {
                var name = new Div(p.getName());
                name.addClassName("gms-product__name");
                var add = new Button("Add", e -> { cart.merge(p.getId(), 1, Integer::sum); refresh(); });
                add.setEnabled(!p.isStocked() || p.getStockQty() > inCart);
                var info = p.isStocked() ? (p.isLowStock() ? Ui.badge("LOW STOCK", "bad")
                        : new Span(p.getStockQty() + " left")) : new Span("No stock count");
                var foot = new Div(info, add);
                foot.addClassName("gms-product__foot");
                var card = new Div(name, new Div("KES " + p.getPriceKes()), foot);
                card.addClassName("gms-product");
                catalog.add(card);
            }
            if (inCart > 0) {
                total += inCart * p.getPriceKes();
                var remove = new Button("−", e -> {
                    cart.computeIfPresent(p.getId(), (id, q) -> q > 1 ? q - 1 : null);
                    refresh();
                });
                remove.addThemeVariants(ButtonVariant.LUMO_TERTIARY_INLINE);
                var line = new Div(new Span(inCart + "× " + p.getName()),
                        new Span("KES " + inCart * p.getPriceKes()), remove);
                line.addClassName("gms-line");
                basket.add(line);
            }
        }
        var sum = new Div(new Span("Total"), new Span(String.format("KES %,d", total)));
        sum.addClassName("gms-total");
        basket.add(sum);
    }

    private void checkout() {
        try {
            if (!cash && phone.isEmpty()) throw new IllegalStateException("Enter the customer’s phone number.");
            // Cashier is the signed-in staff member's email
            var sale = pos.create(cart, cash, current.email());
            if (cash) {
                done();
                Notification.show("Cash sale recorded");
            } else {
                PaymentDialog.open(payments, payments.startSale(sale, phone.getValue()), sale.getTotalKes(), this::done);
            }
        } catch (IllegalStateException | PesapalException e) {
            Notification.show(e.getMessage());
        }
    }

    private void done() {
        cart.clear();
        phone.clear();
        refresh();
    }
}
