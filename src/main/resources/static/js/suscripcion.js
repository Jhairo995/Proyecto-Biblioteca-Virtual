// Checkout de Premium (pago simulado): resumen en vivo según los meses, formato de la tarjeta y pantalla de "procesando".
// La validación real (Luhn, vencimiento, CVV, precio) la hace el servidor; aquí solo se adelantan los errores.
// Se ejecuta al cargar la página y, dentro del estudio del escritor, con cada pantalla nueva (ver js/pagina.js).
CodeLibrary.alCargar(() => {

    // Comprobante: botón para imprimir
    document.querySelectorAll("[data-imprimir]").forEach((boton) => boton.addEventListener("click", () => window.print()));

    const formulario = document.getElementById("formPago");
    if (!formulario) {
        return;
    }

    const soles = (valor) => "S/ " + Number(valor).toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 });

    // ---------- Duración y resumen ----------
    const selectorMeses = document.getElementById("meses");
    const chips = formulario.querySelectorAll(".duracion-chips [data-meses]");
    const escribir = (clave, texto) => document.querySelectorAll(`[data-r="${clave}"]`).forEach((el) => { el.textContent = texto; });

    const actualizarResumen = () => {
        const opcion = selectorMeses.selectedOptions[0];
        if (!opcion) {
            return;
        }
        const meses = Number(opcion.value);
        const datos = opcion.dataset;
        const descuento = Number(datos.descuento);
        escribir("meses-texto", meses === 1 ? "Suscripción por 1 mes" : `Suscripción por ${meses} meses`);
        escribir("descuento", descuento > 0 ? `−${descuento}%` : "Sin descuento");
        escribir("mensual", soles(datos.mensual));
        escribir("meses", `× ${meses}`);
        escribir("ahorro", soles(datos.ahorro));
        escribir("total", soles(datos.total));
        escribir("inicio", datos.inicio);
        escribir("fin", datos.fin);
        document.querySelectorAll('[data-r-fila="ahorro"]').forEach((el) => el.classList.toggle("d-none", descuento === 0));
        chips.forEach((chip) => {
            const activo = Number(chip.dataset.meses) === meses;
            chip.classList.toggle("activo", activo);
            chip.setAttribute("aria-pressed", activo);
        });
    };

    const elegirMeses = (meses) => {
        const maximo = selectorMeses.options.length;
        selectorMeses.value = String(Math.min(maximo, Math.max(1, meses)));
        actualizarResumen();
    };

    selectorMeses.addEventListener("change", actualizarResumen);
    chips.forEach((chip) => chip.addEventListener("click", () => elegirMeses(Number(chip.dataset.meses))));
    formulario.querySelectorAll("[data-paso]").forEach((boton) => boton.addEventListener("click", () =>
        elegirMeses(Number(selectorMeses.value) + Number(boton.dataset.paso))));
    actualizarResumen();

    // ---------- Tarjeta ----------
    const titular = document.getElementById("titular");
    const numero = document.getElementById("numeroTarjeta");
    const vencimiento = document.getElementById("vencimiento");
    const cvv = document.getElementById("cvv");
    const vista = (clave) => document.querySelector(`[data-vista="${clave}"]`);

    const marcaDe = (digitos) => {
        if (/^3[47]/.test(digitos)) return "American Express";
        if (/^4/.test(digitos)) return "Visa";
        if (/^(5[1-5]|2(2[2-9]|[3-6]\d|7[01]|720))/.test(digitos)) return "Mastercard";
        return "";
    };

    const pasaLuhn = (digitos) => {
        let suma = 0;
        let duplicar = false;
        for (let i = digitos.length - 1; i >= 0; i--) {
            let d = Number(digitos[i]);
            if (duplicar) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            suma += d;
            duplicar = !duplicar;
        }
        return suma % 10 === 0;
    };

    // 4-4-4-4 (Amex: 4-6-5), como aparece impreso en la tarjeta
    const agrupar = (digitos, marca) => {
        const grupos = marca === "American Express" ? [4, 6, 5] : [4, 4, 4, 4, 3];
        const partes = [];
        let inicio = 0;
        for (const largo of grupos) {
            if (inicio >= digitos.length) break;
            partes.push(digitos.slice(inicio, inicio + largo));
            inicio += largo;
        }
        return partes.join(" ");
    };

    const actualizarNumero = () => {
        const digitos = numero.value.replace(/\D/g, "").slice(0, 19);
        const marca = marcaDe(digitos);
        numero.value = agrupar(digitos, marca);
        vista("marca").textContent = marca || "Tarjeta";
        vista("numero").textContent = digitos ? agrupar(digitos.padEnd(16, "•"), marca) : "•••• •••• •••• ••••";
        cvv.maxLength = marca === "American Express" ? 4 : 3;
        const valido = digitos.length >= 13 && pasaLuhn(digitos) && marca !== "";
        numero.setCustomValidity(!digitos || valido ? "" : "Número de tarjeta no válido.");
    };

    const actualizarVencimiento = (evento) => {
        let digitos = vencimiento.value.replace(/\D/g, "").slice(0, 4);
        if (digitos.length === 1 && Number(digitos) > 1) {
            digitos = "0" + digitos;
        }
        const borrando = evento && evento.inputType && evento.inputType.startsWith("delete");
        vencimiento.value = digitos.length >= 3 || (digitos.length === 2 && !borrando)
            ? digitos.slice(0, 2) + "/" + digitos.slice(2) : digitos;
        vista("vencimiento").textContent = vencimiento.value || "MM/AA";
    };

    titular.addEventListener("input", () => { vista("titular").textContent = titular.value.trim().toUpperCase() || "NOMBRE APELLIDO"; });
    numero.addEventListener("input", actualizarNumero);
    vencimiento.addEventListener("input", actualizarVencimiento);
    cvv.addEventListener("input", () => { cvv.value = cvv.value.replace(/\D/g, ""); });
    titular.dispatchEvent(new Event("input"));
    actualizarNumero();
    actualizarVencimiento();

    // Rellena la tarjeta de prueba aprobada con una fecha de vencimiento futura
    const botonPrueba = document.querySelector("[data-tarjeta-prueba]");
    if (botonPrueba) {
        botonPrueba.addEventListener("click", () => {
            const fecha = new Date();
            numero.value = botonPrueba.dataset.numero;
            vencimiento.value = String(fecha.getMonth() + 1).padStart(2, "0") + "/" + String((fecha.getFullYear() + 3) % 100).padStart(2, "0");
            cvv.value = "123";
            [numero, vencimiento, cvv].forEach((campo) => {
                campo.classList.remove("is-invalid");
                campo.dispatchEvent(new Event("input"));
            });
            if (!titular.value.trim()) {
                titular.focus();
            }
        });
    }

    // Al corregir un campo marcado por el servidor se quita la marca de error
    formulario.querySelectorAll(".is-invalid").forEach((campo) => {
        campo.addEventListener("input", () => campo.classList.remove("is-invalid"), { once: true });
        campo.addEventListener("change", () => campo.classList.remove("is-invalid"), { once: true });
    });

    // ---------- Envío: valida, muestra "procesando" y luego envía ----------
    const procesando = document.getElementById("pagoProcesando");
    let enviando = false;
    formulario.addEventListener("submit", (evento) => {
        if (enviando) {
            return;
        }
        evento.preventDefault();
        if (!formulario.checkValidity()) {
            formulario.classList.add("was-validated");
            const primero = formulario.querySelector(":invalid");
            if (primero) {
                primero.focus();
            }
            return;
        }
        enviando = true;
        formulario.querySelector(".btn-pagar").disabled = true;
        procesando.hidden = false;
        const espera = window.matchMedia("(prefers-reduced-motion: reduce)").matches ? 300 : 1800;
        // requestSubmit (no submit) vuelve a lanzar el evento: en el estudio lo envía panel.js sin recargar la página
        setTimeout(() => formulario.requestSubmit(), espera);
    });
});
