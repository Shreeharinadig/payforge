package io.github.shreeharinadig.payforge.bank;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * Chooses the bank implementation. By default the only {@link BankGateway} is the in-process
 * simulator. In http mode this one is added and, being primary, is the one injected.
 */
@Configuration
public class BankConfig {

    @Bean
    @Primary
    @ConditionalOnProperty(name = "payforge.bank-client.mode", havingValue = "http")
    BankGateway httpBankGateway(BankClientProperties properties) {
        return new HttpBankGateway(properties);
    }
}
