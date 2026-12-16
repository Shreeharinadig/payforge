package io.github.shreeharinadig.payforge.admin;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The first admin, from {@code payforge.admin.*}. Both are empty by default, which creates nobody.
 * There is no way to create an admin through the API.
 */
@ConfigurationProperties("payforge.admin")
public record AdminProperties(@DefaultValue("") String email, @DefaultValue("") String password) {

    @Override
    public String toString() {
        return "AdminProperties[email=" + email + ", password hidden]";
    }
}