package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.datepicker.DatePicker;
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
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.security.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

@Route("equipment")
@Allowed({Role.OWNER, Role.MANAGER})
public class EquipmentView extends VerticalLayout {
    private static final ZoneId NAIROBI = ZoneId.of("Africa/Nairobi");
    private static final List<String> DEFAULT_ZONES = List.of("Cardio", "Strength", "Free Weights", "Functional");
    private final EquipmentRepository equipment;
    private final MaintenanceLogRepository logs;
    private final CurrentRole current;
    private final Grid<Equipment> grid = new Grid<>();
    private final Div kpis = new Div();
    private final TextField search = new TextField();
    private final List<String> zones = new ArrayList<>();
    private final Pills pills;

    public EquipmentView(EquipmentRepository equipment, MaintenanceLogRepository logs, CurrentRole current) {
        this.equipment = equipment; this.logs = logs; this.current = current;
        var names = new LinkedHashSet<>(DEFAULT_ZONES);
        equipment.findAll().forEach(m -> names.add(m.getFloorZone()));
        zones.addAll(names);
        var labels = new ArrayList<String>();
        labels.add("All Zones");
        labels.addAll(zones);
        pills = new Pills(labels, 0, i -> refresh());
        search.setPlaceholder("Search machine or serial…");
        search.setPrefixComponent(VaadinIcon.SEARCH.create());
        search.setValueChangeMode(ValueChangeMode.LAZY);
        search.addValueChangeListener(e -> refresh());
        var register = new Button("Register Machine", VaadinIcon.PLUS.create(), e -> openRegister());
        register.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        var toolbar = new Div(search, pills);
        toolbar.addClassName("gms-toolbar");

        grid.addComponentColumn(m -> {
            var name = new Div(m.getName());
            name.addClassName("gms-person__name");
            var box = new Div(name);
            if (m.getFaultNotes() != null && !m.getFaultNotes().isBlank() && !m.getStatus().equals("OPERATIONAL")) {
                var fault = new Div(m.getFaultNotes());
                fault.addClassName("gms-person__sub");
                fault.getStyle().set("color", "var(--gms-warn)");
                box.add(fault);
            }
            return box;
        }).setHeader("Machine").setFlexGrow(2);
        grid.addComponentColumn(m -> { var z = new Span(m.getFloorZone()); z.addClassName("gms-chip"); return z; }).setHeader("Zone");
        grid.addComponentColumn(m -> Ui.mono(m.getSerialNo())).setHeader("Serial");
        grid.addComponentColumn(m -> switch (m.getStatus()) {
            case "OPERATIONAL" -> Ui.badge("Operational", "ok");
            case "NEEDS_SERVICE" -> Ui.badge("Needs Service", "warn");
            default -> Ui.badge("Out of Order", "bad");
        }).setHeader("Status");
        grid.addComponentColumn(m -> {
            var due = m.getNextServiceDate();
            if (due == null) return new Span("—");
            var s = new Span(due.isBefore(LocalDate.now(NAIROBI)) ? "Overdue" : due.format(DateTimeFormatter.ofPattern("d MMM yyyy")));
            if (due.isBefore(LocalDate.now(NAIROBI))) s.getStyle().set("color", "var(--gms-bad)");
            return s;
        }).setHeader("Next service");
        grid.addComponentColumn(m -> {
            var update = new Button("Update / Fault", e -> openUpdate(m));
            update.addThemeVariants(ButtonVariant.LUMO_SMALL);
            var row = new Div(update);
            row.addClassName("gms-actions");
            return row;
        }).setHeader("Actions").setAutoWidth(true).setFlexGrow(0);
        grid.setAllRowsVisible(true);
        kpis.getStyle().set("width", "100%");
        add(Ui.pageHeader("Equipment Registry", "Monitor machine health, report floor faults in real time, and schedule preventive servicing.", register),
                kpis, Ui.card(null, toolbar, grid));
        refresh();
    }

    private void refresh() {
        var all = equipment.findAll();
        kpis.removeAll();
        kpis.add(Ui.grid(Ui.kpi("Total Machines", String.valueOf(all.size()), "Across all gym zones"),
                Ui.kpi("Operational", String.valueOf(all.stream().filter(m -> m.getStatus().equals("OPERATIONAL")).count()), "Ready for members", "ok"),
                Ui.kpi("Needs Service", String.valueOf(all.stream().filter(m -> m.getStatus().equals("NEEDS_SERVICE")).count()), "Scheduled attention", "warn"),
                Ui.kpi("Out of Order", String.valueOf(all.stream().filter(m -> m.getStatus().equals("OUT_OF_ORDER")).count()), "Unavailable on floor", "bad")));
        var text = search.getValue().trim().toLowerCase();
        int zone = pills.selected();
        grid.setItems(all.stream().filter(m -> text.isEmpty() || (m.getName() + " " + m.getSerialNo()).toLowerCase().contains(text))
                .filter(m -> zone == 0 || zones.get(zone - 1).equals(m.getFloorZone())).toList());
    }

    private void openRegister() {
        var dialog = new Dialog();
        dialog.setHeaderTitle("Register a machine");
        var name = new TextField("Machine name");
        var zone = new Select<String>();
        zone.setLabel("Zone");
        zone.setItems(zones);
        var serial = new TextField("Serial number");
        var purchased = new DatePicker("Purchase date");
        var save = new Button("Add machine", e -> {
            if (name.getValue().isBlank() || zone.isEmpty() || serial.getValue().isBlank()) {
                Notification.show("Enter a name, a zone and a serial number.");
                return;
            }
            if (equipment.existsBySerialNo(serial.getValue().trim())) {
                Notification.show("That serial number is already registered.");
                return;
            }
            var m = new Equipment(name.getValue().trim(), zone.getValue(), serial.getValue().trim());
            m.setPurchaseDate(purchased.getValue());
            equipment.save(m);
            dialog.close();
            refresh();
        });
        save.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        dialog.add(name, zone, serial, purchased);
        dialog.getFooter().add(new Button("Cancel", e -> dialog.close()), save);
        dialog.open();
    }

    /** Change a machine's health, and log service visits with their history. */
    private void openUpdate(Equipment m) {
        var dialog = new Dialog();
        dialog.setHeaderTitle(m.getName() + " · " + m.getSerialNo());
        dialog.setWidth("min(95vw, 36rem)");
        var status = new Select<String>();
        status.setLabel("Status");
        status.setItems("OPERATIONAL", "NEEDS_SERVICE", "OUT_OF_ORDER");
        status.setValue(m.getStatus());
        var fault = new TextField("Fault or maintenance notes");
        fault.setWidthFull();
        if (m.getFaultNotes() != null) fault.setValue(m.getFaultNotes());
        var saveStatus = new Button("Save status", e -> {
            if (!status.getValue().equals("OPERATIONAL") && fault.getValue().isBlank()) {
                Notification.show("Describe the fault first.");
                return;
            }
            m.report(status.getValue(), fault.getValue().isBlank() ? null : fault.getValue().trim());
            equipment.save(m);
            dialog.close();
            refresh();
        });
        saveStatus.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

        var technician = new TextField("Technician");
        var parts = new TextField("Parts replaced");
        var cost = new IntegerField("Cost (KES)");
        var next = new DatePicker("Next service due");
        var notes = new TextField("Notes");
        notes.setWidthFull();
        var back = new Checkbox("Mark as operational", true);
        var history = new Div();
        Runnable showHistory = () -> {
            history.removeAll();
            for (var l : logs.findByEquipmentOrderByVisitDateDesc(m))
                history.add(new Div(new Span(l.getVisitDate() + " · " + l.getTechnician() + " · " + l.getParts() + " · KES "
                        + l.getCostKes() + (l.getNotes().isBlank() ? "" : " · " + l.getNotes()))));
            if (history.getChildren().findAny().isEmpty()) history.add(new Span("No service visits yet."));
        };
        showHistory.run();
        var log = new Button("Log service visit", e -> {
            if (technician.getValue().isBlank() || cost.isInvalid()) {
                Notification.show("Enter the technician. Cost must be a whole number.");
                return;
            }
            logs.save(new MaintenanceLog(m, LocalDate.now(NAIROBI), technician.getValue().trim(), parts.getValue().trim(),
                    cost.isEmpty() ? 0 : cost.getValue(), notes.getValue().trim(), current.email()));
            if (back.getValue()) m.report("OPERATIONAL", null);
            m.setNextServiceDate(next.getValue());
            equipment.save(m);
            dialog.close();
            refresh();
            Notification.show("Service visit logged");
        });
        dialog.add(status, fault, saveStatus, new Div(new Span("Log a service visit")), technician, parts, cost, next, notes, back, log,
                new Div(new Span("Service history")), history);
        dialog.getFooter().add(new Button("Close", e -> dialog.close()));
        dialog.open();
    }
}
