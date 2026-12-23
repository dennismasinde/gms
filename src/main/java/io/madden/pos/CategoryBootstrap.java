package io.madden.pos;

import io.madden.domain.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** The four categories the shop started with, created once so existing products keep working. */
@Component
class CategoryBootstrap implements CommandLineRunner {
    private final CategoryRepository categories;

    CategoryBootstrap(CategoryRepository categories) { this.categories = categories; }

    @Override
    public void run(String... args) {
        if (categories.count() > 0) return;
        categories.save(new Category("SUPPLEMENT", "Supplements", 1));
        categories.save(new Category("DRINK", "Drinks", 2));
        categories.save(new Category("MERCH", "Merch", 3));
        categories.save(new Category("DAY_PASS", "Day passes", 4));
    }
}
