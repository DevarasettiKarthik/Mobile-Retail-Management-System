package com.sailaja.mobiles.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

@RestController
public class AdminLoginController {

    @GetMapping(value = "/login", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> login(
            CsrfToken csrfToken,
            @RequestParam(name = "error", required = false) String error,
            @RequestParam(name = "logout", required = false) String logout)
            throws IOException {

        // The template stays outside the public static folder. Only Spring
        // renders this page, with the current session's CSRF token.
        String template;
        try (var stream = new ClassPathResource("templates/admin-login.html").getInputStream()) {
            template = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }

        // Render only constant messages; never echo credentials or URL parameters.
        String notice = error != null
            ? "<p class=\"notice error\" role=\"alert\">Sign-in failed. Check your username and password.</p>"
            : logout != null
                ? "<p class=\"notice success\" role=\"status\">You have been signed out.</p>"
                : "";

        String html = template
            .replace("{{CSRF_PARAMETER}}", HtmlUtils.htmlEscape(csrfToken.getParameterName()))
            .replace("{{CSRF_TOKEN}}", HtmlUtils.htmlEscape(csrfToken.getToken()))
            .replace("{{LOGIN_NOTICE}}", notice);

        return ResponseEntity.ok()
            .contentType(new MediaType("text", "html", StandardCharsets.UTF_8))
            .cacheControl(CacheControl.noStore())
            .body(html);
    }
}
