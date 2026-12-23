package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.tabs.Tab;
import com.vaadin.flow.component.tabs.Tabs;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.server.streams.DownloadHandler;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.pos.InventoryService;
import io.madden.security.*;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;

@Route("products")
@Allowed({Role.OWNER, Role.MANAGER})
public class ProductsView extends VerticalLayout {
    private final ProductRepository products;
    private final CategoryRepository categories;
    private final InventoryService inventory;
    private final CurrentRole current;
    private final Grid<Product> grid = new Grid<>();
    private final Map<String, String> categoryNames = new HashMap<>();
    private final TextField search = new TextField();
    private final Select<String> categoryFilter = new Select<>();
    private final Select<String> stockFilter = new Select<>();
    private final Div kpis = new Div();
    private final Tabs status = new Tabs(new Tab("All"), new Tab("Published"), new Tab("Drafts"));

    public ProductsView(ProductRepository products, CategoryRepository categories, InventoryService inventory,
            CurrentRole current) {
        this.products = products; this.categories = categories; this.inventory = inventory; this.current = current;
        search.setPlaceholder("Search products, brands, SKUs or categories");
        search.setWidth("22rem");
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.addValueChangeListener(e -> refresh());
        categoryFilter.setItemLabelGenerator(code -> code.isEmpty() ? "All categories" : categoryNames.getOrDefault(code, code));
        // Set up once, before the listener is attached. Resetting it inside refresh() caused an endless loop.
        var cats = categories.findAllByOrderBySortOrder();
        cats.forEach(c -> categoryNames.put(c.getCode(), c.getName()));
        var items = new java.util.ArrayList<String>();
        items.add("");
        cats.forEach(c -> items.add(c.getCode()));
        categoryFilter.setItems(items);
        categoryFilter.setValue("");
        stockFilter.setItems("Any stock level", "In stock", "Low stock", "Out of stock");
        stockFilter.setValue("Any stock level");
        stockFilter.addValueChangeListener(e -> refresh());
        categoryFilter.addValueChangeListener(e -> refresh());
        status.addSelectedChangeListener(e -> refresh());

        var export = new Anchor(DownloadHandler.fromInputStream(event ->
                new com.vaadin.flow.server.streams.DownloadResponse(new java.io.ByteArrayInputStream(csv()), "products.csv",
                        "text/csv", -1)), "");
        export.add(new Button("Export CSV", VaadinIcon.DOWNLOAD.create()));
        export.getElement().setAttribute("download", true);
        var add = new Button("Add product", VaadinIcon.PLUS.create(), e -> openForm(null));
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        var filters = new Div(search, categoryFilter, stockFilter);
        filters.addClassName("gms-inline");
        var toolbar = new Div(status, filters);
        toolbar.addClassName("gms-toolbar");

        grid.addComponentColumn(p -> { var d = new Div(p.getName()); d.addClassName("gms-person__name"); return d; }).setHeader("Product").setFlexGrow(2);
        grid.addColumn(p -> p.getBrand().isBlank() ? "—" : p.getBrand()).setHeader("Brand");
        grid.addComponentColumn(p -> {
            var chip = new Span(categoryNames.getOrDefault(p.getCategory(), p.getCategory()));
            chip.addClassName("gms-chip");
            return chip;
        }).setHeader("Category");
        grid.addComponentColumn(p -> { var m = Ui.mono(String.format("KES %,d", p.getPriceKes())); m.addClassName("gms-gold"); return m; }).setHeader("Price");
        grid.addComponentColumn(p -> {
            if (!p.isStocked()) return new Span("Not counted");
            var kind = p.getStockQty() == 0 ? "bad" : p.isLowStock() ? "warn" : "ok";
            var label = p.getStockQty() == 0 ? "Out of stock" : p.isLowStock() ? "Low stock" : "In stock";
            var row = new Div(new Span(String.valueOf(p.getStockQty())), Ui.badge(label, kind));
            row.addClassName("gms-inline");
            return row;
        }).setHeader("Stock");
        grid.addComponentColumn(p -> p.isActive() ? Ui.badge("Published", "ok") : Ui.badge("Draft", "warn")).setHeader("Status");
        grid.addComponentColumn(p -> {
            var edit = new Button("Edit", e -> openForm(p));
            var toggle = new Button(p.isActive() ? "Unpublish" : "Publish", e -> {
                p.setActive(!p.isActive());
                products.save(p);
                refresh();
            });
            edit.addThemeVariants(ButtonVariant.LUMO_SMALL);
            toggle.addThemeVariants(ButtonVariant.LUMO_SMALL);
            var row = new Div(edit, toggle);
            row.addClassName("gms-actions");
            return row;
        }).setHeader("Actions").setAutoWidth(true).setFlexGrow(0);
        grid.setAllRowsVisible(true);
        kpis.getStyle().set("width", "100%");
        add(Ui.pageHeader("Products Catalogue", "Manage pricing, brands, categories, and publishing status for Point of Sale items.", export, add),
                kpis, Ui.card(null, toolbar, grid));
        refresh();
    }

    private void refresh() {
        categoryNames.clear();
        var cats = categories.findAllByOrderBySortOrder();
        cats.forEach(c -> categoryNames.put(c.getCode(), c.getName()));
        var all = products.findAll();
        long lowOut = all.stream().filter(p -> p.isActive() && p.isStocked() && p.isLowStock()).count();
        kpis.removeAll();
        kpis.add(Ui.grid(Ui.kpi("Total Products", String.valueOf(all.size())),
                Ui.kpi("Published", String.valueOf(all.stream().filter(Product::isActive).count()), null, "ok"),
                Ui.kpi("Drafts", String.valueOf(all.stream().filter(p -> !p.isActive()).count())),
                Ui.kpi("Low / Out of Stock", String.valueOf(lowOut), null, "warn")));
        status.getTabAt(0).setLabel("All " + all.size());
        status.getTabAt(1).setLabel("Published " + all.stream().filter(Product::isActive).count());
        status.getTabAt(2).setLabel("Drafts " + all.stream().filter(p -> !p.isActive()).count());
        grid.setItems(all.stream().filter(this::matches).sorted(Comparator.comparing(Product::getName)).toList());
    }

    private boolean matches(Product p) {
        var text = search.getValue().trim().toLowerCase();
        var haystack = (p.getName() + " " + p.getBrand() + " " + p.getSku() + " "
                + categoryNames.getOrDefault(p.getCategory(), p.getCategory())).toLowerCase();
        if (!text.isEmpty() && !haystack.contains(text)) return false;
        if (!categoryFilter.isEmpty() && !categoryFilter.getValue().isEmpty() && !categoryFilter.getValue().equals(p.getCategory())) return false;
        int tab = Math.max(0, status.getSelectedIndex());
        if (tab == 1 && !p.isActive()) return false;
        if (tab == 2 && p.isActive()) return false;
        var level = stockFilter.getValue();
        boolean out = p.isStocked() && p.getStockQty() == 0, low = p.isStocked() && p.getStockQty() > 0 && p.isLowStock();
        return switch (level == null ? "Any stock level" : level) {
            case "In stock" -> !out;
            case "Low stock" -> low;
            case "Out of stock" -> out;
            default -> true;
        };
    }

    private byte[] csv() {
        var sb = new StringBuilder("Product,SKU,Brand,Category,Price KES,Stock,Status\n");
        for (var p : products.findAll().stream().sorted(Comparator.comparing(Product::getName)).toList())
            sb.append(cell(p.getName())).append(',').append(cell(p.getSku())).append(',').append(cell(p.getBrand())).append(',')
                    .append(cell(categoryNames.getOrDefault(p.getCategory(), p.getCategory()))).append(',').append(p.getPriceKes()).append(',')
                    .append(p.isStocked() ? String.valueOf(p.getStockQty()) : "").append(',')
                    .append(p.isActive() ? "Published" : "Draft").append('\n');
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Quotes a cell, and defuses a leading = + - @ so a spreadsheet will not run it as a formula. */
    private static String cell(String s) {
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) s = "'" + s;
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private void openForm(Product p) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(p == null ? "Add product" : "Edit · " + p.getName());
        var name = new TextField("Product name");
        var sku = new TextField("SKU or barcode (optional)");
        var brand = new TextField("Brand (optional)");
        var category = new Select<Category>();
        category.setLabel("Category");
        var options = new java.util.ArrayList<>(categories.findByActiveTrueOrderBySortOrder());
        categories.findAllByOrderBySortOrder().stream().filter(c -> p != null && c.getCode().equals(p.getCategory()) && !options.contains(c))
                .forEach(options::add);
        category.setItems(options);
        category.setItemLabelGenerator(Category::getName);
        var price = new IntegerField("Price (KES)");
        var track = new Checkbox("Count stock for this product", true);
        var level = new IntegerField("Low-stock alert level");
        level.setValue(5);
        var opening = new IntegerField("Opening stock");
        opening.setValue(0);
        var published = new Checkbox("Published (shown on the shop counter)", true);
        if (p != null) {
            name.setValue(p.getName());
            sku.setValue(p.getSku());
            brand.setValue(p.getBrand());
            options.stream().filter(c -> c.getCode().equals(p.getCategory())).findFirst().ifPresent(category::setValue);
            price.setValue(p.getPriceKes());
            track.setValue(p.isTrackStock());
            level.setValue(p.getLowStockThreshold());
            published.setValue(p.isActive());
        }
        var save = new Button("Save", e -> {
            if (name.getValue().isBlank() || category.isEmpty() || price.isEmpty() || price.getValue() < 1 || level.isEmpty() || level.getValue() < 0) {
                Notification.show("Enter a name, a category, a price and an alert level.");
                return;
            }
            var code = sku.getValue().trim();
            if (!code.isEmpty() && products.findBySkuIgnoreCase(code).filter(o -> p == null || !o.getId().equals(p.getId())).isPresent()) {
                Notification.show("Another product already uses that SKU.");
                return;
            }
            var product = p != null ? p : new Product(name.getValue().trim(), category.getValue().getCode(), price.getValue(), 0);
            product.setName(name.getValue().trim());
            product.setCategory(category.getValue().getCode());
            product.setPriceKes(price.getValue());
            product.setSku(code);
            product.setBrand(brand.getValue().trim());
            product.setTrackStock(track.getValue());
            product.setLowStockThreshold(level.getValue());
            product.setActive(published.getValue());
            product = products.save(product);
            if (p == null && product.isStocked() && !opening.isEmpty() && opening.getValue() > 0)
                inventory.adjust(product.getId(), opening.getValue(), "OPENING", "Opening stock", current.email());
            dialog.close();
            Notification.show("Product saved");
            refresh();
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(name, sku, brand, category, price, track, level);
        if (p == null) dialog.add(opening);
        dialog.add(published);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }
}
