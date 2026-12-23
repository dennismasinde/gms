package io.madden.pos;

import io.madden.domain.ProductRepository;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PosService {
    private final ProductRepository products;
    private final PosSaleRepository sales;

    PosService(ProductRepository products, PosSaleRepository sales) {
        this.products = products; this.sales = sales;
    }

    /** Cash settles now. Pesapal sales stay unpaid, and keep their stock, until confirmed. */
    @Transactional
    public PosSale create(Map<Long, Integer> cart, boolean cash, String cashier) {
        if (cart.isEmpty()) throw new IllegalStateException("The cart is empty.");
        var lines = cart.entrySet().stream().map(e -> {
            var p = products.findById(e.getKey()).orElseThrow();
            if (p.isStocked() && p.getStockQty() < e.getValue())
                throw new IllegalStateException("Not enough stock: " + p.getName());
            return new SaleLine(p.getId(), p.getName(), e.getValue(), p.getPriceKes(), p.isStocked());
        }).toList();
        var sale = sales.save(new PosSale(lines, cash ? "CASH" : "PESAPAL", cashier));
        if (cash) {
            for (var l : lines) {
                if (l.stocked() && products.take(l.productId(), l.qty()) == 0)
                    throw new IllegalStateException("Not enough stock: " + l.name());
            }
            sale.markPaid();
        }
        return sale;
    }

    public record Shift(long totalKes, int receipts) {}

    /** What this cashier has sold today: paid sales only. */
    public Shift shift(String cashier) {
        var zone = java.time.ZoneId.of("Africa/Nairobi");
        var since = java.time.LocalDate.now(zone).atStartOfDay(zone).toInstant();
        var mine = sales.findByCashierAndCreatedAtAfter(cashier, since).stream().filter(PosSale::isPaid).toList();
        return new Shift(mine.stream().mapToLong(PosSale::getTotalKes).sum(), mine.size());
    }

    /** The money is already taken, so stock may go negative and show up for follow-up. */
    @Transactional
    public void markPaid(Long saleId) {
        var sale = sales.findById(saleId).orElseThrow();
        sale.markPaid();
        sale.getLines().stream().filter(SaleLine::stocked)
                .forEach(l -> products.forceTake(l.productId(), l.qty()));
    }
}
