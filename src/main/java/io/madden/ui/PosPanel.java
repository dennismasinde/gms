package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import io.madden.domain.*;
import io.madden.payment.*;
import io.madden.pos.PosService;
import io.madden.security.CurrentRole;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The shop counter, used on its own page and beside the check-in terminal. */
class PosPanel extends Div {
    private final ProductRepository products;
    private final PosService pos;
    private final PaymentService payments;
    private final CurrentRole current;
    private final Map<Long, Integer> cart = new LinkedHashMap<>();
    private final List<String> codes = new ArrayList<>();
    private final Set<String> activeCodes = new HashSet<>();
    private final Pills pills;
    private final TextField search = new TextField();
    private final Div catalog = new Div();
    private final Div lines = new Div();
    private final Span itemCount = new Span("0 items");
    private final Span subtotal = new Span();
    private final Span total = new Span();
    private final TextField phone = new TextField();
    private final Button online = new Button("M-Pesa / Card (Pesapal)");
    private final Button cashButton = new Button("Cash");
    private final Button confirm = new Button("Confirm Payment");
    private final Span shiftSales = new Span();
    private final Span receipts = new Span();
    private boolean cash;

    PosPanel(ProductRepository products, CategoryRepository categories, PosService pos, PaymentService payments,
            CurrentRole current) {
        this.products = products; this.pos = pos; this.payments = payments; this.current = current;
        // Tabs follow the managed categories. Archived ones disappear from the shop.
        var labels = new ArrayList<String>();
        labels.add("All");
        codes.add("");
        for (var c : categories.findByActiveTrueOrderBySortOrder()) {
            labels.add(c.getName());
            codes.add(c.getCode());
            activeCodes.add(c.getCode());
        }
        pills = new Pills(labels, 0, i -> refresh());
        search.setPlaceholder("Filter items…");
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.addValueChangeListener(e -> refresh());
        var bar = new Div(pills, search);
        bar.addClassName("gms-toolbar");
        catalog.addClassName("gms-pos-grid");
        var left = Ui.card(null, bar, catalog);

        itemCount.addClassName("gms-chip");
        var clear = new Button("Clear", e -> { cart.clear(); refresh(); });
        clear.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        var title = new Div(new Span("Current Order"), itemCount);
        title.addClassName("gms-inline");
        var head = new Div(title, clear);
        head.addClassName("gms-toolbar");

        total.addClassName("gms-total-big");
        subtotal.addClassName("gms-mono");
        var subRow = new Div(new Span("Subtotal"), subtotal);
        subRow.addClassName("gms-total-row");
        var totalRow = new Div(new Span("Total"), total);
        totalRow.addClassName("gms-total-row");
        online.addClickListener(e -> choose(false));
        cashButton.addClickListener(e -> choose(true));
        var seg = new Div(online, cashButton);
        seg.addClassName("gms-seg");
        var method = new Div("Payment Method");
        method.addClassName("gms-label");
        var phoneLabel = new Div("Customer Phone (for M-Pesa / Card)");
        phoneLabel.addClassName("gms-label");
        phone.setPlaceholder("07XX XXX XXX");
        phone.setWidthFull();
        confirm.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        confirm.setWidthFull();
        confirm.addClickListener(e -> checkout());
        var payBlock = new Div(method, seg, phoneLabel, phone, new Div(confirm));
        payBlock.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "0.25rem");
        var right = Ui.card(null, head, lines, subRow, totalRow, payBlock);

        var layout = new Div(left, right);
        layout.addClassName("gms-pos");
        addClassName("gms-pos-wrap");
        add(layout);
        choose(false);
        refresh();
        updateShift();
    }

    /** Today's takings for the signed-in cashier, for the page header. */
    Div shiftBadges() {
        var a = new Div(new Span("Shift Sales "), shiftSales);
        a.addClassName("gms-chip");
        var b = new Div(new Span("Receipts "), receipts);
        b.addClassName("gms-chip");
        var row = new Div(a, b);
        row.addClassName("gms-inline");
        return row;
    }

    private void updateShift() {
        var s = pos.shift(current.email());
        shiftSales.setText(String.format("KES %,d", s.totalKes()));
        receipts.setText(String.valueOf(s.receipts()));
    }

    private void choose(boolean cash) {
        this.cash = cash;
        online.removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
        cashButton.removeThemeVariants(ButtonVariant.LUMO_PRIMARY);
        (cash ? cashButton : online).addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        phone.setEnabled(!cash);
    }

    private void refresh() {
        catalog.removeAll();
        lines.removeAll();
        var wanted = codes.get(Math.max(0, pills.selected()));
        var text = search.getValue().trim().toLowerCase();
        var all = products.findAll().stream().filter(p -> p.isActive() && activeCodes.contains(p.getCategory()))
                .sorted(Comparator.comparing(Product::getCategory).thenComparing(Product::getName)).toList();
        long sum = 0;
        int items = 0;
        for (var p : all) {
            int inCart = cart.getOrDefault(p.getId(), 0);
            if ((wanted.isEmpty() || wanted.equals(p.getCategory())) && (text.isEmpty() || p.getName().toLowerCase().contains(text)))
                catalog.add(card(p, inCart));
            if (inCart > 0) {
                sum += (long) inCart * p.getPriceKes();
                items += inCart;
                lines.add(line(p, inCart));
            }
        }
        if (cart.isEmpty()) {
            var empty = new Div("Cart is empty. Tap any product on the left to add.");
            empty.addClassName("gms-empty");
            lines.add(empty);
        }
        itemCount.setText(items + (items == 1 ? " item" : " items"));
        subtotal.setText(String.format("KES %,d", sum));
        total.setText(String.format("KES %,d", sum));
        confirm.setEnabled(!cart.isEmpty());
    }

    private Div card(Product p, int inCart) {
        boolean out = p.isStocked() && p.getStockQty() == 0;
        boolean low = p.isStocked() && p.getStockQty() > 0 && p.isLowStock();
        var name = new Div(new Span(p.getName()));
        name.addClassNames("gms-product__name", "gms-inline");
        name.getStyle().set("justify-content", "space-between");
        if (low) name.add(Ui.badge("LOW", "warn"));
        var price = Ui.mono("KES " + String.format("%,d", p.getPriceKes()));
        price.addClassName("gms-gold");
        price.getStyle().set("font-size", "1.05rem").set("font-weight", "700");
        var stock = new Span(!p.isStocked() ? "No stock count" : out ? "Out of stock" : p.getStockQty() + " left");
        if (out) stock.getStyle().set("color", "var(--gms-bad)");
        if (low) stock.getStyle().set("color", "var(--gms-warn)");
        var add = new Button("Add", e -> { cart.merge(p.getId(), 1, Integer::sum); refresh(); });
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
        add.setEnabled(!p.isStocked() || p.getStockQty() > inCart);
        var foot = new Div(stock, add);
        foot.addClassName("gms-product__foot");
        var card = new Div(name, price, foot);
        card.addClassName("gms-product");
        if (low) card.addClassName("gms-product--low");
        if (out) card.addClassName("gms-product--out");
        return card;
    }

    private Div line(Product p, int qty) {
        var name = new Div(p.getName());
        name.addClassName("gms-person__name");
        var each = new Div("KES " + String.format("%,d", p.getPriceKes()) + " each");
        each.addClassName("gms-person__sub");
        var less = new Button("−", e -> {
            cart.computeIfPresent(p.getId(), (id, q) -> q > 1 ? q - 1 : null);
            refresh();
        });
        var more = new Button("+", e -> { cart.merge(p.getId(), 1, Integer::sum); refresh(); });
        less.addThemeVariants(ButtonVariant.LUMO_SMALL);
        more.addThemeVariants(ButtonVariant.LUMO_SMALL);
        more.setEnabled(!p.isStocked() || p.getStockQty() > qty);
        var qtyBox = new Div(less, new Span(String.valueOf(qty)), more);
        qtyBox.addClassName("gms-inline");
        var amount = Ui.mono(String.format("KES %,d", (long) qty * p.getPriceKes()));
        var row = new Div(new Div(name, each), qtyBox, amount);
        row.addClassName("gms-row");
        return row;
    }

    private void checkout() {
        try {
            String number = null;
            if (!cash) {
                number = Phones.normalise(phone.getValue());
                if (number == null) throw new IllegalStateException("Enter the customer’s Kenyan mobile number (07… or 01…).");
            }
            // Cashier is the signed-in staff member's email
            var sale = pos.create(cart, cash, current.email());
            if (cash) {
                done();
                Notification.show("Cash sale recorded");
            } else {
                PaymentDialog.open(payments, payments.startSale(sale, number), sale.getTotalKes(), this::done);
            }
        } catch (IllegalStateException | PesapalException e) {
            Notification.show(e.getMessage());
        }
    }

    private void done() {
        cart.clear();
        phone.clear();
        refresh();
        updateShift();
    }
}
