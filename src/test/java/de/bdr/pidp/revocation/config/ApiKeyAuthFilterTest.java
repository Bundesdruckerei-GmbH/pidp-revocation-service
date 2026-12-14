/*
 * Copyright 2024-2026 Bundesdruckerei GmbH
 * For the license see the accompanying file LICENSE.MD.
 */
package de.bdr.pidp.revocation.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;

import static org.mockito.Mockito.anyInt;
import static org.mockito.Mockito.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiKeyAuthFilterTest {

    private static final String DEFAULT_API_KEY = "default-key";
    private static final String INTERNAL_API_KEY = "internal-key";
    public static final String PUBLIC_PATH = "/api/public";
    private static final String INTERNAL_PATH_PREFIX = "/internal";
    public static final int DEFAULT_API_PORT = 8080;
    private static final int INTERNAL_API_PORT = 8081;

    private final ApiKeyAuthFilter filter = new ApiKeyAuthFilter(
        new ApiKeysConfig(DEFAULT_API_KEY, new InternalApiKeyConfig(INTERNAL_API_KEY, INTERNAL_PATH_PREFIX, INTERNAL_API_PORT)));

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain chain;

    @Test
    void doFilter_withValidDefaultApiKey_shouldContinueChain() throws IOException, ServletException {
        when(request.getHeader("X-Api-Key")).thenReturn(DEFAULT_API_KEY);
        when(request.getRequestURI()).thenReturn(PUBLIC_PATH);
        when(request.getLocalPort()).thenReturn(DEFAULT_API_PORT);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(anyInt(), anyString());
    }

    @Test
    void doFilter_withValidInternalApiKeyAndCorrectPortAndPath_shouldContinueChain() throws IOException, ServletException {
        when(request.getHeader("X-Api-Key")).thenReturn(INTERNAL_API_KEY);
        when(request.getRequestURI()).thenReturn(INTERNAL_PATH_PREFIX + "/test");
        when(request.getLocalPort()).thenReturn(INTERNAL_API_PORT);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(anyInt(), anyString());
    }

    @Test
    void doFilter_withValidInternalApiKeyButWrongPort_shouldReturnUnauthorized() throws IOException, ServletException {
        when(request.getHeader("X-Api-Key")).thenReturn(INTERNAL_API_KEY);
        when(request.getRequestURI()).thenReturn(INTERNAL_PATH_PREFIX + "/test");
        when(request.getLocalPort()).thenReturn(DEFAULT_API_PORT); // Wrong port

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(request, response);
        verify(response).sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
    }

    @Test
    void doFilter_withValidInternalApiKeyButWrongPath_shouldReturnUnauthorized() throws IOException, ServletException {
        // If it's not an internal path, it's treated as a default API request
        // and therefore needs the expectedApiKey
        when(request.getHeader("X-Api-Key")).thenReturn(INTERNAL_API_KEY);
        when(request.getRequestURI()).thenReturn(PUBLIC_PATH);
        when(request.getLocalPort()).thenReturn(INTERNAL_API_PORT);

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(request, response);
        verify(response).sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
    }

    @Test
    void doFilter_withInvalidApiKey_shouldReturnUnauthorized() throws IOException, ServletException {
        when(request.getHeader("X-Api-Key")).thenReturn("wrong-key");
        when(request.getRequestURI()).thenReturn(PUBLIC_PATH);
        when(request.getLocalPort()).thenReturn(DEFAULT_API_PORT);

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(request, response);
        verify(response).sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
    }

    @Test
    void doFilter_withMissingApiKey_shouldReturnUnauthorized() throws IOException, ServletException {
        when(request.getHeader("X-Api-Key")).thenReturn(null);
        when(request.getRequestURI()).thenReturn(PUBLIC_PATH);
        when(request.getLocalPort()).thenReturn(DEFAULT_API_PORT);

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(request, response);
        verify(response).sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
    }

    @Test
    void doFilter_withInternalApiKeyOnInternalPathButWrongKey_shouldReturnUnauthorized() throws IOException, ServletException {
        when(request.getHeader("X-Api-Key")).thenReturn("wrong-internal-key");
        when(request.getRequestURI()).thenReturn(INTERNAL_PATH_PREFIX + "/test");
        when(request.getLocalPort()).thenReturn(INTERNAL_API_PORT);

        filter.doFilter(request, response, chain);

        verify(chain, never()).doFilter(request, response);
        verify(response).sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
    }
}
