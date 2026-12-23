package io.madden.ui;

import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import io.madden.domain.CategoryRepository;
import io.madden.domain.ProductRepository;
import io.madden.payment.PaymentService;
import io.madden.pos.PosService;
import io.madden.security.*;

@Route("pos")
@Allowed({Role.OWNER, Role.MANAGER, Role.FRONT_DESK})
public class PosView extends VerticalLayout {
    public PosView(ProductRepository products, CategoryRepository categories, PosService pos, PaymentService payments,
            CurrentRole current) {
        var panel = new PosPanel(products, categories, pos, payments, current);
        add(Ui.pageHeader("Counter Point of Sale", "Tap items to build an order. Physical stock decrements atomically on checkout.",
                panel.shiftBadges()), panel);
    }
}
