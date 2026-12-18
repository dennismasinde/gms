package io.madden.ui;

import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import io.madden.domain.ProductRepository;
import io.madden.pos.PosService;
import io.madden.payment.PaymentService;
import io.madden.security.*;

@Route("pos")
@Allowed({Role.OWNER, Role.MANAGER, Role.FRONT_DESK})
public class PosView extends VerticalLayout {
    public PosView(ProductRepository products, PosService pos, PaymentService payments, CurrentRole current) {
        add(new PosPanel(products, pos, payments, current));
    }
}
