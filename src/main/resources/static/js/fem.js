/* =====================================================================
   FEM · Fondo de Empleados — pantallas de carga (JavaScript sin librerías)
   1. Splash de la primera visita de la sesión
   2. Barra de progreso al navegar entre páginas (#carga-barra)
   3. Envío de formularios: botón ocupado + overlay (#pantalla-carga)
   4. Limpieza al volver con «atrás» (bfcache)
   El marcado de #carga-barra, #pantalla-carga y #splash vive en el
   fragmento «pie» de fragmentos/base.html; los estilos, en estilos.css.
   ===================================================================== */
(function () {
    'use strict';

    var html = document.documentElement;
    var CLAVE_SPLASH = 'fem-splash-visto';
    var MIN_SPLASH_MS = 650;      // el splash no se quita antes de este tiempo
    var RETARDO_BARRA_MS = 120;   // la barra solo aparece si la navegación tarda
    var RETARDO_PANTALLA_MS = 300;

    var barra = document.getElementById('carga-barra');
    var pantalla = document.getElementById('pantalla-carga');
    var temporizadorBarra = null;
    var temporizadorPantalla = null;

    // -----------------------------------------------------------------
    // 1. Splash (la clase html.con-splash la pone un script en el <head>)
    // -----------------------------------------------------------------
    function iniciarSplash() {
        if (!html.classList.contains('con-splash')) return;
        var splash = document.getElementById('splash');
        if (!splash) { html.classList.remove('con-splash'); return; }

        splash.querySelector('.splash-titulo').textContent = 'FEM';
        splash.querySelector('.splash-sub').textContent = 'Fondo de empleados · Ahorro que crece contigo';
        try { sessionStorage.setItem(CLAVE_SPLASH, '1'); } catch (e) { /* sin almacenamiento */ }

        function cerrar() {
            // performance.now() cuenta desde que empezó la navegación
            var falta = Math.max(0, MIN_SPLASH_MS - Math.round(performance.now()));
            setTimeout(function () {
                splash.classList.add('saliendo');
                setTimeout(function () {
                    html.classList.remove('con-splash');
                    splash.classList.remove('saliendo');
                }, 260);
            }, falta);
        }

        if (document.readyState === 'complete') cerrar();
        else window.addEventListener('load', cerrar, { once: true });
    }

    // -----------------------------------------------------------------
    // 2. Barra de progreso
    // -----------------------------------------------------------------
    function programarBarra() {
        if (!barra) return;
        clearTimeout(temporizadorBarra);
        temporizadorBarra = setTimeout(function () {
            barra.classList.add('activa');
            // Si la navegación se cancela (Esc, error de red), la barra no se queda colgada
            temporizadorBarra = setTimeout(reiniciarBarra, 12000);
        }, RETARDO_BARRA_MS);
    }

    function reiniciarBarra() {
        clearTimeout(temporizadorBarra);
        if (barra) barra.classList.remove('activa');
    }

    // ¿El clic en este enlace provoca una navegación a otra página de la app?
    function esNavegacionInterna(a, e) {
        if (e.defaultPrevented || e.button !== 0) return false;
        if (e.ctrlKey || e.metaKey || e.shiftKey || e.altKey) return false;
        if (a.target && a.target !== '_self') return false;       // target="_blank", etc.
        if (a.hasAttribute('download')) return false;
        var href = a.getAttribute('href');
        if (!href || href.charAt(0) === '#') return false;        // ancla de la misma página
        var url;
        try { url = new URL(a.href, location.href); } catch (err) { return false; }
        if (url.origin !== location.origin) return false;         // externos, mailto:, tel:
        if (/\/pdf\/?$/.test(url.pathname)) return false;         // el PDF se descarga: la página no cambia
        if (url.hash && url.pathname === location.pathname && url.search === location.search) return false;
        return true;
    }

    document.addEventListener('click', function (e) {
        var a = e.target.closest ? e.target.closest('a[href]') : null;
        if (a && esNavegacionInterna(a, e)) programarBarra();
    });

    // -----------------------------------------------------------------
    // 3. Formularios
    // -----------------------------------------------------------------
    function mostrarPantalla(mensaje, detalle) {
        if (!pantalla) return;
        pantalla.classList.add('visible');
        // El texto se escribe ya visible para que el lector de pantalla lo anuncie
        setTimeout(function () {
            document.getElementById('carga-mensaje').textContent = mensaje;
            document.getElementById('carga-detalle').textContent = detalle;
        }, 30);
    }

    function ocultarPantalla() {
        clearTimeout(temporizadorPantalla);
        if (!pantalla) return;
        pantalla.classList.remove('visible');
        document.getElementById('carga-mensaje').textContent = '';
        document.getElementById('carga-detalle').textContent = '';
    }

    document.addEventListener('submit', function (e) {
        var form = e.target;
        // Si un onsubmit="return confirm(...)" canceló el envío, no se muestra nada
        if (e.defaultPrevented || !(form instanceof HTMLFormElement)) return;

        if (form.dataset.enviando) { e.preventDefault(); return; }   // evita el doble envío
        form.dataset.enviando = '1';

        var boton = e.submitter || form.querySelector('button[type="submit"], button:not([type]), input[type="submit"]');
        if (boton) {
            if (boton.tagName === 'BUTTON') boton.setAttribute('aria-busy', 'true');
            // Con setTimeout(0) el botón se deshabilita después de armar los datos, así su value sí viaja
            setTimeout(function () { boton.disabled = true; }, 0);
        }

        programarBarra();

        if ((form.getAttribute('method') || 'get').toLowerCase() === 'post') {
            var mensaje = form.dataset.cargando || 'Procesando…';
            var detalle = form.dataset.cargandoDetalle || '';
            clearTimeout(temporizadorPantalla);
            temporizadorPantalla = setTimeout(function () { mostrarPantalla(mensaje, detalle); }, RETARDO_PANTALLA_MS);
        }
    });

    // -----------------------------------------------------------------
    // 4. Volver con «atrás»: la página llega del bfcache con todo congelado
    // -----------------------------------------------------------------
    window.addEventListener('pageshow', function (e) {
        if (!e.persisted) return;
        reiniciarBarra();
        ocultarPantalla();
        document.querySelectorAll('[aria-busy="true"]').forEach(function (el) {
            el.removeAttribute('aria-busy');
            el.disabled = false;
        });
        document.querySelectorAll('form').forEach(function (f) {
            delete f.dataset.enviando;
            f.querySelectorAll('button:disabled, input[type="submit"]:disabled').forEach(function (b) { b.disabled = false; });
        });
        html.classList.remove('con-splash');
    });

    window.addEventListener('pagehide', function () {
        clearTimeout(temporizadorPantalla);
    });

    // -----------------------------------------------------------------
    // Arranque
    // -----------------------------------------------------------------
    iniciarSplash();

    // En móvil el menú se desliza: deja el enlace activo a la vista
    var activo = document.querySelector('.menu a.activo');
    if (activo) {
        var menu = activo.parentElement;
        if (menu.scrollWidth > menu.clientWidth) {
            var dx = activo.getBoundingClientRect().left - menu.getBoundingClientRect().left;
            menu.scrollLeft += dx - (menu.clientWidth - activo.offsetWidth) / 2;
        }
    }
})();
