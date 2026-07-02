package com.apimonitor.starter.interceptor;

import com.apimonitor.core.collector.MetricCollector;
import com.apimonitor.core.model.RequestMetric;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.HandlerMapping;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApiMonitorInterceptorTest {

    @Mock
    private MetricCollector metricCollector;
    @Mock
    private HttpServletRequest request;
    @Mock
    private HttpServletResponse response;

    private ApiMonitorInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new ApiMonitorInterceptor(metricCollector);
    }

    @Test
    void preHandle_alwaysReturnsTrue_neverBlocksTheRequest() {
        boolean result = interceptor.preHandle(request, response, new Object());
        assertTrue(result);
    }

    @Test
    void preHandle_stashesStartTimeAsRequestAttribute() {
        interceptor.preHandle(request, response, new Object());
        verify(request).setAttribute(eq("com.apimonitor.startTime"), any(Long.class));
    }

    @Test
    void afterCompletion_withNoStartTimeAttribute_recordsNothing() {
        when(request.getAttribute("com.apimonitor.startTime")).thenReturn(null);

        interceptor.afterCompletion(request, response, new Object(), null);

        verify(metricCollector, never()).record(any());
    }

    @Test
    void afterCompletion_usesNormalizedPathPattern_whenAvailable() {
        when(request.getAttribute("com.apimonitor.startTime")).thenReturn(System.currentTimeMillis() - 42);
        when(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)).thenReturn("/users/{id}");
        when(request.getMethod()).thenReturn("GET");
        when(response.getStatus()).thenReturn(200);

        interceptor.afterCompletion(request, response, new Object(), null);

        ArgumentCaptor<RequestMetric> captor = ArgumentCaptor.forClass(RequestMetric.class);
        verify(metricCollector).record(captor.capture());
        assertEquals("/users/{id}", captor.getValue().endpoint());
        assertEquals("GET", captor.getValue().httpMethod());
        assertEquals(200, captor.getValue().statusCode());
    }

    @Test
    void afterCompletion_fallsBackToRawUri_whenNoPatternAttribute() {
        when(request.getAttribute("com.apimonitor.startTime")).thenReturn(System.currentTimeMillis() - 10);
        when(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)).thenReturn(null);
        when(request.getRequestURI()).thenReturn("/users/42");
        when(request.getMethod()).thenReturn("GET");
        when(response.getStatus()).thenReturn(200);

        interceptor.afterCompletion(request, response, new Object(), null);

        ArgumentCaptor<RequestMetric> captor = ArgumentCaptor.forClass(RequestMetric.class);
        verify(metricCollector).record(captor.capture());
        assertEquals("/users/42", captor.getValue().endpoint());
    }

    @Test
    void afterCompletion_capturesNonZeroDuration() throws InterruptedException {
        long start = System.currentTimeMillis();
        Thread.sleep(15);
        when(request.getAttribute("com.apimonitor.startTime")).thenReturn(start);
        when(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)).thenReturn("/slow");
        when(request.getMethod()).thenReturn("GET");
        when(response.getStatus()).thenReturn(200);

        interceptor.afterCompletion(request, response, new Object(), null);

        ArgumentCaptor<RequestMetric> captor = ArgumentCaptor.forClass(RequestMetric.class);
        verify(metricCollector).record(captor.capture());
        assertTrue(captor.getValue().durationMillis() >= 15);
    }

    @Test
    void afterCompletion_capturesErrorStatusCode() {
        when(request.getAttribute("com.apimonitor.startTime")).thenReturn(System.currentTimeMillis());
        when(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)).thenReturn("/error");
        when(request.getMethod()).thenReturn("GET");
        when(response.getStatus()).thenReturn(500);

        interceptor.afterCompletion(request, response, new Object(), null);

        ArgumentCaptor<RequestMetric> captor = ArgumentCaptor.forClass(RequestMetric.class);
        verify(metricCollector).record(captor.capture());
        assertTrue(captor.getValue().isServerError());
    }
}
