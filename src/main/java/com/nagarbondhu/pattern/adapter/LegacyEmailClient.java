package com.nagarbondhu.pattern.adapter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * <h2>GoF Design Pattern: Adapter (Structural)</h2>
 *
 * <p><strong>GoF Role — Adaptee:</strong> Legacy plain-text email gateway with an
 * incompatible {@link #sendPlainEmail(String, String, String)} signature that is adapted
 * via {@link EmailNotificationAdapter}.</p>
 */
@Component
@Slf4j
public class LegacyEmailClient {

    public void sendPlainEmail(String to, String subject, String body) {
        log.info("[LEGACY EMAIL] To: {} | Subject: {} | Body: {}", to, subject, body);
    }
}
