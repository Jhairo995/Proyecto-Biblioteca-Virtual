// Comportamiento del panel del escritor: vista previa del libro al publicar y ayuda para crear metas.
// Se ejecuta al cargar la página y con cada pantalla nueva del panel (ver js/pagina.js).
CodeLibrary.alCargar(() => {

    // ==========================================
    // VISTA PREVIA DEL LIBRO (pantalla Publicar)
    // ==========================================
    const vistaPrevia = document.getElementById("vistaPreviaLibro");
    if (vistaPrevia) {
        const portada = vistaPrevia.querySelector("[data-preview-portada]");
        const titulo = vistaPrevia.querySelector("[data-preview-titulo]");
        const categoria = vistaPrevia.querySelector("[data-preview-categoria]");
        const descripcion = vistaPrevia.querySelector("[data-preview-descripcion]");
        const premium = vistaPrevia.querySelector("[data-preview-premium]");
        const campoTitulo = document.getElementById("titulo");
        const campoDescripcion = document.getElementById("descripcion");
        const campoCategoria = document.getElementById("categoria");

        const actualizar = () => {
            titulo.textContent = campoTitulo.value.trim() || "Tu título aquí";
            descripcion.textContent = campoDescripcion.value.trim() || "La descripción aparecerá aquí.";
            const opcion = campoCategoria.selectedOptions[0];
            const elegida = opcion && opcion.value;
            categoria.textContent = elegida ? opcion.textContent : "Categoría";
            portada.className = "book-cover " + (elegida && opcion.dataset.clase ? opcion.dataset.clase : "cover-cyan");
            const esPremium = document.getElementById("accesoPremium").checked;
            premium.classList.toggle("d-none", !esPremium);
        };

        [campoTitulo, campoDescripcion].forEach((campo) => campo.addEventListener("input", actualizar));
        campoCategoria.addEventListener("change", actualizar);
        document.querySelectorAll("input[name=nivelAcceso]").forEach((opcion) => opcion.addEventListener("change", actualizar));
        actualizar();
    }

    // ==========================================
    // NUEVA META: valor actual y sugerencia
    // ==========================================
    const formMeta = document.getElementById("formMeta");
    if (formMeta) {
        const tipo = document.getElementById("tipo");
        const objetivo = document.getElementById("objetivo");
        const ayuda = document.getElementById("ayudaTipo");
        const botonSugerencia = document.getElementById("usarSugerencia");

        const actualizar = () => {
            const opcion = tipo.selectedOptions[0];
            if (!opcion || !opcion.value) {
                ayuda.textContent = "Elige un indicador para ver tu valor actual.";
                botonSugerencia.classList.add("d-none");
                objetivo.min = 1;
                return;
            }
            const actual = Number(opcion.dataset.actual || 0);
            const sugerido = opcion.dataset.sugerido;
            ayuda.textContent = `Hoy tienes ${actual} ${opcion.dataset.unidad}. El objetivo debe ser mayor.`;
            objetivo.min = actual + 1;
            botonSugerencia.querySelector("span").textContent = `Usar sugerencia: ${sugerido}`;
            botonSugerencia.classList.remove("d-none");
            botonSugerencia.onclick = () => {
                objetivo.value = sugerido;
                objetivo.dispatchEvent(new Event("input"));
            };
        };

        tipo.addEventListener("change", actualizar);
        actualizar();
    }
});
