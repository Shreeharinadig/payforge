package io.github.shreeharinadig.payforge.bank;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * How PayForge reaches the bank, read from {@code payforge.bank-client.*}.
 *
 * @param mode           "in-process" (a method call) or "http" (a real HTTP call)
 * @param baseUrl        where the bank listens, used in http mode
 * @param connectTimeout longest wait to open the connection
 * @param readTimeout    longest wait for the answer
 */
@ConfigurationProperties("payforge.bank-client")
public record BankClientProperties(
        @DefaultValue("in-process") String mode,
        @DefaultValue("http://localhost:8080") String baseUrl,
        @DefaultValue("2s") Duration connectTimeout,
        @DefaultValue("3s") Duration readTimeout) {
}
