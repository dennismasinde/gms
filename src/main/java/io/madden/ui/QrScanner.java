package io.madden.ui;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.ClientCallable;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.dom.Element;
import java.util.function.Consumer;

/** Reads QR codes from the device camera. The browser only allows this on https or localhost. */
class QrScanner extends Div {
    private final Consumer<String> onScan;
    private final Runnable onFailure;

    QrScanner(Consumer<String> onScan, Runnable onFailure) {
        this.onScan = onScan; this.onFailure = onFailure;
        var video = new Element("video");
        video.setAttribute("autoplay", true);
        video.setAttribute("playsinline", true);
        video.setAttribute("muted", true);
        video.getStyle().set("width", "100%").set("max-width", "28rem").set("border-radius", "12px");
        getElement().appendChild(video);
    }

    @ClientCallable
    public void scanned(String code) { onScan.accept(code); }

    @ClientCallable
    public void failed() { onFailure.run(); }

    /** Switches the camera off. Safe to call more than once. */
    void stop() {
        getElement().executeJs("window.__gmsScanStop && window.__gmsScanStop()");
    }

    @Override
    protected void onAttach(AttachEvent event) {
        getElement().executeJs("""
            const root = this, video = root.querySelector('video');
            const canvas = document.createElement('canvas');
            const ctx = canvas.getContext('2d', {willReadFrequently: true});
            let stopped = false, stream = null;
            window.__gmsScanStop = () => { stopped = true; if (stream) stream.getTracks().forEach(t => t.stop()); };
            const loadLib = () => window.jsQR ? Promise.resolve() : new Promise((ok, fail) => {
              const s = document.createElement('script');
              s.src = '/jsQR.js'; s.onload = ok; s.onerror = fail; document.head.appendChild(s);
            });
            const tick = () => {
              if (stopped) return;
              if (video.readyState >= 2 && video.videoWidth > 0) {
                const w = Math.min(video.videoWidth, 640);
                canvas.width = w; canvas.height = Math.round(video.videoHeight * w / video.videoWidth);
                ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
                const img = ctx.getImageData(0, 0, canvas.width, canvas.height);
                const found = window.jsQR(img.data, img.width, img.height);
                if (found && found.data) { window.__gmsScanStop(); root.$server.scanned(found.data); return; }
              }
              setTimeout(tick, 200);
            };
            Promise.all([loadLib(), navigator.mediaDevices.getUserMedia({video: {facingMode: 'environment'}})])
              .then(([, s]) => { stream = s; if (stopped) { window.__gmsScanStop(); return; } video.srcObject = s; video.play(); tick(); })
              .catch(() => root.$server.failed());
            """);
    }
}
