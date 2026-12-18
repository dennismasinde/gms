package io.madden.pos;

@jakarta.persistence.Embeddable
public record SaleLine(Long productId, String name, int qty, int priceKes, boolean stocked) {}
