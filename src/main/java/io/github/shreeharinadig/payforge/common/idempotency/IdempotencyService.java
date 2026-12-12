package io.github.shreeharinadig.payforge.common.idempotency;

import io.github.shreeharinadig.payforge.common.error.DatabaseConstraints;
import io.github.shreeharinadig.payforge.common.error.UnprocessableException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rule R4. A client may send the same request again, for example after a timeout, and must not
 * be charged twice. The client attaches an Idempotency-Key. The first request with a key does
 * the work and the key remembers what was created. Later requests with the same key and the
 * same content get that same result back. The same key with different content is rejected.
 *
 * Both methods join the caller's transaction ({@code MANDATORY}), so the key is remembered
 * if and only if the work it protects was saved.
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class IdempotencyService {

    public static final String KEY_REUSED = "IDEMPOTENCY_KEY_REUSED";

    private final IdempotencyRecordRepository records;

    public IdempotencyService(IdempotencyRecordRepository records) {
        this.records = records;
    }

    /**
     * @return the id of what the first request with this key created, or empty if the key is new
     * @throws UnprocessableException if the key was used before for a different request
     */
    public Optional<UUID> findPrevious(UUID merchantId, String key, String requestHash) {
        return records.findByMerchantIdAndIdempotencyKey(merchantId, key).map(record -> {
            if (!record.requestHash().equals(requestHash)) {
                throw reused();
            }
            return record.resourceId();
        });
    }

    /** Remembers the key. Fails if another request saved the same key at the same moment. */
    public void remember(UUID merchantId, String key, String requestHash, UUID resourceId) {
        try {
            records.saveAndFlush(new IdempotencyRecord(merchantId, key, requestHash, resourceId));
        } catch (DataIntegrityViolationException ex) {
            if (DatabaseConstraints.isViolationOf(ex, "uq_idempotency_merchant_key")) {
                throw reused();
            }
            throw ex;
        }
    }

    /** A fixed-length fingerprint of what a request asks for. The same input gives the same text. */
    public static String fingerprint(String... parts) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(String.join("|", parts).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is always available in Java", ex);
        }
    }

    private static UnprocessableException reused() {
        return new UnprocessableException(KEY_REUSED,
                "This Idempotency-Key was already used for a different request");
    }
}
