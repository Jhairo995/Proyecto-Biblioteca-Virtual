// Arranque de cada pantalla.
// Los paneles (administración y escritor) cambian de pantalla sin recargar la página (js/panel.js). Por eso cada script
// registra aquí su función de inicio: se ejecuta al cargar la página y otra vez cada vez que llega una pantalla nueva.
// Mientras panel.js cambia de pantalla (navegando = true) un script recién descargado solo se registra: panel.js avisa
// con el evento "cl:pagina" cuando el contenido nuevo ya está en su lugar.
window.CodeLibrary = window.CodeLibrary || {};
window.CodeLibrary.navegando = false;

window.CodeLibrary.alCargar = (iniciar) => {
    const ejecutar = () => iniciar(document);
    if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", ejecutar);
    } else if (!window.CodeLibrary.navegando) {
        ejecutar();
    }
    document.addEventListener("cl:pagina", ejecutar);
};
