package io.github.shreeharinadig.payforge;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * For tests about business behaviour, not security: every MockMvc request is sent as an admin.
 * SecurityTest does not import this and uses real tokens.
 */
@TestConfiguration
public class AsAdmin {

    @Bean
    MockMvcBuilderCustomizer everyRequestAsAdmin() {
        return builder -> builder.defaultRequest(get("/")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }
}
