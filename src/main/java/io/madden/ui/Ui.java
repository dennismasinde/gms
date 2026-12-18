package io.madden.ui;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;

/** Building blocks shared by every screen, styled in styles.css. */
final class Ui {
    private Ui() {}

    /** kind is "ok", "warn" or "bad". */
    static Span badge(String text, String kind) {
        var span = new Span(text);
        span.addClassNames("gms-badge", "gms-badge--" + kind);
        return span;
    }

    static Div kpi(String label, String value) { return kpi(label, value, null); }

    static Div kpi(String label, String value, String hint) {
        var box = new Div(textDiv("gms-kpi__label", label), textDiv("gms-kpi__value", value));
        if (hint != null) box.add(textDiv("gms-kpi__hint", hint));
        box.addClassName("gms-kpi");
        return box;
    }

    static Div grid(Component... kpis) {
        var grid = new Div(kpis);
        grid.addClassName("gms-grid");
        return grid;
    }

    /** A titled panel. Pass a null title for no heading. */
    static Div card(String title, Component... content) {
        var card = new Div();
        card.addClassName("gms-card");
        if (title != null) card.add(textDiv("gms-card__title", title));
        card.add(content);
        return card;
    }

    private static Div textDiv(String cssClass, String text) {
        var div = new Div(text);
        div.addClassName(cssClass);
        return div;
    }
}
