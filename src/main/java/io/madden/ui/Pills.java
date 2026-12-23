package io.madden.ui;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.NativeButton;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** A row of rounded filter buttons where one is selected, like All / Active / Expiring. */
class Pills extends Div {
    private final List<NativeButton> buttons = new ArrayList<>();
    private int selected;

    Pills(List<String> labels, int selected, IntConsumer onSelect) {
        addClassName("gms-pills");
        for (int i = 0; i < labels.size(); i++) {
            int index = i;
            var button = new NativeButton(labels.get(i), e -> { select(index); onSelect.accept(index); });
            button.addClassName("gms-pill-btn");
            buttons.add(button);
            add(button);
        }
        select(selected);
    }

    void select(int index) {
        selected = index;
        for (int i = 0; i < buttons.size(); i++) {
            if (i == index) buttons.get(i).getElement().setAttribute("data-active", true);
            else buttons.get(i).getElement().removeAttribute("data-active");
        }
    }

    int selected() { return selected; }
}
