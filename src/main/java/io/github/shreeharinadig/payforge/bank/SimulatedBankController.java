package io.github.shreeharinadig.payforge.bank;

import io.github.shreeharinadig.payforge.common.api.RawResponse;
import io.swagger.v3.oas.annotations.Hidden;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The pretend bank's HTTP door. It is part of this app only to keep the project easy to run;
 * it stands in for another company's server. It exists only in http mode.
 */
@Hidden // not part of PayForge's public API
@RawResponse
@RestController
@RequestMapping("/simulated-bank")
@ConditionalOnProperty(name = "payforge.bank-client.mode", havingValue = "http")
public class SimulatedBankController {

    private final SimulatedBankGateway bank;

    public SimulatedBankController(SimulatedBankGateway bank) {
        this.bank = bank;
    }

    @PostMapping("/charges")
    public ResponseEntity<BankResponse> charge(@RequestBody BankChargeRequest request) {
        BankResponse response = bank.charge(request);
        if (response.status() == BankResponse.Status.UNKNOWN) {
            return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).build();
        }
        return ResponseEntity.ok(response);
    }

    @GetMapping("/charges/{paymentId}")
    public ResponseEntity<BankResponse> status(@PathVariable UUID paymentId) {
        BankResponse response = bank.status(paymentId);
        if (response.status() == BankResponse.Status.UNKNOWN) {
            return ResponseEntity.notFound().build(); // no record of this charge
        }
        return ResponseEntity.ok(response);
    }
}
