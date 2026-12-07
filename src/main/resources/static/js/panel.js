// Paneles de administración y del escritor: cambio de pantalla sin recargar la página, con transiciones suaves,
// y botón hamburguesa para mostrar u ocultar el menú lateral.
//
// Navegación: al pulsar un enlace o enviar un formulario cuyo destino pertenece al mismo panel (data-prefijo del menú
// lateral), la página se pide con fetch y solo se reemplazan el título de la barra superior y el contenido
// (.admin-content); del menú se actualizan la pantalla activa y los contadores. El menú, la barra superior y el estado
// del menú (oculto o visible) se conservan. La dirección cambia con history.pushState: recargar, copiar el enlace y los
// botones Atrás/Adelante siguen funcionando. Si la respuesta no es una pantalla del mismo panel (inicio de sesión,
// error, sitio público) se navega de la forma normal. Los scripts de cada pantalla se registran con
// CodeLibrary.alCargar (js/pagina.js) y vuelven a ejecutarse con cada pantalla nueva.
(() => {
    "use strict";

    const menu = document.querySelector(".admin-sidebar[data-panel]");
    if (!menu) {
        return;
    }

    const raiz = document.documentElement;
    const escritorio = window.matchMedia("(min-width: 992px)");
    const sinMovimiento = window.matchMedia("(prefers-reduced-motion: reduce)");
    const CLAVE_MENU = "cl.menuOculto";
    const SUAVE = "cubic-bezier(0.2, 0.7, 0.2, 1)";

    const animar = (elemento, cuadros, opciones) =>
        elemento && elemento.animate && !sinMovimiento.matches ? elemento.animate(cuadros, opciones) : null;
    const terminada = (animacion) => (animacion ? animacion.finished.catch(() => undefined) : Promise.resolve());

    // ==========================================
    // MENÚ LATERAL: MOSTRAR / OCULTAR
    // En escritorio se oculta deslizándose (y se recuerda); en móvil es un panel que se abre encima del contenido
    // ==========================================
    const menuOculto = () => raiz.classList.contains("menu-oculto");

    const sincronizarBoton = () => {
        const abierto = escritorio.matches ? !menuOculto() : menu.classList.contains("show");
        document.querySelectorAll("[data-menu-toggle]").forEach((boton) => {
            boton.setAttribute("aria-expanded", String(abierto));
            boton.setAttribute("aria-label", abierto ? "Ocultar menú" : "Mostrar menú");
        });
    };

    const alternarMenu = () => {
        if (escritorio.matches) {
            const ocultar = !menuOculto();
            raiz.classList.toggle("menu-oculto", ocultar);
            try {
                localStorage.setItem(CLAVE_MENU, ocultar ? "1" : "0");
            } catch (e) {
                // Sin almacenamiento: el cambio dura hasta recargar
            }
        } else if (window.bootstrap) {
            bootstrap.Offcanvas.getOrCreateInstance(menu).toggle();
        }
        sincronizarBoton();
    };

    const cerrarMenuMovil = () => {
        if (!escritorio.matches && menu.classList.contains("show") && window.bootstrap) {
            bootstrap.Offcanvas.getOrCreateInstance(menu).hide();
        }
    };

    document.addEventListener("click", (evento) => {
        if (evento.target.closest("[data-menu-toggle]")) {
            evento.preventDefault();
            alternarMenu();
        }
    });
    menu.addEventListener("shown.bs.offcanvas", sincronizarBoton);
    menu.addEventListener("hidden.bs.offcanvas", sincronizarBoton);
    if (escritorio.addEventListener) {
        escritorio.addEventListener("change", sincronizarBoton);
    }
    sincronizarBoton();

    // ==========================================
    // NAVEGACIÓN SIN RECARGA
    // ==========================================
    const prefijo = (menu.dataset.prefijo || "").replace(/\/$/, "");
    if (!prefijo || !window.fetch || !window.DOMParser || !window.history.pushState) {
        return;
    }

    const sinHash = (direccion) => {
        const url = new URL(direccion, location.href);
        url.hash = "";
        return url.href;
    };

    // Pantallas del mismo panel; los PDF (ver archivo, descargar) se abren de la forma normal
    const esDelPanel = (url) => url.origin === location.origin
        && (url.pathname === prefijo || url.pathname.startsWith(prefijo + "/"))
        && !/\/(archivo|descargar)$/.test(url.pathname);

    const barra = document.createElement("div");
    barra.className = "panel-progreso";
    barra.setAttribute("aria-hidden", "true");
    document.body.appendChild(barra);

    const scriptsCargados = new Set(Array.from(document.scripts, (script) => script.src).filter(Boolean));
    let peticion = null;                       // AbortController de la navegación en curso
    let urlMostrada = sinHash(location.href);  // dirección de la pantalla que se ve ahora
    let temporizadorBarra = 0;

    // ---------- Barra de progreso ----------
    const iniciarProgreso = () => {
        clearTimeout(temporizadorBarra);
        barra.classList.remove("listo");
        void barra.offsetWidth; // reinicia la transición
        barra.classList.add("cargando");
        document.body.setAttribute("aria-busy", "true");
    };

    const terminarProgreso = () => {
        barra.classList.add("listo");
        document.body.removeAttribute("aria-busy");
        temporizadorBarra = setTimeout(() => barra.classList.remove("cargando", "listo"), 450);
    };

    // ---------- Desplazamiento ----------
    const desplazarA = (y) => {
        const anterior = raiz.style.scrollBehavior;
        raiz.style.scrollBehavior = "auto"; // sin el desplazamiento suave de Bootstrap
        window.scrollTo(0, y);
        raiz.style.scrollBehavior = anterior;
    };

    const guardarDesplazamiento = () => {
        history.replaceState({ ...(history.state || {}), cl: true, scroll: window.scrollY }, "");
    };

    // ---------- Transiciones ----------
    // suave: la pantalla se actualiza en su sitio (formulario enviado, filtro aplicado): solo se atenúa
    const animarSalida = (suave) => {
        const contenido = document.querySelector(".admin-content");
        const titulo = document.querySelector("[data-pjax='titulo']");
        if (suave) {
            return terminada(animar(contenido, [{ opacity: 0.55 }], { duration: 120, easing: "ease-out", fill: "forwards" }));
        }
        return Promise.all([
            terminada(animar(contenido, [{ opacity: 0, transform: "translateY(8px)" }],
                { duration: 160, easing: "cubic-bezier(0.4, 0, 1, 1)", fill: "forwards" })),
            terminada(animar(titulo, [{ opacity: 0, transform: "translateY(-4px)" }],
                { duration: 140, easing: "ease-in", fill: "forwards" }))
        ]);
    };

    const animarEntrada = (contenido, titulo, suave) => {
        if (suave) {
            animar(contenido, [{ opacity: 0.55 }, { opacity: 1 }], { duration: 220, easing: "ease-out" });
            return;
        }
        animar(titulo, [{ opacity: 0, transform: "translateY(6px)" }, { opacity: 1, transform: "none" }],
            { duration: 320, easing: SUAVE });
        // Los bloques entran uno tras otro, de arriba hacia abajo
        const bloques = Array.from(contenido.children).filter((bloque) => bloque.getBoundingClientRect().height > 0);
        if (!bloques.length) {
            animar(contenido, [{ opacity: 0 }, { opacity: 1 }], { duration: 260, easing: "ease-out" });
            return;
        }
        bloques.forEach((bloque, i) => {
            const orden = Math.min(i, 7);
            animar(bloque, [{ opacity: 0, transform: "translateY(14px)" }, { opacity: 1, transform: "none" }],
                { duration: 420, delay: orden * 45, easing: SUAVE, fill: "backwards" });
        });
    };

    const restaurarContenido = () => {
        document.querySelectorAll(".admin-content, [data-pjax='titulo']").forEach((elemento) => {
            if (elemento.getAnimations) {
                elemento.getAnimations().forEach((animacion) => animacion.cancel());
            }
        });
    };

    // ---------- Menú: pantalla activa y contadores ----------
    const marcarActivo = (enlace) => {
        if (!enlace.classList.contains("admin-nav-link")) {
            return;
        }
        menu.querySelectorAll(".admin-nav-link.active").forEach((otro) => {
            otro.classList.remove("active");
            otro.removeAttribute("aria-current");
        });
        enlace.classList.add("active");
        enlace.setAttribute("aria-current", "page");
    };

    const sincronizarMenu = (doc) => {
        const nuevoMenu = doc.querySelector(".admin-sidebar[data-panel]");
        const nuevos = new Map(Array.from(nuevoMenu.querySelectorAll("a[href]"), (a) => [a.getAttribute("href"), a]));
        menu.querySelectorAll("a[href]").forEach((enlace) => {
            const nuevo = nuevos.get(enlace.getAttribute("href"));
            if (!nuevo) {
                return;
            }
            if (enlace.className !== nuevo.className) {
                enlace.className = nuevo.className;
            }
            const actual = nuevo.getAttribute("aria-current");
            if (actual) {
                enlace.setAttribute("aria-current", actual);
            } else {
                enlace.removeAttribute("aria-current");
            }
            if (enlace.innerHTML !== nuevo.innerHTML) {
                enlace.innerHTML = nuevo.innerHTML;
            }
        });
        // Nombre y plan del usuario (por ejemplo, tras pasar a Premium)
        const usuario = menu.querySelector(".admin-user-info");
        const nuevoUsuario = nuevoMenu.querySelector(".admin-user-info");
        if (usuario && nuevoUsuario && usuario.innerHTML !== nuevoUsuario.innerHTML) {
            usuario.innerHTML = nuevoUsuario.innerHTML;
        }
    };

    // ---------- Cambio de contenido ----------
    const limpiarCapas = () => {
        if (window.Chart) {
            document.querySelectorAll(".admin-content canvas").forEach((lienzo) => {
                const grafico = Chart.getChart(lienzo);
                if (grafico) {
                    grafico.destroy();
                }
            });
        }
        if (window.bootstrap) {
            document.querySelectorAll(".modal").forEach((modal) => {
                const instancia = bootstrap.Modal.getInstance(modal);
                if (instancia) {
                    instancia.dispose();
                }
            });
        }
        document.querySelectorAll(".modal-backdrop").forEach((fondo) => fondo.remove());
        document.body.classList.remove("modal-open");
        document.body.style.removeProperty("overflow");
        document.body.style.removeProperty("padding-right");
    };

    const reemplazar = (doc) => {
        const nuevoContenido = doc.querySelector(".admin-content");
        const nuevoTitulo = doc.querySelector("[data-pjax='titulo']");
        const titulo = document.querySelector("[data-pjax='titulo']");

        limpiarCapas();
        document.title = doc.title;
        if (titulo && nuevoTitulo) {
            titulo.replaceWith(nuevoTitulo);
        }
        document.querySelector(".admin-content").replaceWith(nuevoContenido);

        // Modales y capas que van directamente en el body (confirmar eliminación, "procesando pago")
        const adjuntos = "body > .modal, body > [data-pjax-adjunto]";
        document.querySelectorAll(adjuntos).forEach((nodo) => nodo.remove());
        doc.querySelectorAll(adjuntos).forEach((nodo) => document.body.appendChild(nodo));

        sincronizarMenu(doc);
        return { contenido: nuevoContenido, titulo: nuevoTitulo };
    };

    // Scripts que la pantalla nueva necesita y aún no están cargados (por ejemplo, Chart.js), en orden
    const cargarScripts = (doc) => {
        const nuevos = Array.from(doc.querySelectorAll("script[src]"),
            (script) => new URL(script.getAttribute("src"), location.href).href)
            .filter((src) => !scriptsCargados.has(src));
        return nuevos.reduce((cadena, src) => cadena.then(() => new Promise((listo) => {
            scriptsCargados.add(src);
            const script = document.createElement("script");
            script.src = src;
            script.onload = () => listo();
            script.onerror = () => listo();
            document.body.appendChild(script);
        })), Promise.resolve());
    };

    // Aviso flotante en la esquina inferior; desaparece solo
    const crearAviso = (mensaje, esError) => {
        document.querySelectorAll(".panel-aviso").forEach((viejo) => viejo.remove());
        const aviso = document.createElement("div");
        aviso.className = "panel-aviso" + (esError ? " es-error" : "");
        aviso.setAttribute("role", esError ? "alert" : "status");
        const icono = document.createElement("i");
        icono.className = "bi " + (esError ? "bi-exclamation-triangle-fill" : "bi-check-circle-fill");
        icono.setAttribute("aria-hidden", "true");
        const texto = document.createElement("span");
        texto.textContent = mensaje;
        aviso.append(icono, texto);
        document.body.appendChild(aviso);
        animar(aviso, [{ opacity: 0, transform: "translateY(12px) scale(0.98)" }, { opacity: 1, transform: "none" }],
            { duration: 280, easing: SUAVE });
        setTimeout(() => {
            terminada(animar(aviso, [{ opacity: 0, transform: "translateY(8px)" }],
                { duration: 220, easing: "ease-in", fill: "forwards" })).then(() => aviso.remove());
        }, 4200);
    };

    // Un mensaje de éxito o error que quedó fuera de la vista (pantalla actualizada en su sitio) se repite como aviso
    const mostrarAviso = (contenido) => {
        const alerta = contenido.querySelector(".admin-alert.alert-dismissible");
        if (!alerta) {
            return;
        }
        const caja = alerta.getBoundingClientRect();
        if (caja.top >= 0 && caja.bottom <= window.innerHeight) {
            return;
        }
        crearAviso(alerta.textContent.replace(/\s+/g, " ").trim(), alerta.classList.contains("alert-danger"));
    };

    // Respuesta que no es una pantalla de este panel: se muestra tal cual (inicio de sesión, página de error...)
    const salirDelPanel = (metodo, respuesta, html, destino) => {
        if (metodo === "GET" || respuesta.redirected) {
            location.assign(destino);
            return;
        }
        document.open();
        document.write(html);
        document.close();
    };

    async function navegar(direccion, opciones = {}) {
        const { metodo = "GET", cuerpo = null, historial = "push", scroll = null, boton = null } = opciones;
        const pedido = new URL(direccion, location.href);
        const rutaMostrada = new URL(urlMostrada).pathname;

        if (peticion) {
            peticion.abort();
        }
        const control = new AbortController();
        peticion = control;

        if (historial !== "none") {
            guardarDesplazamiento();
        }
        iniciarProgreso();
        const salida = animarSalida(metodo !== "GET" || pedido.pathname === rutaMostrada);

        let respuesta;
        let html;
        try {
            respuesta = await fetch(pedido.href, { method: metodo, body: cuerpo, signal: control.signal, credentials: "same-origin" });
            html = await respuesta.text();
        } catch (error) {
            if (error.name === "AbortError") {
                return;
            }
            peticion = null;
            if (metodo === "GET") {
                location.assign(pedido.href);
                return;
            }
            // Sin conexión al enviar un formulario: se conserva lo escrito y se avisa
            restaurarContenido();
            terminarProgreso();
            if (boton) {
                boton.disabled = false;
            }
            crearAviso("No se pudo conectar con el servidor. Revisa tu conexión e inténtalo otra vez.", true);
            return;
        }
        if (control !== peticion) {
            return;
        }

        const destino = new URL(respuesta.url || pedido.href);
        destino.hash = metodo === "GET" && !respuesta.redirected ? pedido.hash : "";
        const tipo = respuesta.headers.get("Content-Type") || "";
        const doc = tipo.includes("text/html") ? new DOMParser().parseFromString(html, "text/html") : null;
        const nuevoMenu = doc && doc.querySelector(".admin-sidebar[data-panel]");
        if (!doc || !doc.querySelector(".admin-content") || !nuevoMenu || nuevoMenu.dataset.panel !== menu.dataset.panel) {
            peticion = null;
            salirDelPanel(metodo, respuesta, html, destino.href);
            return;
        }

        await salida;
        if (control !== peticion) {
            return;
        }

        const mismaPantalla = destino.pathname === rutaMostrada;
        const desplazamiento = scroll !== null ? scroll : (mismaPantalla ? window.scrollY : 0);
        if (historial === "push" && sinHash(destino.href) !== sinHash(location.href)) {
            history.pushState({ cl: true, scroll: 0 }, "", destino.href);
        } else if (historial !== "none") {
            history.replaceState({ cl: true, scroll: desplazamiento }, "", destino.href);
        }
        urlMostrada = sinHash(location.href);

        const { contenido, titulo } = reemplazar(doc);
        const ancla = destino.hash ? document.getElementById(decodeURIComponent(destino.hash.slice(1))) : null;
        if (ancla) {
            ancla.scrollIntoView();
        } else {
            desplazarA(desplazamiento);
        }
        terminarProgreso();

        window.CodeLibrary.navegando = true;
        try {
            await cargarScripts(doc);
        } finally {
            window.CodeLibrary.navegando = false;
        }
        if (control !== peticion) {
            return;
        }
        peticion = null;

        document.dispatchEvent(new CustomEvent("cl:pagina", { detail: { url: destino.href } }));
        animarEntrada(contenido, titulo, mismaPantalla);
        // Formulario devuelto con errores (sin redirección): se lleva el primer error a la vista
        const errorFormulario = metodo === "POST" && !respuesta.redirected
            ? contenido.querySelector(".alert-danger, .is-invalid") : null;
        if (errorFormulario) {
            const caja = errorFormulario.getBoundingClientRect();
            if (caja.top < 80 || caja.bottom > window.innerHeight) {
                errorFormulario.scrollIntoView({ block: "center", behavior: sinMovimiento.matches ? "auto" : "smooth" });
            }
        }
        if (!mismaPantalla && titulo) {
            const encabezado = titulo.querySelector(".admin-title");
            if (encabezado) {
                encabezado.focus({ preventScroll: true });
            }
        }
        mostrarAviso(contenido);
    }

    window.CodeLibrary = window.CodeLibrary || {};
    window.CodeLibrary.navegar = navegar;

    // ---------- Enlaces ----------
    document.addEventListener("click", (evento) => {
        if (evento.defaultPrevented || evento.button !== 0
            || evento.metaKey || evento.ctrlKey || evento.shiftKey || evento.altKey) {
            return;
        }
        const enlace = evento.target.closest("a[href]");
        if (!enlace || enlace.hasAttribute("download") || enlace.hasAttribute("data-bs-toggle")
            || enlace.closest("[data-no-pjax]") || (enlace.target && enlace.target !== "_self")) {
            return;
        }
        const href = enlace.getAttribute("href");
        if (!href || href.startsWith("#") || href.startsWith("javascript:")) {
            return;
        }
        const url = new URL(enlace.href, location.href);
        if (!esDelPanel(url) || (url.hash && sinHash(url.href) === urlMostrada)) {
            return;
        }
        evento.preventDefault();
        if (menu.contains(enlace)) {
            marcarActivo(enlace);
        }
        cerrarMenuMovil();
        navegar(url.href);
    });

    // ---------- Formularios ----------
    const soloTexto = (datos) => {
        const parametros = new URLSearchParams();
        datos.forEach((valor, clave) => {
            if (typeof valor === "string") {
                parametros.append(clave, valor);
            }
        });
        return parametros;
    };

    document.addEventListener("submit", (evento) => {
        if (evento.defaultPrevented) {
            return;
        }
        const formulario = evento.target;
        const boton = evento.submitter || null;
        if (formulario.closest("[data-no-pjax]") || (boton && boton.hasAttribute("data-no-pjax"))) {
            return;
        }
        const objetivo = (boton && boton.getAttribute("formtarget")) || formulario.getAttribute("target");
        if (objetivo && objetivo !== "_self") {
            return;
        }
        const accion = new URL((boton && boton.getAttribute("formaction")) || formulario.getAttribute("action") || location.href,
            location.href);
        const metodo = ((boton && boton.getAttribute("formmethod")) || formulario.getAttribute("method") || "get").toUpperCase();
        if (!esDelPanel(accion) || (metodo !== "GET" && metodo !== "POST")) {
            return;
        }

        let datos;
        try {
            datos = new FormData(formulario, boton);
        } catch (e) {
            datos = new FormData(formulario);
        }
        if (boton && boton.name && !datos.has(boton.name)) {
            datos.append(boton.name, boton.value); // navegadores que no reciben el botón en FormData
        }
        evento.preventDefault();

        // La confirmación desde la que se envió (modal) se cierra mientras llega la respuesta
        const modal = formulario.closest(".modal");
        if (modal && window.bootstrap) {
            const instancia = bootstrap.Modal.getInstance(modal);
            if (instancia) {
                instancia.hide();
            }
        }

        if (metodo === "GET") {
            accion.search = soloTexto(datos).toString();
            navegar(accion.href);
            return;
        }
        const codificacion = ((boton && boton.getAttribute("formenctype")) || formulario.getAttribute("enctype") || "").toLowerCase();
        if (boton) {
            boton.disabled = true;
        }
        navegar(accion.href, {
            metodo: "POST",
            cuerpo: codificacion.includes("multipart") ? datos : soloTexto(datos),
            boton
        });
    });

    // ---------- Atrás / Adelante ----------
    history.scrollRestoration = "manual";
    history.replaceState({ ...(history.state || {}), cl: true, scroll: window.scrollY }, "");

    // El desplazamiento de cada pantalla se guarda en su entrada del historial para recuperarlo al volver
    let temporizadorScroll = 0;
    window.addEventListener("scroll", () => {
        clearTimeout(temporizadorScroll);
        temporizadorScroll = setTimeout(() => {
            if (!peticion && sinHash(location.href) === urlMostrada) {
                guardarDesplazamiento();
            }
        }, 250);
    }, { passive: true });

    window.addEventListener("popstate", (evento) => {
        if (sinHash(location.href) === urlMostrada) {
            return; // solo cambió el #ancla
        }
        if (!esDelPanel(new URL(location.href))) {
            location.reload();
            return;
        }
        const guardado = evento.state && typeof evento.state.scroll === "number" ? evento.state.scroll : 0;
        navegar(location.href, { historial: "none", scroll: guardado });
    });
})();
