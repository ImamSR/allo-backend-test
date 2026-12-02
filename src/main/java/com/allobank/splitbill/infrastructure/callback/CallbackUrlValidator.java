/** Purpose: OWASP API7 SSRF guard for callback URLs (scheme + DNS IP filtering) | Caller: CreateBillGroupUseCase, CallbackDispatcher | Deps: java.net.InetAddress | Public API: validate() | Side Effects: Performs DNS lookup. */
package com.allobank.splitbill.infrastructure.callback;

import com.allobank.splitbill.domain.exception.DomainException;
import com.allobank.splitbill.domain.exception.DomainException.ErrorCode;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CallbackUrlValidator {

    private final boolean allowHttpDev;

    public CallbackUrlValidator(@Value("${app.callback.allow-http-dev:false}") boolean allowHttpDev) {
        this.allowHttpDev = allowHttpDev;
    }

    public URI validate(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new DomainException(ErrorCode.INVALID_CALLBACK_URL, "Callback URL cannot be blank");
        }
        URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException ex) {
            throw new DomainException(ErrorCode.INVALID_CALLBACK_URL, "Malformed callback URL");
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        boolean schemeAllowed = "https".equals(scheme) || (allowHttpDev && "http".equals(scheme));
        if (!schemeAllowed) {
            throw new DomainException(ErrorCode.INVALID_CALLBACK_URL, "Callback URL must use https");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new DomainException(ErrorCode.INVALID_CALLBACK_URL, "Callback URL must contain a valid host");
        }
        if (uri.getUserInfo() != null) {
            throw new DomainException(ErrorCode.INVALID_CALLBACK_URL, "Callback URL must not contain credentials");
        }

        try {
            for (InetAddress addr : InetAddress.getAllByName(uri.getHost())) {
                if (isBlockedAddress(addr)) {
                    throw new DomainException(ErrorCode.INVALID_CALLBACK_URL,
                            "Callback URL resolves to a restricted private or loopback network");
                }
            }
        } catch (UnknownHostException ex) {
            throw new DomainException(ErrorCode.INVALID_CALLBACK_URL, "Callback host could not be resolved");
        }
        return uri;
    }

    private static boolean isBlockedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress() || addr.isLoopbackAddress() || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress() || addr.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = addr.getAddress();
        // Block IPv6 Unique Local Addresses (fc00::/7) and IPv4 CGNAT (100.64.0.0/10)
        if (bytes.length == 16 && (bytes[0] & 0xFE) == 0xFC) {
            return true;
        }
        return bytes.length == 4 && (bytes[0] & 0xFF) == 100 && ((bytes[1] & 0xC0) == 64);
    }
}
