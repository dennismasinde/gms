package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.datepicker.DatePicker;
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
import io.madden.security.*;
import java.time.LocalDate;
import java.time.ZoneId;

@Route("equipment")
@Allowed({Role.OWNER, Role.MANAGER})
public class EquipmentView extends VerticalLayout {
    private final EquipmentRepository equipment;
    private final MaintenanceLogRepository logs;
    private final CurrentRole current;
    private final Grid<Equipment> grid = new Grid<>();
    private final Div history = new Div();
    private final TextField name = new TextField("Machine name");
    private final Select<String> zone = new Select<>();
    private final TextField serial = new TextField("Serial number");
    private final DatePicker purchased = new DatePicker("Purchase date");
    private final TextField technician = new TextField("Technician");
    private final TextField parts = new TextField("Parts replaced");
    private final IntegerField cost = new IntegerField("Cost (KES)");
    private final DatePicker next = new DatePicker("Next service due");
    private final TextField notes = new TextField("Notes");
    private final Checkbox back = new Checkbox("Mark as operational", true);
    private final Div service = new Div();
    private Equipment selected;

    public EquipmentView(EquipmentRepository equipment, MaintenanceLogRepository logs, CurrentRole current) {
        this.equipment = equipment; this.logs = logs; this.current = current;
        grid.addColumn(Equipment::getName).setHeader("Machine");
        grid.addColumn(Equipment::getFloorZone).setHeader("Zone");
        grid.addColumn(Equipment::getSerialNo).setHeader("Serial");
        grid.addComponentColumn(m -> Ui.badge(m.getStatus(), m.getStatus().equals("OPERATIONAL") ? "ok"
                : m.getStatus().equals("NEEDS_SERVICE") ? "warn" : "bad")).setHeader("Status");
        grid.addColumn(m -> m.getNextServiceDate() == null ? "" : m.getNextServiceDate().toString()).setHeader("Next service");
        grid.asSingleSelect().addValueChangeListener(e -> select(e.getValue()));
        zone.setLabel("Zone");
        zone.setItems("Cardio", "Free Weights", "Machines", "Studio", "Other");
        var form = new FlexLayout(name, zone, serial, purchased);
        form.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        form.getStyle().set("gap", "0.5rem");
        var visit = new FlexLayout(technician, parts, cost, next, notes);
        visit.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        visit.getStyle().set("gap", "0.5rem");
        service.add(visit, back, new Div(new Button("Log service visit", e -> logVisit())), history);
        add(Ui.card("Machines", grid), Ui.card("Register a machine", form, new Button("Add machine", e -> add())),
                Ui.card("Service history", new Span("Select a machine above."), service));
        service.setVisible(false);
        select(null);
    }

    private void select(Equipment m) {
        selected = m;
        grid.setItems(equipment.findAll());
        service.setVisible(m != null);
        history.removeAll();
        if (m == null) return;
        for (var l : logs.findByEquipmentOrderByVisitDateDesc(m))
            history.add(new Div(new Span(l.getVisitDate() + " · " + l.getTechnician() + " · " + l.getParts()
                    + " · KES " + l.getCostKes() + (l.getNotes().isBlank() ? "" : " · " + l.getNotes()))));
    }

    private void add() {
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
        name.clear(); zone.clear(); serial.clear(); purchased.clear();
        select(null);
    }

    private void logVisit() {
        if (selected == null || technician.isEmpty() || cost.isInvalid()) {
            Notification.show("Enter the technician. Cost must be a whole number.");
            return;
        }
        logs.save(new MaintenanceLog(selected, LocalDate.now(ZoneId.of("Africa/Nairobi")), technician.getValue().trim(),
                parts.getValue().trim(), cost.isEmpty() ? 0 : cost.getValue(), notes.getValue().trim(), current.email()));
        if (back.getValue()) selected.report("OPERATIONAL", null);
        selected.setNextServiceDate(next.getValue());
        equipment.save(selected);
        technician.clear(); parts.clear(); cost.clear(); next.clear(); notes.clear();
        select(selected);
        Notification.show("Service visit logged");
    }
}
