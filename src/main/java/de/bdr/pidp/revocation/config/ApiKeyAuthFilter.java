/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.config;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NullMarked;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

@NullMarked
public class ApiKeyAuthFilter implements Filter {

    private static final String API_KEY_HEADER = "X-Api-Key";

    private final String defaultApiKey;
    private final InternalApiKeyConfig internalApiKeyConfig;

    public ApiKeyAuthFilter(ApiKeysConfig apiKeysConfig) {
        this.defaultApiKey = apiKeysConfig.defaultApiKey();
        this.internalApiKeyConfig = apiKeysConfig.internal();
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        var httpRequest = (HttpServletRequest) request;
        var apiKey = httpRequest.getHeader(API_KEY_HEADER);
        var port = httpRequest.getLocalPort();

        var requestURI = URLDecoder.decode(httpRequest.getRequestURI(), StandardCharsets.UTF_8);
        var isInternalAPI = requestURI.startsWith(internalApiKeyConfig.pathPrefix());
        var isInternalAPIRequest = isInternalAPI && Objects.equals(internalApiKeyConfig.apiKey(), apiKey) && internalApiKeyConfig.port() == port;
        var isDefaultAPIRequest = !isInternalAPI && Objects.equals(defaultApiKey, apiKey);

        if (isInternalAPIRequest || isDefaultAPIRequest) {
            chain.doFilter(request, response);
        } else {
            var httpResponse = (HttpServletResponse) response;
            httpResponse.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
        }
    }
}
