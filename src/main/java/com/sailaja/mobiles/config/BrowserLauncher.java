package com.sailaja.mobiles.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "app.browser.auto-open",
        havingValue = "true"
)
public class BrowserLauncher {

    @EventListener(ApplicationReadyEvent.class)
    public void openBrowser() {

        try {
            new ProcessBuilder(
                    "rundll32.exe",
                    "url.dll,FileProtocolHandler",
                    "http://localhost:8080/"
            ).start();

        } catch (Exception e) {
            System.out.println("Unable to open browser automatically.");
        }
    }
}