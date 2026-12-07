// Gráficos de las estadísticas (Chart.js). Cada <canvas data-grafico="..."> trae sus datos en atributos data-*:
//   actividad: data-etiquetas (días separados por "|") y data-vistas / data-descargas / data-guardados (números separados por ",")
//   barras:    data-etiquetas, data-valores y data-nombre (una sola serie)
// Se ejecuta al cargar la página y con cada pantalla nueva del panel (ver js/pagina.js); un lienzo que ya tiene
// gráfico no se vuelve a dibujar.
CodeLibrary.alCargar(() => {
    if (typeof Chart === "undefined") {
        return;
    }

    // Colores fijos por serie: la misma serie se ve igual en todos los gráficos
    const SERIES = [
        { clave: "vistas", nombre: "Visitas", color: "#257de0" },
        { clave: "descargas", nombre: "Descargas", color: "#f47230" },
        { clave: "guardados", nombre: "Guardados", color: "#00b894" }
    ];
    const TINTA_SECUNDARIA = "#666666";
    const REJILLA = "#e7e7e7";
    const EJE = "#c2c2c2";
    const sinAnimacion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

    Chart.defaults.font.family = '"Inter", system-ui, sans-serif';
    Chart.defaults.font.size = 12;
    Chart.defaults.color = TINTA_SECUNDARIA;

    const numeros = (texto) => (texto || "").split(",").filter((valor) => valor !== "").map(Number);
    const etiquetas = (texto) => (texto || "").split("|");

    const tooltip = {
        backgroundColor: "#0d1b2a",
        titleColor: "#ffffff",
        bodyColor: "#e6ecf5",
        padding: 10,
        cornerRadius: 10,
        boxPadding: 4,
        usePointStyle: true
    };

    // Línea vertical que sigue al cursor en los gráficos de líneas
    const lineaGuia = {
        id: "lineaGuia",
        afterDatasetsDraw(chart) {
            const activos = chart.tooltip ? chart.tooltip.getActiveElements() : [];
            if (!activos.length) {
                return;
            }
            const { ctx, chartArea } = chart;
            const x = activos[0].element.x;
            ctx.save();
            ctx.strokeStyle = EJE;
            ctx.lineWidth = 1;
            ctx.beginPath();
            ctx.moveTo(x, chartArea.top);
            ctx.lineTo(x, chartArea.bottom);
            ctx.stroke();
            ctx.restore();
        }
    };

    const ejeY = {
        beginAtZero: true,
        grid: { color: REJILLA },
        border: { display: false },
        ticks: { precision: 0, maxTicksLimit: 5 }
    };

    const sinGrafico = (canvas) => !Chart.getChart(canvas);

    document.querySelectorAll("canvas[data-grafico='actividad']").forEach((canvas) => {
        if (!sinGrafico(canvas)) {
            return;
        }
        const series = SERIES.filter((serie) => canvas.dataset[serie.clave] !== undefined);
        new Chart(canvas, {
            type: "line",
            data: {
                labels: etiquetas(canvas.dataset.etiquetas),
                datasets: series.map((serie) => ({
                    label: serie.nombre,
                    data: numeros(canvas.dataset[serie.clave]),
                    borderColor: serie.color,
                    backgroundColor: serie.color,
                    borderWidth: 2,
                    tension: 0.3,
                    pointRadius: 0,
                    pointHoverRadius: 5,
                    pointHitRadius: 14,
                    pointHoverBorderWidth: 2,
                    pointHoverBorderColor: "#ffffff"
                }))
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                animation: sinAnimacion ? false : { duration: 600 },
                interaction: { mode: "index", intersect: false },
                plugins: { legend: { display: false }, tooltip },
                scales: {
                    x: { grid: { display: false }, border: { color: EJE }, ticks: { maxTicksLimit: 8, maxRotation: 0 } },
                    y: ejeY
                }
            },
            plugins: [lineaGuia]
        });
    });

    document.querySelectorAll("canvas[data-grafico='barras']").forEach((canvas) => {
        if (!sinGrafico(canvas)) {
            return;
        }
        new Chart(canvas, {
            type: "bar",
            data: {
                labels: etiquetas(canvas.dataset.etiquetas),
                datasets: [{
                    label: canvas.dataset.nombre || "Total",
                    data: numeros(canvas.dataset.valores),
                    backgroundColor: SERIES[0].color,
                    hoverBackgroundColor: "#1b64be",
                    borderRadius: { topLeft: 4, topRight: 4 },
                    borderSkipped: "start",
                    maxBarThickness: 28
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                animation: sinAnimacion ? false : { duration: 600 },
                plugins: { legend: { display: false }, tooltip },
                scales: {
                    x: { grid: { display: false }, border: { color: EJE } },
                    y: ejeY
                }
            }
        });
    });
});
