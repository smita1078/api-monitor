package com.apimonitor.starter.interceptor;

import com.apimonitor.core.collector.MetricCollector;
import com.apimonitor.core.model.RequestMetric;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.time.Instant;

/**
 * The single integration point that makes "zero code changes" true: a
 * {@link HandlerInterceptor} registered automatically by
 * {@code ApiMonitorWebConfigurer} that wraps every matched request, times
 * it, and hands a {@link RequestMetric} to the {@link MetricCollector}.
 *
 * <h2>preHandle/afterCompletion, not a Filter</h2>
 * A {@code jakarta.servlet.Filter} would also work, but {@code HandlerInterceptor}
 * is preferred here because {@link #afterCompletion} runs after Spring MVC
 * has already resolved the matched {@code @RequestMapping} pattern. That
 * means the captured endpoint is the normalized template
 * (e.g. {@code /users/{id}}) rather than the raw path
 * (e.g. {@code /users/42}) -- which is what makes per-endpoint aggregation
 * in the dashboard meaningful instead of fragmenting metrics by every
 * distinct ID that was ever requested.
 *
 * <h2>Why timing lives in a ThreadLocal-free attribute, not a field</h2>
 * This interceptor instance is a singleton shared across all concurrent
 * requests (Spring registers one instance, not one per request). Storing
 * the start time as an instance field would be a classic concurrency bug --
 * one thread's start time overwriting another's. Instead, the start time is
 * stashed on the {@link HttpServletRequest} itself via
 * {@code setAttribute}, which is request-scoped by definition and therefore
 * inherently thread-safe with no additional synchronization needed.
 */
public class ApiMonitorInterceptor implements HandlerInterceptor {

    private static final String START_TIME_ATTRIBUTE = "com.apimonitor.startTime";

    private final MetricCollector metricCollector;

    public ApiMonitorInterceptor(MetricCollector metricCollector) {
        this.metricCollector = metricCollector;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute(START_TIME_ATTRIBUTE, System.currentTimeMillis());
        return true; // never block the request -- monitoring must be transparent
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        Object startAttr = request.getAttribute(START_TIME_ATTRIBUTE);
        if (startAttr == null) {
            // preHandle didn't run for this request for some reason (e.g. another
            // interceptor short-circuited the chain) -- nothing to measure, bail out
            // rather than recording a bogus duration.
            return;
        }

        long startTime = (long) startAttr;
        long duration = System.currentTimeMillis() - startTime;
        String endpoint = resolveEndpoint(request);

        RequestMetric metric = new RequestMetric(
                endpoint,
                request.getMethod(),
                response.getStatus(),
                duration,
                Instant.now()
        );

        metricCollector.record(metric);
    }

    /**
     * Resolves the normalized endpoint template. Spring MVC stores the
     * matched path pattern under {@link HandlerMapping#BEST_MATCHING_PATTERN_ATTRIBUTE}
     * once handler mapping completes; we prefer that over the raw
     * {@code getRequestURI()} so {@code /users/42} and {@code /users/57}
     * aggregate as the same endpoint {@code /users/{id}}. Falls back to the
     * raw URI if, for any reason, the pattern attribute isn't present
     * (e.g. a 404 with no matched handler).
     */
    private String resolveEndpoint(HttpServletRequest request) {
        Object pathPatternAttr = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (pathPatternAttr != null) {
            return pathPatternAttr.toString();
        }
        return request.getRequestURI();
    }
}
