package io.madden.ui;

import com.vaadin.flow.component.Html;
import java.util.List;
import java.util.Locale;

/** Small SVG charts, so no chart library is needed. Only numbers and fixed labels go in. */
final class Charts {
    private Charts() {}

    static Html bars(List<String> labels, List<Long> values) {
        long max = Math.max(1, values.stream().mapToLong(Long::longValue).max().orElse(1));
        var sb = new StringBuilder("<div class=\"gms-chart\"><svg viewBox=\"0 0 360 160\" role=\"img\" aria-label=\"Revenue by month\">");
        for (int i = 0; i < values.size(); i++) {
            long v = values.get(i);
            int x = 12 + i * 58, h = (int) Math.round(v * 110.0 / max), y = 125 - h;
            sb.append(String.format(Locale.ROOT,
                    "<rect x=\"%d\" y=\"%d\" width=\"40\" height=\"%d\" rx=\"4\" fill=\"#d9b25f\"><title>KES %,d</title></rect>", x, y, h, v));
            sb.append(String.format(Locale.ROOT,
                    "<text x=\"%d\" y=\"%d\" text-anchor=\"middle\" font-size=\"10\" fill=\"#e8eaed\">%s</text>", x + 20, y - 4, v >= 1000 ? String.format(Locale.ROOT, "%.1fk", v / 1000.0) : String.valueOf(v)));
            sb.append(String.format(Locale.ROOT,
                    "<text x=\"%d\" y=\"146\" text-anchor=\"middle\" font-size=\"11\" fill=\"#8d95a1\">%s</text>", x + 20, labels.get(i)));
        }
        return new Html(sb.append("</svg></div>").toString());
    }

    static Html donut(List<String> labels, List<Integer> values, List<String> colors) {
        int total = values.stream().mapToInt(Integer::intValue).sum();
        var sb = new StringBuilder("<div class=\"gms-donut-wrap\"><svg class=\"gms-donut\" viewBox=\"0 0 42 42\" role=\"img\" aria-label=\"Membership status\">");
        sb.append("<circle cx=\"21\" cy=\"21\" r=\"15.9155\" fill=\"none\" stroke=\"#2b313b\" stroke-width=\"6\"/>");
        double offset = 25;
        for (int i = 0; i < values.size() && total > 0; i++) {
            double pct = values.get(i) * 100.0 / total;
            if (pct == 0) continue;
            sb.append(String.format(Locale.ROOT,
                    "<circle cx=\"21\" cy=\"21\" r=\"15.9155\" fill=\"none\" stroke=\"%s\" stroke-width=\"6\" stroke-dasharray=\"%.2f %.2f\" stroke-dashoffset=\"%.2f\"/>",
                    colors.get(i), pct, 100 - pct, offset));
            offset -= pct;
        }
        sb.append(String.format(Locale.ROOT,
                "<text x=\"21\" y=\"23\" text-anchor=\"middle\" font-size=\"7\" font-weight=\"700\" fill=\"#e8eaed\">%d</text></svg><div class=\"gms-legend\">", total));
        for (int i = 0; i < values.size(); i++)
            sb.append(String.format(Locale.ROOT, "<div><span class=\"gms-dot\" style=\"background:%s\"></span>%d %s</div>",
                    colors.get(i), values.get(i), labels.get(i)));
        return new Html(sb.append("</div></div>").toString());
    }
}
