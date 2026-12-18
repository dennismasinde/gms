package io.madden.auth;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
class GoogleAuthController {
    private final GoogleIdTokenVerifier verifier;

    GoogleAuthController(@Value("${google.client-id:}") String clientId) {
        verifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
                .setAudience(List.of(clientId)).build();
    }

    @PostMapping(value = "/api/auth/google", consumes = "application/json")
    ResponseEntity<?> signIn(@RequestBody Map<String, String> body, HttpServletRequest request) throws Exception {
        var token = verifier.verify(body.getOrDefault("credential", ""));
        if (token == null || !Boolean.TRUE.equals(token.getPayload().getEmailVerified()))
            return ResponseEntity.status(401).build();
        var p = token.getPayload();
        request.getSession(true);
        request.changeSessionId();
        request.getSession().setAttribute(SignedIn.class.getName(),
                new SignedIn(p.getEmail().toLowerCase(), (String) p.get("name")));
        return ResponseEntity.ok().build();
    }
}
