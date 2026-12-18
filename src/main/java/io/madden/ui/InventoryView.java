package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.pos.InventoryService;
import io.madden.security.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Route("inventory")
@Allowed({Role.OWNER, Role.MANAGER})
public class InventoryView extends VerticalLayout {
    private final ProductRepository products;
    private final StockMovementRepository movements;
    private final InventoryService inventory;
    private final CurrentRole current;
    private final Grid<Product> grid = new Grid<>();
    private final Div history = new Div();
    private final TextField name = new TextField("Product name");
    private final Select<String> category = new Select<>();
    private final IntegerField price = new IntegerField("Price (KES)");
    private final IntegerField threshold = new IntegerField("Low-stock level");
    private final Select<String> reason = new Select<>();
    private final IntegerField quantity = new IntegerField("Quantity");
    private final TextField note = new TextField("Note (supplier, damage, expiry)");
    private Product editing;

    public InventoryView(ProductRepository products, StockMovementRepository movements,
            InventoryService inventory, CurrentRole current) {
        this.products = products; this.movements = movements; this.inventory = inventory; this.current = current;
        grid.addColumn(Product::getName).setHeader("Product");
        grid.addColumn(Product::getCategory).setHeader("Category");
        grid.addColumn(Product::getPriceKes).setHeader("KES");
        grid.addColumn(p -> p.isStocked() ? String.valueOf(p.getStockQty()) : "Not counted").setHeader("In stock");
        grid.addComponentColumn(p -> !p.isActive() ? Ui.badge("Hidden", "warn")
                : p.isLowStock() ? Ui.badge("LOW STOCK", "bad") : Ui.badge("OK", "ok")).setHeader("Status");
        grid.asSingleSelect().addValueChangeListener(e -> load(e.getValue()));
        category.setLabel("Category");
        category.setItems("SUPPLEMENT", "DRINK", "MERCH", "DAY_PASS");
        threshold.setValue(5);
        reason.setLabel("Action");
        reason.setItems("Restock delivery", "Write-off (damaged or expired)");
        reason.setValue("Restock delivery");
        var details = new FlexLayout(name, category, price, threshold);
        details.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        details.getStyle().set("gap", "0.5rem");
        var stock = new FlexLayout(reason, quantity, note);
        stock.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        stock.getStyle().set("gap", "0.5rem");
        add(Ui.card("Products", grid),
                Ui.card("Add or edit a product", details,
                        new Div(new Button("Save product", e -> save()), new Button("New", e -> load(null)),
                                new Button("Hide or show", e -> toggle()))),
                Ui.card("Record stock for the selected product", stock, new Button("Record", e -> record())),
                Ui.card("Recent stock movements", history));
        load(null);
    }

    private void load(Product p) {
        editing = p;
        name.setValue(p == null ? "" : p.getName());
        category.setValue(p == null ? null : p.getCategory());
        price.setValue(p == null ? null : p.getPriceKes());
        threshold.setValue(p == null ? 5 : p.getLowStockThreshold());
        grid.setItems(products.findAll());
        history.removeAll();
        var time = DateTimeFormatter.ofPattern("d MMM HH:mm").withZone(ZoneId.of("Africa/Nairobi"));
        for (var m : movements.findTop10ByOrderByCreatedAtDesc()) {
            history.add(new Div(new Span(time.format(m.getCreatedAt()) + " · " + m.getProduct().getName() + " · "
                    + (m.getDelta() > 0 ? "+" : "") + m.getDelta() + " · " + m.getReason() + " · " + m.getStaff())));
        }
    }

    private void save() {
        if (name.getValue().isBlank() || category.isEmpty() || price.isEmpty() || price.getValue() < 1
                || threshold.isEmpty() || threshold.getValue() < 0) {
            Notification.show("Enter a name, a category, a price and a low-stock level.");
            return;
        }
        var p = editing != null ? editing : new Product(name.getValue().trim(), category.getValue(), price.getValue(), 0);
        p.setName(name.getValue().trim());
        p.setCategory(category.getValue());
        p.setPriceKes(price.getValue());
        p.setLowStockThreshold(threshold.getValue());
        products.save(p);
        Notification.show("Product saved. Record stock below once it is selected.");
        load(null);
    }

    private void toggle() {
        if (editing == null) return;
        editing.setActive(!editing.isActive());
        products.save(editing);
        load(null);
    }

    private void record() {
        if (editing == null || !editing.isStocked() || quantity.isEmpty() || quantity.getValue() < 1) {
            Notification.show("Select a counted product and enter a quantity.");
            return;
        }
        boolean restock = reason.getValue().startsWith("Restock");
        try {
            inventory.adjust(editing.getId(), restock ? quantity.getValue() : -quantity.getValue(),
                    restock ? "RESTOCK" : "WRITE_OFF", note.getValue().trim(), current.email());
            quantity.clear();
            note.clear();
            load(null);
            Notification.show("Stock updated");
        } catch (IllegalStateException e) {
            Notification.show(e.getMessage());
        }
    }
}
