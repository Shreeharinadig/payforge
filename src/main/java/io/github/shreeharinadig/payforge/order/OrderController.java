package io.github.shreeharinadig.payforge.order;

import io.github.shreeharinadig.payforge.common.api.PageRequests;
import io.github.shreeharinadig.payforge.common.api.PageResponse;
import io.github.shreeharinadig.payforge.order.dto.OrderRequest;
import io.github.shreeharinadig.payforge.order.dto.OrderResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Warning: there is no login yet, so anyone who can reach the app can use these endpoints. */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request) {
        OrderResponse created = OrderResponse.from(service.create(request));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .build(created.id());
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable UUID id) {
        return OrderResponse.from(service.get(id));
    }

    @GetMapping
    public PageResponse<OrderResponse> list(
            @RequestParam(required = false) UUID merchantId,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(defaultValue = "0") @Min(0) @Max(PageRequests.MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PageRequests.MAX_SIZE) int size) {
        return PageResponse.from(
                service.list(merchantId, status, PageRequests.newestFirst(page, size)),
                OrderResponse::from);
    }
}
