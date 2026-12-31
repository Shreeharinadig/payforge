package io.github.shreeharinadig.payforge.payment;

import io.github.shreeharinadig.payforge.common.api.PageRequests;
import io.github.shreeharinadig.payforge.common.api.PageResponse;
import io.github.shreeharinadig.payforge.payment.dto.PaymentRequest;
import io.github.shreeharinadig.payforge.payment.dto.PaymentResponse;
import io.github.shreeharinadig.payforge.payment.dto.RefundRequest;
import io.github.shreeharinadig.payforge.payment.dto.RefundResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Needs a token. A merchant sees only its own payments. */
@RestController
@RequestMapping("/api/v1")
public class PaymentController {

    private static final int MAX_KEY_LENGTH = 64;

    private final PaymentProcessor processor;
    private final PaymentService payments;
    private final RefundService refunds;

    public PaymentController(PaymentProcessor processor, PaymentService payments, RefundService refunds) {
        this.processor = processor;
        this.payments = payments;
        this.refunds = refunds;
    }

    /**
     * Always answers 201 with the payment, even if the bank declined it: a payment attempt was
     * recorded, and its status says what happened. The same Idempotency-Key gives the same payment.
     */
    @PostMapping("/orders/{orderId}/payments")
    public ResponseEntity<PaymentResponse> pay(
            @PathVariable UUID orderId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PaymentRequest request) {
        PaymentResponse created = processor.pay(orderId, request, requireValidKey(idempotencyKey));
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/payments/{id}")
                .build(created.id());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/payments/{id}")
    public PaymentResponse get(@PathVariable UUID id) {
        return payments.get(id);
    }

    /**
     * Asks the bank what happened to an UNKNOWN payment. Answers 200 with the payment, which stays
     * UNKNOWN if the bank still cannot say. Any other status gives 409.
     */
    @PostMapping("/payments/{id}/resolve")
    public PaymentResponse resolve(@PathVariable UUID id) {
        return processor.resolve(id);
    }

    @GetMapping("/payments")
    public PageResponse<PaymentResponse> list(
            @RequestParam(required = false) UUID orderId,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(PageRequests.MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PageRequests.MAX_SIZE) int size) {
        return payments.list(orderId, status, PageRequests.newestFirst(page, size));
    }

    @PostMapping("/payments/{paymentId}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    public RefundResponse refund(
            @PathVariable UUID paymentId,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody RefundRequest request) {
        return refunds.refund(paymentId, request, requireValidKey(idempotencyKey));
    }

    // Checked here, not with @NotBlank on the parameter: constraints on a parameter would change
    // how errors in the request body are reported.
    private static String requireValidKey(String key) {
        if (key.isBlank() || key.length() > MAX_KEY_LENGTH) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Idempotency-Key must be 1 to " + MAX_KEY_LENGTH + " characters");
        }
        return key;
    }
}
