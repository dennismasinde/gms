package io.madden.domain;

import jakarta.persistence.*;

/** A shop category. Products keep the category's code, so renaming never moves a product. */
@Entity
public class Category {
    @Id @GeneratedValue private Long id;
    @Column(unique = true, nullable = false) private String code;
    private String name;
    private int sortOrder;
    @Column(nullable = false, columnDefinition = "boolean default true") private boolean active = true;

    protected Category() {}
    public Category(String code, String name, int sortOrder) { this.code = code; this.name = name; this.sortOrder = sortOrder; }
    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
