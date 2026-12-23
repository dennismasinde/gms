package io.madden;

import com.vaadin.flow.component.dependency.StyleSheet;
import com.vaadin.flow.component.page.AppShellConfigurator;
import com.vaadin.flow.component.page.ColorScheme;
import com.vaadin.flow.component.page.Push;
import com.vaadin.flow.server.AppShellSettings;
import com.vaadin.flow.theme.lumo.Lumo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
@StyleSheet(Lumo.STYLESHEET)
@ColorScheme(ColorScheme.Value.DARK)
@StyleSheet("styles.css") // Your custom styles
@Push
public class Application implements AppShellConfigurator {

    /** Makes the app installable on phones and desktops, with the Arena icons. */
    @Override
    public void configurePage(AppShellSettings settings) {
        settings.addLink("manifest", "/manifest.webmanifest");
        settings.addFavIcon("icon", "/icons/favicon-32.png", "32x32");
        settings.addLink("apple-touch-icon", "/icons/apple-touch-icon.png");
        settings.addMetaTag("theme-color", "#12151a");
    }


    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

}
