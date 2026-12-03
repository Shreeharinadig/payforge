package io.github.shreeharinadig.payforge.merchant;

import io.github.shreeharinadig.payforge.common.api.PageRequests;
import io.github.shreeharinadig.payforge.common.api.PageResponse;
import io.github.shreeharinadig.payforge.merchant.dto.MerchantPatchRequest;
import io.github.shreeharinadig.payforge.merchant.dto.MerchantRequest;
import io.github.shreeharinadig.payforge.merchant.dto.MerchantResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Handles HTTP only: read the request, validate it, call the service, shape the response.
 * Warning: there is no login yet, so anyone who can reach the app can use these endpoints.
 */
@RestController
@RequestMapping("/api/v1/merchants")
public class MerchantController {

    private final MerchantService service;

    public MerchantController(MerchantService service) {
        this.service = service;
    }

    // @Valid runs the constraints on the request before this method body executes.
    @PostMapping
    public ResponseEntity<MerchantResponse> create(@Valid @RequestBody MerchantRequest request) {
        MerchantResponse created = MerchantResponse.from(service.create(request));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .build(created.id());
        return ResponseEntity.created(location).body(created); // 201 Created
    }

    @GetMapping("/{id}")
    public MerchantResponse get(@PathVariable UUID id) {
        return MerchantResponse.from(service.get(id));
    }

    @GetMapping
    public PageResponse<MerchantResponse> list(
            @RequestParam(required = false) String name,
            @RequestParam(defaultValue = "0") @Min(0) @Max(PageRequests.MAX_PAGE) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(PageRequests.MAX_SIZE) int size) {
        return PageResponse.from(
                service.list(name, PageRequests.newestFirst(page, size)), MerchantResponse::from);
    }

    @PutMapping("/{id}")
    public MerchantResponse replace(@PathVariable UUID id, @Valid @RequestBody MerchantRequest request) {
        return MerchantResponse.from(service.replace(id, request));
    }

    @PatchMapping("/{id}")
    public MerchantResponse patch(@PathVariable UUID id, @Valid @RequestBody MerchantPatchRequest request) {
        return MerchantResponse.from(service.patch(id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT) // 204: success with no body
    public void delete(@PathVariable UUID id) {
        service.delete(id);
    }
}
