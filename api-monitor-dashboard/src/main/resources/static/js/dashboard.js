/**
 * Dashboard frontend logic. Deliberately plain JS with the native fetch
 * API and Chart.js -- no build step, no bundler, no framework. For a
 * dashboard this size, that's not a compromise; pulling in a SPA framework
 * here would be solving a problem this project doesn't have at the cost of
 * a much larger thing to explain in an interview ("why React for four
 * cards and three charts" is a fair question to expect back).
 */

const POLL_INTERVAL_MS = 5000;

let volumeChart, latencyChart, errorRateChart;
let windowHours = 1;

function windowRange() {
    const to = new Date();
    const from = new Date(to.getTime() - windowHours * 60 * 60 * 1000);
    return { from: from.toISOString(), to: to.toISOString() };
}

function bucketForWindow() {
    // Coarser buckets for longer windows keep the chart readable instead
    // of plotting thousands of per-minute points across a 24-hour span.
    if (windowHours <= 1) return "minute";
    if (windowHours <= 6) return "minute";
    return "hour";
}

async function fetchJson(url) {
    const response = await fetch(url);
    if (!response.ok) {
        throw new Error(`Request to ${url} failed with status ${response.status}`);
    }
    return response.json();
}

function formatMillis(ms) {
    if (ms >= 1000) {
        return (ms / 1000).toFixed(2) + " s";
    }
    return Math.round(ms) + " ms";
}

function setCardStatus(elementId, value, warningThreshold, criticalThreshold) {
    const el = document.getElementById(elementId);
    el.classList.remove("status-warning", "status-critical");
    if (value >= criticalThreshold) {
        el.classList.add("status-critical");
    } else if (value >= warningThreshold) {
        el.classList.add("status-warning");
    }
}

async function refreshSummary() {
    const { from, to } = windowRange();
    const summary = await fetchJson(`/api/analytics/summary?from=${from}&to=${to}`);

    document.getElementById("card-total-requests").textContent = summary.totalRequests.toLocaleString();
    document.getElementById("card-avg-latency").textContent = formatMillis(summary.averageLatencyMs);
    document.getElementById("card-p95-latency").textContent = formatMillis(summary.p95LatencyMs);
    document.getElementById("card-error-rate").textContent = summary.errorRatePercent.toFixed(1) + "%";

    setCardStatus("card-p95-latency", summary.p95LatencyMs, 500, 2000);
    setCardStatus("card-error-rate", summary.errorRatePercent, 5, 20);
}

function buildLineChart(canvasId, label, color) {
    const ctx = document.getElementById(canvasId).getContext("2d");
    return new Chart(ctx, {
        type: "line",
        data: {
            labels: [],
            datasets: [{
                label,
                data: [],
                borderColor: color,
                backgroundColor: color + "22",
                fill: true,
                tension: 0.3,
                pointRadius: 0,
                borderWidth: 2
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            animation: { duration: 300 },
            scales: {
                x: { ticks: { color: "#8b949e", maxTicksLimit: 6 }, grid: { color: "#2a313c" } },
                y: { ticks: { color: "#8b949e" }, grid: { color: "#2a313c" }, beginAtZero: true }
            },
            plugins: { legend: { display: false } }
        }
    });
}

function formatTimeLabel(isoString) {
    const date = new Date(isoString);
    return date.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" });
}

async function refreshCharts() {
    const { from, to } = windowRange();
    const bucket = bucketForWindow();

    const [volume, latency, errorRate] = await Promise.all([
        fetchJson(`/api/analytics/trends/request-volume?from=${from}&to=${to}&bucket=${bucket}`),
        fetchJson(`/api/analytics/trends/latency?from=${from}&to=${to}&bucket=${bucket}`),
        fetchJson(`/api/analytics/trends/error-rate?from=${from}&to=${to}&bucket=${bucket}`)
    ]);

    updateChart(volumeChart, volume);
    updateChart(latencyChart, latency);
    updateChart(errorRateChart, errorRate);
}

function updateChart(chart, points) {
    chart.data.labels = points.map(p => formatTimeLabel(p.timestamp));
    chart.data.datasets[0].data = points.map(p => p.value);
    chart.update();
}

async function refreshSlowEndpointsTable() {
    const { from, to } = windowRange();
    const endpoints = await fetchJson(`/api/analytics/endpoints/slowest?from=${from}&to=${to}&limit=10`);
    const tbody = document.getElementById("table-slow-endpoints");

    if (endpoints.length === 0) {
        tbody.innerHTML = `<tr><td colspan="6" class="empty-state">No traffic in this window</td></tr>`;
        return;
    }

    tbody.innerHTML = endpoints.map(e => `
        <tr>
            <td class="endpoint-cell">${escapeHtml(e.endpoint)}</td>
            <td>${escapeHtml(e.httpMethod)}</td>
            <td>${e.totalRequests.toLocaleString()}</td>
            <td>${e.averageLatencyMs.toFixed(0)}</td>
            <td>${e.p95LatencyMs}</td>
            <td>${e.p99LatencyMs}</td>
        </tr>
    `).join("");
}

async function refreshAlertsTable() {
    const alerts = await fetchJson(`/api/alerts?page=0&size=10`);
    const tbody = document.getElementById("table-alerts");

    if (alerts.content.length === 0) {
        tbody.innerHTML = `<tr><td colspan="5" class="empty-state">No alerts triggered</td></tr>`;
        return;
    }

    tbody.innerHTML = alerts.content.map(a => `
        <tr>
            <td><span class="severity-badge ${a.severity.toLowerCase()}">${escapeHtml(a.severity)}</span></td>
            <td class="endpoint-cell">${escapeHtml(a.httpMethod)} ${escapeHtml(a.endpoint)}</td>
            <td>${escapeHtml(a.type)}</td>
            <td>${escapeHtml(a.message)}</td>
            <td>${formatTimeLabel(a.triggeredAt)}</td>
        </tr>
    `).join("");
}

function escapeHtml(str) {
    const div = document.createElement("div");
    div.textContent = str;
    return div.innerHTML;
}

async function refreshAll() {
    const indicator = document.getElementById("refresh-indicator");
    try {
        await Promise.all([
            refreshSummary(),
            refreshCharts(),
            refreshSlowEndpointsTable(),
            refreshAlertsTable()
        ]);
        indicator.textContent = "●  live";
        indicator.style.color = "var(--good)";
    } catch (err) {
        console.error("Dashboard refresh failed:", err);
        indicator.textContent = "●  refresh failed";
        indicator.style.color = "var(--critical)";
    }
}

function init() {
    if (typeof Chart === "undefined") {
        initRetryCount = (initRetryCount || 0) + 1;
        if (initRetryCount > 20) {
            document.querySelector("main").innerHTML =
                '<div class="empty-state" style="padding:60px 0;font-size:15px;">' +
                'Could not load the Chart.js library from either CDN. ' +
                'Check your network connection or browser console for details.' +
                '</div>';
            return;
        }
        setTimeout(init, 200);
        return;
    }

    volumeChart = buildLineChart("chart-volume", "Requests", "#58a6ff");
    latencyChart = buildLineChart("chart-latency", "Avg Latency (ms)", "#d29922");
    errorRateChart = buildLineChart("chart-error-rate", "Error Rate (%)", "#f85149");

    document.getElementById("window-select").addEventListener("change", (e) => {
        windowHours = parseInt(e.target.value, 10);
        refreshAll();
    });

    refreshAll();
    setInterval(refreshAll, POLL_INTERVAL_MS);
}

let initRetryCount = 0;
document.addEventListener("DOMContentLoaded", init);
