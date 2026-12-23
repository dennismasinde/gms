package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.security.*;

@Route("categories")
@Allowed({Role.OWNER, Role.MANAGER})
public class CategoriesView extends VerticalLayout {
    private final CategoryRepository categories;
    private final ProductRepository products;
    private final Grid<Category> grid = new Grid<>();

    public CategoriesView(CategoryRepository categories, ProductRepository products) {
        this.categories = categories; this.products = products;
        grid.addColumn(Category::getName).setHeader("Category");
        grid.addColumn(Category::getCode).setHeader("Code");
        grid.addComponentColumn(c -> c.isActive() ? Ui.badge("Active", "ok") : Ui.badge("Archived", "warn")).setHeader("Status");
        grid.addColumn(c -> products.countByCategory(c.getCode())).setHeader("Products");
        grid.addComponentColumn(c -> {
            var up = new Button("↑", e -> move(c, -1));
            var down = new Button("↓", e -> move(c, 1));
            return new Div(up, down);
        }).setHeader("Order");
        grid.addComponentColumn(c -> {
            var archive = new Button(c.isActive() ? "Archive" : "Restore", e -> {
                c.setActive(!c.isActive());
                categories.save(c);
                refresh();
            });
            var row = new Div(new Button("Rename", e -> rename(c)), archive, new Button("Delete", e -> delete(c)));
            row.getStyle().set("display", "flex").set("gap", "0.4rem");
            return row;
        }).setHeader("Actions").setAutoWidth(true).setFlexGrow(0);
        grid.setAllRowsVisible(true);
        var add = new Button("Add category", e -> add());
        add.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        add(Ui.card(null, new Span("Categories appear as tabs on the shop counter, in this order. Renaming keeps every "
                + "product in place. Archive a category to hide its tab without losing anything. Delete is only for "
                + "categories with no products.")), add, Ui.card(null, grid));
        refresh();
    }

    private void refresh() { grid.setItems(categories.findAllByOrderBySortOrder()); }

    private void move(Category c, int direction) {
        var all = categories.findAllByOrderBySortOrder();
        int i = all.indexOf(c), j = i + direction;
        if (i < 0 || j < 0 || j >= all.size()) return;
        var other = all.get(j);
        int a = c.getSortOrder(), b = other.getSortOrder();
        c.setSortOrder(b == a ? b + direction : b);
        other.setSortOrder(a);
        categories.save(c);
        categories.save(other);
        refresh();
    }

    private void add() {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Add category");
        var name = new TextField("Category name");
        var save = new Button("Add", e -> {
            var text = name.getValue().trim();
            var code = text.toUpperCase().replaceAll("[^A-Z0-9]+", "_").replaceAll("^_+|_+$", "");
            if (code.isEmpty()) { Notification.show("Enter a category name."); return; }
            if (categories.existsByCode(code) || categories.existsByNameIgnoreCase(text)) {
                Notification.show("That category already exists.");
                return;
            }
            int next = categories.findAllByOrderBySortOrder().stream().mapToInt(Category::getSortOrder).max().orElse(0) + 1;
            categories.save(new Category(code, text, next));
            dialog.close();
            refresh();
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(name);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }

    private void rename(Category c) {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Rename category");
        var name = new TextField("Category name");
        name.setValue(c.getName());
        var save = new Button("Save", e -> {
            if (name.getValue().isBlank()) { Notification.show("Enter a category name."); return; }
            c.setName(name.getValue().trim());
            categories.save(c);
            dialog.close();
            refresh();
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(name);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }

    private void delete(Category c) {
        if (products.countByCategory(c.getCode()) > 0) {
            Notification.show("Move this category's products elsewhere first, or archive it instead.");
            return;
        }
        var dialog = new Dialog();
        dialog.setHeaderTitle("Delete " + c.getName() + "?");
        dialog.add(new Span("This cannot be undone."));
        var yes = new Button("Delete", e -> {
            categories.delete(c);
            dialog.close();
            refresh();
        });
        yes.addThemeVariants(ButtonVariant.LUMO_ERROR);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), yes);
        dialog.open();
    }
}
