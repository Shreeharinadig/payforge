package io.github.shreeharinadig.payforge.merchant.dto;

import io.github.shreeharinadig.payforge.merchant.Merchant;
import java.time.Instant;
import java.util.UUID;

/**
 * What the API returns. It matches Merchant today, but keeping them separate means a new
 * internal field is not exposed by accident.
 */
public record MerchantResponse(UUID id, String name, String email, String settlementCurrency, Instant createdAt) {

    public static MerchantResponse from(Merchant merchant) {
        return new MerchantResponse(merchant.id(), merchant.name(), merchant.email(),
                merchant.settlementCurrency(), merchant.createdAt());
    }
}
