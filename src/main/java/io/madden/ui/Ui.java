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

    static Div kpi(String label, String value, String hint, String accent) {
        var box = kpi(label, value, hint);
        box.addClassName("gms-kpi--" + accent);
        return box;
    }

    static Span mono(String text) {
        var span = new Span(text);
        span.addClassName("gms-mono");
        return span;
    }

    /** A page heading with a short description and the main action buttons on the right. */
    static Div pageHeader(String title, String text, Component... actions) {
        var left = new Div(textDiv("gms-head__title", title), textDiv("gms-head__text", text));
        var right = new Div(actions);
        right.addClassName("gms-actions");
        var head = new Div(left, right);
        head.addClassName("gms-head");
        return head;
    }

    /** Initials in a circle, with the name and a smaller line underneath. */
    static Div person(String name, String sub) {
        var clean = name == null || name.isBlank() ? "?" : name.trim();
        var parts = clean.split("\\s+");
        var initials = (parts[0].substring(0, 1) + (parts.length > 1 ? parts[parts.length - 1].substring(0, 1) : "")).toUpperCase();
        var text = new Div(textDiv("gms-person__name", clean));
        if (sub != null && !sub.isBlank()) text.add(textDiv("gms-person__sub", sub));
        var row = new Div(textDiv("gms-avatar", initials), text);
        row.addClassName("gms-person");
        return row;
    }

    private static Div textDiv(String cssClass, String text) {
        var div = new Div(text);
        div.addClassName(cssClass);
        return div;
    }
}
