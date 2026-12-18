package io.madden.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.*;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import io.madden.domain.*;
import io.madden.security.*;
import java.util.stream.Stream;

@Route("operations")
@Allowed({Role.OWNER, Role.MANAGER, Role.TRAINER})
public class OperationsView extends VerticalLayout {
    static final String[] METRICS = {"Weight (kg)", "Body fat (%)", "Waist (cm)",
            "Squat PR (kg)", "Bench PR (kg)", "Deadlift PR (kg)"};

    public OperationsView(MemberRepository members, ProgressRecordRepository progress, EquipmentRepository equipment) {
        var member = new Select<Member>();
        member.setLabel("Member");
        member.setItems(members.findAll());
        member.setItemLabelGenerator(Member::getFullName);
        var fields = Stream.of(METRICS).map(label -> {
            var field = new NumberField(label);
            field.setMin(0);
            return field;
        }).toList();
        var form = new FlexLayout(fields.toArray(NumberField[]::new));
        form.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        form.getStyle().set("gap", "0.5rem");
        add(new H3("Log progress"), member, form, new Button("Save progress", e -> {
            if (member.getValue() == null || fields.get(0).isEmpty() || fields.stream().anyMatch(f -> f.isInvalid())) {
                Notification.show("Choose a member and enter a valid weight.");
                return;
            }
            progress.save(new ProgressRecord(member.getValue(), fields.get(0).getValue(), fields.get(1).getValue(),
                    fields.get(2).getValue(), fields.get(3).getValue(), fields.get(4).getValue(), fields.get(5).getValue()));
            fields.forEach(NumberField::clear);
            Notification.show("Progress saved");
        }), new H3("Equipment"));

        for (var machine : equipment.findAll()) {
            var status = new Select<String>();
            status.setLabel(machine.getName() + " · " + machine.getFloorZone());
            status.setItems("OPERATIONAL", "NEEDS_SERVICE", "OUT_OF_ORDER");
            status.setValue(machine.getStatus());
            var notes = new TextField("Fault or maintenance notes");
            notes.setWidth("min(100%, 24rem)");
            if (machine.getFaultNotes() != null) notes.setValue(machine.getFaultNotes());
            add(status, notes, new Button("Update " + machine.getName(), e -> {
                if (!status.getValue().equals("OPERATIONAL") && notes.isEmpty()) {
                    Notification.show("Describe the fault first.");
                    return;
                }
                machine.report(status.getValue(), notes.getValue());
                // save() returns the fresh copy, but only these two fields are ever edited here
                equipment.save(machine);
                Notification.show(machine.getName() + " updated");
            }));
        }
    }
}
