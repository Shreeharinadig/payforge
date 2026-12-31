package io.github.shreeharinadig.payforge.bank;

import io.github.shreeharinadig.payforge.common.web.RequestIdFilter;
import java.net.http.HttpClient;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls a bank over HTTP with {@link RestClient}.
 *
 * <p>Any failure (timeout, refused connection, error status, unreadable reply) becomes UNKNOWN,
 * because we cannot tell whether the bank took the money (rule R7). A charge is never retried:
 * repeating it could take the money twice. A status check only reads, so it is tried a few times.
 */
public class HttpBankGateway implements BankGateway {

    private static final Logger log = LoggerFactory.getLogger(HttpBankGateway.class);

    private static final int STATUS_ATTEMPTS = 3;
    private static final long STATUS_PAUSE_MILLIS = 200;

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
        for (int attempt = 1; ; attempt++) {
            try {
                BankResponse response = client.get()
                        .uri("/simulated-bank/charges/{paymentId}", paymentId)
                        .retrieve()
                        .body(BankResponse.class);
                return response == null || response.status() == null ? unknown() : response;
            } catch (RestClientException ex) {
                // A 4xx such as "no such charge" is an answer: asking again will not change it.
                boolean worthRetrying = !(ex instanceof HttpClientErrorException);
                if (!worthRetrying || attempt == STATUS_ATTEMPTS) {
                    log.warn("No usable status from the bank for payment {} after {} attempt(s): {}",
                            paymentId, attempt, ex.getMessage());
                    return unknown();
                }
                pause(attempt);
            }
        }
    }

    private static void pause(int attempt) {
        try {
            Thread.sleep(STATUS_PAUSE_MILLIS * attempt);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private static BankResponse unknown() {
        return new BankResponse(BankResponse.Status.UNKNOWN, null);
    }
}
