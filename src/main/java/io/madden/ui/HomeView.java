package io.madden.ui;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Image;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.Route;
import io.madden.security.CurrentRole;
import org.springframework.beans.factory.annotation.Value;

@Route("")
public class HomeView extends VerticalLayout implements BeforeEnterObserver {
    private final CurrentRole current;
    private final String clientId;
    private final Div button = new Div();

    public HomeView(CurrentRole current, @Value("${google.client-id:}") String clientId) {
        this.current = current; this.clientId = clientId;
        setAlignItems(Alignment.CENTER);
        setJustifyContentMode(JustifyContentMode.CENTER);
        setHeight("100vh");
        var logo = new Image("/images/logo.png", "The Arena");
        logo.setWidth("min(70vw, 15rem)");
        var intro = new Paragraph("Sign in with your Google account to continue.");
        intro.getStyle().set("color", "var(--gms-muted)").set("text-align", "center");
        button.getStyle().set("display", "flex").set("justify-content", "center");
        add(logo, intro, clientId.isBlank() ? new Paragraph("Set GOOGLE_CLIENT_ID and restart.") : button);
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        if (current.get() != null) event.forwardTo(current.get().home());
    }

    @Override
    protected void onAttach(AttachEvent event) {
        if (clientId.isBlank() || current.get() != null) return;
        button.getElement().executeJs("""
            const el = this, id = $0;
            const start = () => {
              google.accounts.id.initialize({client_id: id, callback: r =>
                fetch('/api/auth/google', {method: 'POST', headers: {'Content-Type': 'application/json'},
                    body: JSON.stringify({credential: r.credential})})
                  .then(res => res.ok ? location.reload() : (el.textContent = 'Sign-in failed. Reload and try again.'))});
              google.accounts.id.renderButton(el, {theme: 'outline', size: 'large'});
              google.accounts.id.prompt();
            };
            if (window.google?.accounts?.id) return start();
            const s = document.createElement('script');
            s.src = 'https://accounts.google.com/gsi/client';
            s.onload = start;
            s.onerror = () => el.textContent = 'Could not load Google sign-in.';
            document.head.appendChild(s);
            """, clientId);
    }
}
