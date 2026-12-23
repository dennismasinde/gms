package io.madden.ui;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.pos.InventoryService;
import io.madden.security.*;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Route("inventory")
@Allowed({Role.OWNER, Role.MANAGER})
public class InventoryView extends VerticalLayout implements BeforeEnterObserver {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final StockMovementRepository movements;
    private final InventoryService inventory;
    private final CurrentRole current;
    private final Grid<Product> grid = new Grid<>();
    private final Div kpis = new Div();
    private final Div history = new Div();
    private final TextField search = new TextField();
    private final Checkbox lowOnly = new Checkbox("Low stock only");
    private final List<String> codes = new ArrayList<>();
    private final Pills pills;
    private Long pendingRestock;

    public InventoryView(ProductRepository products, CategoryRepository categories, StockMovementRepository movements,
            InventoryService inventory, CurrentRole current) {
        this.products = products; this.categories = categories; this.movements = movements;
        this.inventory = inventory; this.current = current;
        var labels = new ArrayList<String>();
        labels.add("All");
        codes.add("");
        for (var c : categories.findByActiveTrueOrderBySortOrder()) { labels.add(c.getName()); codes.add(c.getCode()); }
        pills = new Pills(labels, 0, i -> refresh());
        search.setPlaceholder("Search products…");
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.addValueChangeListener(e -> refresh());
        lowOnly.addValueChangeListener(e -> refresh());
        var add = new Button("Add Product", VaadinIcon.PLUS.create(), e -> openForm(null));
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        var left = new Div(search, lowOnly);
        left.addClassName("gms-inline");
        var toolbar = new Div(left, pills);
        toolbar.addClassName("gms-toolbar");

        grid.addComponentColumn(p -> { var d = new Div(p.getName()); d.addClassName("gms-person__name"); return d; }).setHeader("Product").setFlexGrow(2);
        grid.addComponentColumn(p -> { var c = Ui.mono(p.getCategory()); c.addClassName("gms-chip"); return c; }).setHeader("Category");
        grid.addComponentColumn(p -> { var m = Ui.mono("KES " + String.format("%,d", p.getPriceKes())); m.addClassName("gms-gold"); return m; }).setHeader("Price");
        grid.addComponentColumn(p -> {
            var s = new Span(!p.isStocked() ? "Not counted" : p.getStockQty() + (p.getStockQty() == 1 ? " unit" : " units"));
            if (p.isStocked() && p.getStockQty() == 0) s.getStyle().set("color", "var(--gms-bad)");
            return s;
        }).setHeader("In stock");
        grid.addComponentColumn(p -> !p.isActive() ? Ui.badge("Hidden", "muted") : !p.isStocked() ? Ui.badge("OK", "ok")
                : p.getStockQty() == 0 ? Ui.badge("Out of Stock", "bad") : p.isLowStock() ? Ui.badge("Low Stock", "warn") : Ui.badge("OK", "ok")).setHeader("Status");
        grid.addComponentColumn(p -> {
            var restock = new Button("Restock", e -> openRestock(p));
            restock.addThemeVariants(ButtonVariant.LUMO_PRIMARY, ButtonVariant.LUMO_SMALL);
            restock.setEnabled(p.isStocked());
            var writeOff = new Button("Write off", e -> openWriteOff(p));
            writeOff.addThemeVariants(ButtonVariant.LUMO_SMALL);
            writeOff.setEnabled(p.isStocked());
            var edit = new Button("Edit", e -> openForm(p));
            edit.addThemeVariants(ButtonVariant.LUMO_SMALL);
            var row = new Div(restock, writeOff, edit);
            row.addClassName("gms-actions");
            return row;
        }).setHeader("Actions").setAutoWidth(true).setFlexGrow(0);
        grid.setAllRowsVisible(true);
        kpis.getStyle().set("width", "100%");
        add(Ui.pageHeader("Inventory Management", "Track retail supplements, drinks, merch, and stock movements linked to Point of Sale.", add),
                kpis, Ui.card(null, toolbar, grid), Ui.card("Recent stock movements", history));
        refresh();
    }

    /** The dashboard's Restock button arrives here as ?restock=<product id>. */
    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        pendingRestock = event.getLocation().getQueryParameters().getSingleParameter("restock").map(v -> {
            try { return Long.valueOf(v); } catch (NumberFormatException e) { return null; }
        }).orElse(null);
    }

    @Override
    protected void onAttach(AttachEvent event) {
        if (pendingRestock == null) return;
        products.findById(pendingRestock).ifPresent(this::openRestock);
        pendingRestock = null;
    }

    private void refresh() {
        var all = products.findAll();
        long low = all.stream().filter(p -> p.isActive() && p.isStocked() && p.getStockQty() > 0 && p.isLowStock()).count();
        long out = all.stream().filter(p -> p.isActive() && p.isStocked() && p.getStockQty() == 0).count();
        long value = all.stream().filter(Product::isStocked).mapToLong(p -> (long) p.getStockQty() * p.getPriceKes()).sum();
        kpis.removeAll();
        kpis.add(Ui.grid(Ui.kpi("Products", String.valueOf(all.stream().filter(Product::isActive).count()), "Active SKUs in catalog"),
                Ui.kpi("Low Stock", String.valueOf(low), "At or below alert level", "warn"),
                Ui.kpi("Out of Stock", String.valueOf(out), "Needs immediate restock", "bad"),
                Ui.kpi("Stock Value", String.format("KES %,d", value), "At selling price", "gold")));
        var text = search.getValue().trim().toLowerCase();
        var code = codes.get(Math.max(0, pills.selected()));
        grid.setItems(all.stream().filter(p -> text.isEmpty() || p.getName().toLowerCase().contains(text))
                .filter(p -> code.isEmpty() || code.equals(p.getCategory()))
                .filter(p -> !lowOnly.getValue() || p.isLowStock()).toList());
        history.removeAll();
        var time = DateTimeFormatter.ofPattern("d MMM HH:mm").withZone(ZoneId.of("Africa/Nairobi"));
        for (var m : movements.findTop10ByOrderByCreatedAtDesc())
            history.add(new Div(new Span(time.format(m.getCreatedAt()) + " · " + m.getProduct().getName() + " · "
                    + (m.getDelta() > 0 ? "+" : "") + m.getDelta() + " · " + m.getReason() + " · " + m.getStaff())));
        if (history.getChildren().findAny().isEmpty()) history.add(new Span("No stock movements yet."));
    }

    private void openRestock(Product p) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Restock · " + p.getName());
        var qty = new IntegerField("Quantity received");
        qty.setMin(1);
        qty.setAutofocus(true);
        var note = new TextField("Supplier or note");
        note.setWidthFull();
        var save = new Button("Add to stock", e -> {
            if (qty.isEmpty() || qty.getValue() < 1) { Notification.show("Enter the quantity received."); return; }
            apply(dialog, p, qty.getValue(), "RESTOCK", note.getValue().trim());
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(new Div(new Span("Now in stock: " + p.getStockQty())), qty, note);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }

    private void openWriteOff(Product p) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Write off · " + p.getName());
        var qty = new IntegerField("Quantity to remove");
        qty.setMin(1);
        var why = new Select<String>();
        why.setLabel("Reason");
        why.setItems("Damaged", "Expired", "Lost or stolen", "Other");
        var note = new TextField("Note");
        note.setWidthFull();
        var save = new Button("Remove from stock", e -> {
            if (qty.isEmpty() || qty.getValue() < 1 || why.isEmpty()) { Notification.show("Enter a quantity and a reason."); return; }
            apply(dialog, p, -qty.getValue(), "WRITE_OFF", why.getValue() + (note.isEmpty() ? "" : " – " + note.getValue().trim()));
        });
        dialog.add(new Div(new Span("Now in stock: " + p.getStockQty())), qty, why, note);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }

    private void apply(Dialog dialog, Product p, int delta, String kind, String note) {
        try {
            inventory.adjust(p.getId(), delta, kind, note, current.email());
            dialog.close();
            Notification.show("Stock updated");
            refresh();
        } catch (IllegalStateException ex) {
            Notification.show(ex.getMessage());
        }
    }

    /** Add a product (p is null) or change an existing one. Full details, SKU and brand are on the Products page. */
    private void openForm(Product p) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(p == null ? "Add product" : "Edit · " + p.getName());
        var name = new TextField("Product name");
        var category = new Select<Category>();
        category.setLabel("Category");
        var options = categories.findByActiveTrueOrderBySortOrder();
        category.setItems(options);
        category.setItemLabelGenerator(Category::getName);
        var price = new IntegerField("Price (KES)");
        var level = new IntegerField("Low-stock alert level");
        level.setValue(5);
        var opening = new IntegerField("Opening stock");
        opening.setValue(0);
        var hidden = new Checkbox("Hide from the shop counter");
        if (p != null) {
            name.setValue(p.getName());
            options.stream().filter(c -> c.getCode().equals(p.getCategory())).findFirst().ifPresent(category::setValue);
            price.setValue(p.getPriceKes());
            level.setValue(p.getLowStockThreshold());
            hidden.setValue(!p.isActive());
        }
        var save = new Button("Save", e -> {
            if (name.getValue().isBlank() || category.isEmpty() || price.isEmpty() || price.getValue() < 1
                    || level.isEmpty() || level.getValue() < 0) {
                Notification.show("Enter a name, a category, a price and an alert level.");
                return;
            }
            var product = p != null ? p : new Product(name.getValue().trim(), category.getValue().getCode(), price.getValue(), 0);
            product.setName(name.getValue().trim());
            product.setCategory(category.getValue().getCode());
            product.setPriceKes(price.getValue());
            product.setLowStockThreshold(level.getValue());
            if (p != null) product.setActive(!hidden.getValue());
            product = products.save(product);
            if (p == null && product.isStocked() && !opening.isEmpty() && opening.getValue() > 0)
                inventory.adjust(product.getId(), opening.getValue(), "OPENING", "Opening stock", current.email());
            dialog.close();
            Notification.show("Product saved");
            refresh();
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(name, category, price, level);
        if (p == null) dialog.add(opening); else dialog.add(hidden);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }
}
