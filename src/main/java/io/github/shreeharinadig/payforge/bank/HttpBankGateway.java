package io.github.shreeharinadig.payforge.bank;

import io.github.shreeharinadig.payforge.common.web.RequestIdFilter;
import java.net.http.HttpClient;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls a bank over HTTP with {@link RestClient}.
 *
 * <p>Any failure (timeout, refused connection, error status, unreadable reply) becomes UNKNOWN,
 * because we cannot tell whether the bank took the money (rule R7). It never retries: repeating
 * a charge could take the money twice.
 */
public class HttpBankGateway implements BankGateway {

    private static final Logger log = LoggerFactory.getLogger(HttpBankGateway.class);

    private final RestClient client;

    public HttpBankGateway(BankClientProperties properties) {
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(properties.readTimeout());
        this.client = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(factory)
                .build();
    }

    @Override
    public BankResponse charge(BankChargeRequest request) {
        try {
            BankResponse response = client.post()
                    .uri("/simulated-bank/charges")
                    .contentType(MediaType.APPLICATION_JSON)
                    // Pass our request id on, so both sides' log lines can be matched.
                    .headers(headers -> {
                        String requestId = MDC.get(RequestIdFilter.MDC_KEY);
                        if (requestId != null) {
                            headers.set(RequestIdFilter.HEADER, requestId);
                        }
                    })
                    .body(request)
                    .retrieve()
                    .body(BankResponse.class);
            if (response == null || response.status() == null) {
                return unknown();
            }
            return response;
        } catch (RestClientException ex) {
            log.warn("No usable answer from the bank for payment {}: {}",
                    request.paymentId(), ex.getMessage());
            return unknown();
        }
    }

    @Override
    public BankResponse status(UUID paymentId) {
        try {
            BankResponse response = client.get()
                    .uri("/simulated-bank/charges/{paymentId}", paymentId)
                    .retrieve()
                    .body(BankResponse.class);
            return response == null || response.status() == null ? unknown() : response;
        } catch (RestClientException ex) {
            log.warn("No usable status from the bank for payment {}: {}", paymentId, ex.getMessage());
            return unknown();
        }
    }

    private static BankResponse unknown() {
        return new BankResponse(BankResponse.Status.UNKNOWN, null);
    }
}
