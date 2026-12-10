/* =====================================================================
   FEM · Fondo de Empleados — pantallas de carga (JavaScript sin librerías)
   1. Splash de la primera visita de la sesión
   2. Barra de progreso al navegar entre páginas (#carga-barra)
   3. Envío de formularios: botón ocupado + overlay (#pantalla-carga)
   4. Limpieza al volver con «atrás» (bfcache)
   5. Modal de confirmación · 6. Tema oscuro · 7. Avisos (toasts) · 8. Tablas apiladas y filtros
   9. Fechas relativas · 10. Lista de empleados · 11. Código OTP en casillas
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
    // 5. Modal de confirmación (reemplaza a confirm())
    //    Formularios con data-confirmar="texto" [data-confirmar-titulo] [data-confirmar-boton] [data-peligro]
    //    Dentro del texto, {campo} se reemplaza por el valor del campo del formulario con ese nombre.
    // -----------------------------------------------------------------
    var modal = document.getElementById('confirmar');

    function rellenar(texto, form) {
        return (texto || '').replace(/\{(\w+)\}/g, function (_, nombre) {
            var campo = form.elements[nombre];
            var v = campo && campo.value ? campo.value : '';
            if (/^\d{4}-\d{2}$/.test(v)) {   // input type="month": 2026-11 → noviembre de 2026
                var f = new Date(+v.slice(0, 4), +v.slice(5) - 1, 1);
                return f.toLocaleDateString('es-CO', { month: 'long', year: 'numeric' });
            }
            return v;
        });
    }

    function pedirConfirmacion(form, boton) {
        var titulo = rellenar(form.dataset.confirmarTitulo || '¿Confirmar la acción?', form);
        var texto = rellenar(form.dataset.confirmar, form);
        if (!modal || typeof modal.showModal !== 'function') {   // navegador sin <dialog>
            if (window.confirm(titulo + '\n\n' + texto)) reenviar(form, boton);
            return;
        }
        document.getElementById('confirmar-titulo').textContent = titulo;
        document.getElementById('confirmar-texto').textContent = texto;
        var aceptar = document.getElementById('confirmar-aceptar');
        var cancelar = document.getElementById('confirmar-cancelar');
        aceptar.textContent = form.dataset.confirmarBoton || 'Confirmar';
        modal.classList.toggle('modal-peligro', form.dataset.peligro === 'true');

        function limpiar() {
            aceptar.removeEventListener('click', alAceptar);
            cancelar.removeEventListener('click', alCancelar);
            modal.removeEventListener('cancel', alCancelar);
            modal.removeEventListener('click', alFondo);
        }
        function alAceptar() { limpiar(); modal.close(); reenviar(form, boton); }
        function alCancelar() { limpiar(); if (modal.open) modal.close(); }
        function alFondo(e) { if (e.target === modal) alCancelar(); }   // clic en el fondo oscuro
        aceptar.addEventListener('click', alAceptar);
        cancelar.addEventListener('click', alCancelar);
        modal.addEventListener('cancel', alCancelar);                     // tecla Esc
        modal.addEventListener('click', alFondo);
        modal.showModal();
        cancelar.focus();                                                 // el foco empieza en la opción segura
    }

    function reenviar(form, boton) {
        form.dataset.confirmado = '1';
        if (form.requestSubmit) form.requestSubmit(boton && boton.form === form ? boton : undefined);
        else form.submit();
    }

    // Fase de captura: corre antes que el manejo de carga (sección 3)
    document.addEventListener('submit', function (e) {
        var form = e.target;
        if (!(form instanceof HTMLFormElement) || !form.dataset.confirmar) return;
        if (form.dataset.confirmado) { delete form.dataset.confirmado; return; }   // ya confirmó
        e.preventDefault();
        pedirConfirmacion(form, e.submitter);
    }, true);

    // -----------------------------------------------------------------
    // 6. Tema claro / oscuro
    // -----------------------------------------------------------------
    var botonTema = document.getElementById('tema-btn');
    function pintarTema() {
        var oscuro = html.getAttribute('data-tema') === 'oscuro';
        if (botonTema) {
            botonTema.setAttribute('aria-label', oscuro ? 'Cambiar a modo claro' : 'Cambiar a modo oscuro');
            botonTema.setAttribute('aria-pressed', String(oscuro));
        }
    }
    if (botonTema) {
        botonTema.addEventListener('click', function () {
            var nuevo = html.getAttribute('data-tema') === 'oscuro' ? 'claro' : 'oscuro';
            html.setAttribute('data-tema', nuevo);
            try { localStorage.setItem('fem-tema', nuevo); } catch (e) { /* sin almacenamiento */ }
            pintarTema();
        });
    }
    pintarTema();

    // -----------------------------------------------------------------
    // 7. Avisos temporales (toasts): los mensajes de éxito salen solos; los de error se quedan
    // -----------------------------------------------------------------
    var contenedorAvisos = document.getElementById('avisos');
    document.querySelectorAll('.alerta-ok').forEach(function (aviso) {
        if (!contenedorAvisos) return;
        contenedorAvisos.appendChild(aviso);
        var cerrar = document.createElement('button');
        cerrar.type = 'button'; cerrar.className = 'aviso-cerrar';
        cerrar.setAttribute('aria-label', 'Cerrar aviso'); cerrar.innerHTML = '&times;';
        aviso.appendChild(cerrar);
        var t;
        function quitar() {
            clearTimeout(t);
            aviso.classList.add('aviso-sale');
            setTimeout(function () { aviso.remove(); }, 260);
        }
        function armar() { clearTimeout(t); t = setTimeout(quitar, 7000); }
        cerrar.addEventListener('click', quitar);
        aviso.addEventListener('mouseenter', function () { clearTimeout(t); });
        aviso.addEventListener('mouseleave', armar);
        aviso.addEventListener('focusin', function () { clearTimeout(t); });
        aviso.addEventListener('focusout', armar);
        armar();
    });

    // -----------------------------------------------------------------
    // 8. Tablas: etiquetas para apilarlas en móvil
    // -----------------------------------------------------------------
    document.querySelectorAll('.tabla-caja table').forEach(function (tabla) {
        var cabecera = tabla.querySelectorAll('thead th');
        if (!cabecera.length) return;
        var etiquetas = [];
        cabecera.forEach(function (th) {
            for (var i = 0; i < th.colSpan; i++) etiquetas.push(th.textContent.trim());
        });
        tabla.querySelectorAll('tbody tr, tfoot tr').forEach(function (fila) {
            var col = 0;
            Array.prototype.forEach.call(fila.cells, function (celda) {
                if (celda.colSpan === 1 && etiquetas[col]) celda.setAttribute('data-label', etiquetas[col]);
                col += celda.colSpan;
            });
        });
        tabla.classList.add('tabla-apilable');
    });

    // Plan de pagos: filtro Todas / Pagadas / Pendientes
    document.querySelectorAll('.tabla-caja[data-filtrable]').forEach(function (caja) {
        var filas = Array.prototype.slice.call(caja.querySelectorAll('tbody tr'));
        var pagadas = filas.filter(function (f) { return f.classList.contains('fila-pagada'); }).length;
        if (!pagadas || pagadas === filas.length) return;   // sin nada que filtrar
        var barra = document.createElement('div');
        barra.className = 'herramientas-tabla';
        barra.innerHTML = '<div class="filtros" role="group" aria-label="Filtrar cuotas">' +
            '<button type="button" class="activo" data-f="todas" aria-pressed="true">Todas (' + filas.length + ')</button>' +
            '<button type="button" data-f="pagadas" aria-pressed="false">Pagadas (' + pagadas + ')</button>' +
            '<button type="button" data-f="pendientes" aria-pressed="false">Pendientes (' + (filas.length - pagadas) + ')</button></div>';
        caja.parentNode.insertBefore(barra, caja);
        barra.addEventListener('click', function (e) {
            var b = e.target.closest('button[data-f]');
            if (!b) return;
            barra.querySelectorAll('button').forEach(function (x) {
                var on = x === b; x.classList.toggle('activo', on); x.setAttribute('aria-pressed', String(on));
            });
            filas.forEach(function (f) {
                var pagada = f.classList.contains('fila-pagada');
                f.hidden = (b.dataset.f === 'pagadas' && !pagada) || (b.dataset.f === 'pendientes' && pagada);
            });
        });
    });

    // -----------------------------------------------------------------
    // 9. Fechas relativas: td[data-rel] con dd/MM/yyyy → «hace 3 días» (la fecha exacta queda en el title)
    // -----------------------------------------------------------------
    document.querySelectorAll('[data-rel]').forEach(function (el) {
        var m = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(el.textContent.trim());
        if (!m) return;
        var hoy = new Date(); hoy.setHours(0, 0, 0, 0);
        var dias = Math.round((hoy - new Date(+m[3], +m[2] - 1, +m[1])) / 86400000);
        var rel = null;
        if (dias === 0) rel = 'hoy';
        else if (dias === 1) rel = 'ayer';
        else if (dias === -1) rel = 'mañana';
        else if (dias > 1 && dias <= 30) rel = 'hace ' + dias + ' días';
        else if (dias < -1 && dias >= -30) rel = 'en ' + (-dias) + ' días';
        else if (dias > 30 && dias <= 365) { var mes = Math.floor(dias / 30); rel = 'hace ' + mes + (mes === 1 ? ' mes' : ' meses'); }
        if (rel) { el.title = el.textContent.trim(); el.textContent = rel; }
    });

    // -----------------------------------------------------------------
    // 10. Lista de empleados: búsqueda en vivo, filtros y vista tarjetas/tabla
    // -----------------------------------------------------------------
    var lista = document.getElementById('lista-empleados');
    if (lista) {
        var herramientas = lista.querySelector('[data-herramientas]');
        var elementos = lista.querySelectorAll('[data-texto]');
        var cuantos = document.getElementById('conteo-lista');
        var sinResultados = document.getElementById('lista-sin-resultados');
        var campoBusqueda = document.getElementById('q');
        var filtro = 'todos';
        var total = lista.querySelectorAll('li[data-texto]').length;

        herramientas.hidden = false;
        function aplicar() {
            var q = campoBusqueda ? campoBusqueda.value.trim().toLowerCase() : '';
            var visibles = 0;
            elementos.forEach(function (el) {
                var okTexto = !q || el.dataset.texto.indexOf(q) !== -1;
                var okFiltro = filtro === 'todos' ||
                    (filtro === 'activos' && el.dataset.activo === 'true') ||
                    (filtro === 'afiliados' && el.dataset.afiliado === 'true') ||
                    (filtro === 'sin-afiliar' && el.dataset.afiliado !== 'true');
                el.hidden = !(okTexto && okFiltro);
                if (el.tagName === 'LI' && !el.hidden) visibles++;
            });
            var filtrando = q || filtro !== 'todos';
            cuantos.hidden = !filtrando;
            cuantos.textContent = 'Mostrando ' + visibles + ' de ' + total + (total === 1 ? ' empleado' : ' empleados');
            sinResultados.hidden = visibles !== 0;
        }
        herramientas.addEventListener('click', function (e) {
            var f = e.target.closest('button[data-filtro]');
            var v = e.target.closest('button[data-vista-btn]');
            if (f) {
                filtro = f.dataset.filtro;
                herramientas.querySelectorAll('button[data-filtro]').forEach(function (b) {
                    var on = b === f; b.classList.toggle('activo', on); b.setAttribute('aria-pressed', String(on));
                });
                aplicar();
            }
            if (v) { fijarVista(v.dataset.vistaBtn); try { localStorage.setItem('fem-vista-empleados', v.dataset.vistaBtn); } catch (err) { /* ok */ } }
        });
        function fijarVista(vista) {
            lista.setAttribute('data-vista', vista);
            herramientas.querySelectorAll('button[data-vista-btn]').forEach(function (b) {
                b.setAttribute('aria-pressed', String(b.dataset.vistaBtn === vista));
            });
        }
        var guardada = null;
        try { guardada = localStorage.getItem('fem-vista-empleados'); } catch (err) { /* ok */ }
        fijarVista(guardada === 'tabla' ? 'tabla' : 'tarjetas');
        if (campoBusqueda) campoBusqueda.addEventListener('input', aplicar);
    }

    // -----------------------------------------------------------------
    // 11. Código OTP en seis casillas, cuenta regresiva y espera para reenviar
    // -----------------------------------------------------------------
    var formOtp = document.querySelector('[data-otp-form]');
    if (formOtp) {
        var original = formOtp.querySelector('.codigo-otp');
        var casillas = [];
        var caja = document.createElement('div');
        caja.className = 'otp'; caja.setAttribute('role', 'group'); caja.setAttribute('aria-label', 'Código de 6 dígitos');
        for (var k = 0; k < 6; k++) {
            var c = document.createElement('input');
            c.type = 'text'; c.inputMode = 'numeric'; c.className = 'otp-casilla';
            c.autocomplete = k === 0 ? 'one-time-code' : 'off';
            c.setAttribute('aria-label', 'Dígito ' + (k + 1) + ' de 6');
            casillas.push(c); caja.appendChild(c);
        }
        original.parentNode.insertBefore(caja, original.nextSibling);
        formOtp.classList.add('otp-activo');

        function leer() { return casillas.map(function (x) { return x.value; }).join(''); }
        function sincronizar() {
            original.value = leer();
            casillas.forEach(function (x) { x.classList.toggle('llena', x.value !== ''); });
            if (original.value.length === 6 && !formOtp.dataset.enviando) {
                var boton = formOtp.querySelector('button[type="submit"]');
                setTimeout(function () { if (formOtp.requestSubmit) formOtp.requestSubmit(boton); else formOtp.submit(); }, 180);
            }
        }
        function repartir(texto, desde) {
            var d = (texto || '').replace(/\D/g, '');
            for (var i = 0; i < d.length && desde + i < 6; i++) casillas[desde + i].value = d[i];
            var sig = Math.min(desde + d.length, 5);
            casillas[sig].focus();
            sincronizar();
        }
        casillas.forEach(function (c, i) {
            c.addEventListener('input', function () {
                var d = c.value.replace(/\D/g, '');
                c.value = '';
                if (d) repartir(d, i);       // soporta escribir un dígito, pegar o autocompletar el código entero
                else sincronizar();
            });
            c.addEventListener('keydown', function (e) {
                if (e.key === 'Backspace' && !c.value && i > 0) { casillas[i - 1].value = ''; casillas[i - 1].focus(); sincronizar(); e.preventDefault(); }
                else if (e.key === 'ArrowLeft' && i > 0) { casillas[i - 1].focus(); e.preventDefault(); }
                else if (e.key === 'ArrowRight' && i < 5) { casillas[i + 1].focus(); e.preventDefault(); }
            });
            c.addEventListener('paste', function (e) {
                e.preventDefault();
                repartir((e.clipboardData || window.clipboardData).getData('text'), 0);
            });
            c.addEventListener('focus', function () { c.select(); });
        });
        original.addEventListener('focus', function () {   // el label o el autofocus apuntan al campo oculto
            var vacia = casillas.filter(function (x) { return !x.value; })[0] || casillas[5];
            vacia.focus();
        });
        casillas[0].focus();

        // Cuenta regresiva (los segundos restantes los calcula el servidor)
        function aFecha(t) { var m = /^(\d{4})-(\d{2})-(\d{2}) (\d{2}):(\d{2}):(\d{2})$/.exec(t || ''); return m ? new Date(+m[1], +m[2] - 1, +m[3], +m[4], +m[5], +m[6]) : null; }
        var dVence = aFecha(formOtp.dataset.vence), dAhora = aFecha(formOtp.dataset.ahora);
        var segundos = dVence && dAhora ? Math.max(0, Math.round((dVence - dAhora) / 1000)) : NaN;   // diferencia medida con el reloj del servidor
        var etiquetaCuenta = document.getElementById('cuenta-atras');
        var cajaCuenta = document.getElementById('cuenta-atras-caja');
        if (!isNaN(segundos) && etiquetaCuenta) {
            var fin = Date.now() + segundos * 1000;
            cajaCuenta.hidden = false;
            var reloj = setInterval(function () {
                var resto = Math.max(0, Math.round((fin - Date.now()) / 1000));
                etiquetaCuenta.textContent = Math.floor(resto / 60) + ':' + ('0' + (resto % 60)).slice(-2);
                etiquetaCuenta.classList.toggle('poco', resto <= 60);
                if (resto === 0) {
                    clearInterval(reloj);
                    casillas.forEach(function (x) { x.disabled = true; });
                    setTimeout(function () { location.reload(); }, 900);   // el servidor muestra el estado «vencido»
                }
            }, 500);
            etiquetaCuenta.textContent = Math.floor(segundos / 60) + ':' + ('0' + (segundos % 60)).slice(-2);
        }
    }

    // «No me llegó»: se habilita tras una espera para evitar mensajes repetidos
    document.querySelectorAll('form[data-espera-reenvio]').forEach(function (form) {
        var boton = form.querySelector('button[type="submit"]');
        var texto = boton.textContent;
        var resto = parseInt(form.dataset.esperaReenvio, 10);
        boton.disabled = true;
        var t = setInterval(function () {
            resto--;
            if (resto <= 0) { clearInterval(t); boton.disabled = false; boton.textContent = texto; }
            else boton.textContent = texto + ' (' + resto + ' s)';
        }, 1000);
        boton.textContent = texto + ' (' + resto + ' s)';
    });

    // -----------------------------------------------------------------
    // 12. Hero: cuadrícula isométrica de cubos iluminada por el cursor
    //     (canvas 2D sin librerías; sin cursor, la luz recorre el fondo sola)
    // -----------------------------------------------------------------
    (function heroCubos() {
        var hero = document.querySelector('.hero');
        if (!hero || !hero.getContext && !document.createElement('canvas').getContext) return;
        var quieto = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        var cv = document.createElement('canvas');
        cv.className = 'hero-cubos';
        cv.setAttribute('aria-hidden', 'true');
        hero.insertBefore(cv, hero.firstChild);
        hero.classList.add('hero-3d');
        var g = cv.getContext('2d');
        var w = 0, h = 0, dpr = 1, tw = 48, th = 24;
        var luz = { x: 0, y: 0 }, objetivo = { x: 0, y: 0 }, cursor = false;
        var raf = 0, visible = true;

        function mezcla(a, b, t) {
            return 'rgb(' + Math.round(a[0] + (b[0] - a[0]) * t) + ',' + Math.round(a[1] + (b[1] - a[1]) * t) + ',' + Math.round(a[2] + (b[2] - a[2]) * t) + ')';
        }
        var TOPE_A = [38, 33, 112], TOPE_B = [34, 211, 238];   // índigo -> cian
        var IZQ_A = [20, 17, 66],   IZQ_B = [14, 116, 144];
        var DER_A = [28, 24, 90],   DER_B = [8, 145, 178];

        function medir() {
            var r = hero.getBoundingClientRect();
            dpr = Math.min(window.devicePixelRatio || 1, 2);
            w = Math.max(1, Math.round(r.width)); h = Math.max(1, Math.round(r.height));
            cv.width = w * dpr; cv.height = h * dpr;
            tw = w < 600 ? 34 : 48; th = tw / 2;
            if (!cursor) { objetivo.x = luz.x = w * .72; objetivo.y = luz.y = h * .45; }
            dibujar(performance.now());
        }

        function cubo(cx, cy, alto, k) {
            // cx, cy: centro de la cara superior; alto: altura del prisma
            var a = tw / 2 - 2, b = th / 2 - 1;      // media diagonal (deja una junta entre cubos)
            var t = cy - alto;
            g.fillStyle = mezcla(IZQ_A, IZQ_B, k);
            g.beginPath(); g.moveTo(cx - a, t); g.lineTo(cx, t + b * 2); g.lineTo(cx, cy + b * 2 + 0); g.lineTo(cx - a, cy); g.closePath(); g.fill();
            g.fillStyle = mezcla(DER_A, DER_B, k);
            g.beginPath(); g.moveTo(cx + a, t); g.lineTo(cx, t + b * 2); g.lineTo(cx, cy + b * 2); g.lineTo(cx + a, cy); g.closePath(); g.fill();
            g.fillStyle = mezcla(TOPE_A, TOPE_B, k * .85);
            g.beginPath(); g.moveTo(cx, t - b); g.lineTo(cx + a, t); g.lineTo(cx, t + b); g.lineTo(cx - a, t); g.closePath(); g.fill();
            if (k > .08) {
                g.strokeStyle = 'rgba(103, 232, 249,' + (k * .7).toFixed(2) + ')';
                g.lineWidth = 1;
                g.stroke();
            }
        }

        function dibujar(ms) {
            var t = quieto ? 0 : ms / 1000;
            g.setTransform(dpr, 0, 0, dpr, 0, 0);
            g.clearRect(0, 0, w, h);
            var R = Math.ceil(w / tw + h / th) + 4;
            var ox = w / 2, oy = -th * 2;
            for (var u = -R; u <= R; u++) {
                for (var v = -R; v <= R; v++) {
                    var x = ox + (u - v) * tw / 2;
                    var y = oy + (u + v) * th / 2 + h * .35;
                    if (x < -tw || x > w + tw || y < -th * 3 || y > h + th * 3) continue;
                    var dx = x - luz.x, dy = (y - luz.y) * 1.6;
                    var d = Math.sqrt(dx * dx + dy * dy);
                    var k = Math.max(0, 1 - d / 300); k = k * k;
                    var onda = (Math.sin(u * .45 + t * 1.1) + Math.cos(v * .4 - t * .9)) * 3;
                    var alto = 10 + onda + k * 26;
                    cubo(x, y, alto, k);
                }
            }
        }

        function bucle(ms) {
            luz.x += (objetivo.x - luz.x) * .08;
            luz.y += (objetivo.y - luz.y) * .08;
            if (!cursor) {
                var s = ms / 1000;
                objetivo.x = w * (.5 + .38 * Math.sin(s * .45));
                objetivo.y = h * (.5 + .3 * Math.sin(s * .7 + 1));
            }
            dibujar(ms);
            raf = visible && !document.hidden ? requestAnimationFrame(bucle) : 0;
        }
        function arrancar() { if (!quieto && !raf && visible && !document.hidden) raf = requestAnimationFrame(bucle); }

        medir();
        if ('ResizeObserver' in window) new ResizeObserver(medir).observe(hero); else window.addEventListener('resize', medir);
        if (quieto) return;                       // movimiento reducido: un solo cuadro estático
        hero.addEventListener('pointermove', function (e) {
            var r = hero.getBoundingClientRect();
            cursor = true; objetivo.x = e.clientX - r.left; objetivo.y = e.clientY - r.top;
        });
        hero.addEventListener('pointerleave', function () { cursor = false; });
        if ('IntersectionObserver' in window) {
            new IntersectionObserver(function (en) { visible = en[0].isIntersecting; if (visible) arrancar(); }).observe(hero);
        }
        document.addEventListener('visibilitychange', function () { if (!document.hidden) arrancar(); });
        arrancar();
    })();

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
