package io.github.shreeharinadig.payforge.order.dto;

import io.github.shreeharinadig.payforge.order.Order;
import io.github.shreeharinadig.payforge.order.OrderStatus;
import java.time.Instant;
import java.util.UUID;

public record OrderResponse(UUID id, UUID merchantId, long amountMinor, String currency,
                            OrderStatus status, String receipt, Instant createdAt) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(order.id(), order.merchantId(), order.amountMinor(),
                order.currency(), order.status(), order.receipt(), order.createdAt());
    }
}
