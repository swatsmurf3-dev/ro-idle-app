/*
 * «Ver en vivo» (v1.348). Corre en la página del juego dentro de la app, antes que cualquier script suyo, en cada marco suyo y en
 * cada carga.
 *
 * El juego deja una sola conexión por cuenta y esa la tiene la app. Por eso aquí la página no se conecta: su WebSocket se cambia
 * por uno de mentira que habla con la app (el objeto RoIdleEspejo). La app le da lo mismo que el servidor le manda a ella, y lo que
 * la página «manda» se queda en la app: nada llega al servidor (solo se mira). Sin la app del otro lado, el WebSocket de mentira se
 * cierra solo: nunca hay una conexión de verdad.
 *
 * Para entrar sin pedir cuenta, la página encuentra guardado lo que su propio cliente deja al recargarse («ragidle:retomada»): la
 * cuenta, el servidor de personajes y el personaje. No lleva la contraseña ni el código de la sesión (aquí no hacen falta).
 *
 * El juego puede correr en la página misma o en un marco suyo (quadro.html, dentro de su «casca»), y ese marco nace en blanco y carga
 * su página en la misma ventana. Por eso:
 *   - los canales de todos los marcos se anotan en la ventana de más arriba, y ahí corren los relojes;
 *   - el objeto de la app se busca cada vez (el del marco o, si no lo tiene, el de arriba), y un canal que no recibe respuesta por
 *     el suyo prueba por el de arriba;
 *   - cada ventana le pone el WebSocket de mentira a los marcos del juego que nacen dentro de ella, por si el guion no llega a
 *     correr ahí; si después corre, encuentra que ya está y solo repasa.
 *
 * Mensajes (texto): página → app  «o|id|url» abre, «s|id|base64» manda, «c|id» cierra, «v|login» volvió a su ventana de entrada,
 *                                 «i|texto» cómo quedó enganchada (para el diagnóstico);
 *                   app → página  «o|id» abierta, «d|id|base64» datos, «c|id|código» cerrada.
 */
(function () {
  'use strict';
  var NOMBRE = 'RoIdleEspejo';
  var RETOMADA = /*RETOMADA*/null/*FIN*/;
  /* Lo que se espera la respuesta de la app al abrir un canal antes de probar por el objeto de arriba, y después antes de cerrarlo. */
  var ESPERA_MS = 6000, ESPERA_FINAL_MS = 24000;

  /* Esta ventana ya lo tiene (otra página en la misma ventana, o se lo puso la de arriba): solo se repasa. */
  if (window.__roidleEnVivo) { try { window.__roidleEnVivo(RETOMADA); } catch (e) {} return; }
  instalar(window, false);

  function instalar(win, desdeArriba) {
    /* La ventana de más arriba del juego: ahí se anotan los canales de todos los marcos y corren los relojes. */
    var raiz = win;
    try { var arriba = win.top; if (arriba && arriba !== win && arriba.origin === win.origin) raiz = arriba; } catch (e) { raiz = win; }
    var registro = null;
    try {
      registro = raiz.__roidleCanales;
      if (!registro) { registro = { canales: {}, puentes: [], dicho: {} }; Object.defineProperty(raiz, '__roidleCanales', { value: registro }); }
    } catch (e) { raiz = win; registro = { canales: {}, puentes: [], dicho: {} }; }

    var cuenta = 0;
    var marca = Math.random().toString(36).slice(2, 10) + Date.now().toString(36);

    /* Lo que manda la app: al canal que sea, esté en el marco que esté. */
    function despachar(ev) {
      var texto = String(ev && ev.data), tipo = texto.charAt(0), corte = texto.indexOf('|', 2);
      var canal = registro.canales[corte < 0 ? texto.slice(2) : texto.slice(2, corte)];
      if (!canal) return;
      try {
        if (tipo === 'o') canal._abrir();
        else if (tipo === 'd') { if (corte > 0) canal._dato(texto.slice(corte + 1)); }
        else if (tipo === 'c') canal._cerrar(corte > 0 ? (parseInt(texto.slice(corte + 1), 10) || 1006) : 1006, '', false);
      } catch (e) {}
    }

    function enganchar(p) {
      if (!p || typeof p.postMessage !== 'function') return null;
      if (registro.puentes.indexOf(p) < 0) { registro.puentes.push(p); p.onmessage = despachar; }
      return p;
    }

    /*
     * El objeto de la app: el de esta ventana o, si aquí no está (o no contesta), el de la de arriba. Se busca cada vez (cambia con
     * la página).
     */
    var sordo = null;
    function elPropio() { try { var p = enganchar(win[NOMBRE]); return p === sordo ? null : p; } catch (e) { return null; } }
    function elDeArriba() { if (raiz === win) return null; try { return enganchar(raiz[NOMBRE]); } catch (e) { return null; } }
    function elPuente() { return elPropio() || elDeArriba(); }
    function mandarPor(p, texto) { if (!p) return false; try { p.postMessage(texto); return true; } catch (e) { return false; } }
    function mandar(texto) { return mandarPor(elPuente(), texto); }
    /* Para el diagnóstico de la app: cada cosa se dice una vez por carga. */
    function decir(texto) { if (!registro.dicho[texto] && mandar('i|' + texto)) registro.dicho[texto] = 1; }

    function aBase64(u8) {
      var s = '', i = 0, n = u8.length;
      for (; i < n; i += 0x8000) s += String.fromCharCode.apply(null, u8.subarray(i, Math.min(i + 0x8000, n)));
      return btoa(s);
    }

    /*
     * El WebSocket de mentira: lo mismo que usa el cliente del juego (onopen, onmessage, onerror, onclose, send, close, readyState).
     * Todo lo que le da a la página (los eventos y los datos) se arma con los tipos de SU ventana.
     */
    class WebSocketEspejo extends win.EventTarget {
      constructor(url) {
        if (arguments.length < 1) throw new win.TypeError("Failed to construct 'WebSocket': 1 argument required, but only 0 present.");
        super();
        var yo = this;
        this.url = String(url);
        this.readyState = 0;
        this.binaryType = 'blob';
        this.bufferedAmount = 0;
        this.extensions = '';
        this.protocol = '';
        this.onopen = null; this.onmessage = null; this.onerror = null; this.onclose = null;
        ['open', 'message', 'error', 'close'].forEach(function (tipo) {
          yo.addEventListener(tipo, function (ev) { var f = yo['on' + tipo]; if (typeof f === 'function') f.call(yo, ev); });
        });
        this._id = marca + '-' + (++cuenta);
        this._puente = elPuente();
        this._primero = null;
        registro.canales[this._id] = this;
        /* Sin la app no hay con quién hablar: se cierra. Nunca al servidor. */
        if (!mandarPor(this._puente, 'o|' + this._id + '|' + this.url)) { raiz.setTimeout(function () { yo._cerrar(1006, '', false); }, 0); return; }
        decir(raiz === win ? 'el juego en la página' : (this._puente === elPropio() ? 'el juego en su marco' : 'el juego en su marco por el objeto de arriba'));
        raiz.setTimeout(function () { yo._insistir(false); }, ESPERA_MS);
      }

      send(datos) {
        if (this.readyState === 0) throw new win.DOMException("Failed to execute 'send' on 'WebSocket': Still in CONNECTING state.", 'InvalidStateError');
        if (this.readyState !== 1) return;
        var u8;
        if (ArrayBuffer.isView(datos)) u8 = new Uint8Array(datos.buffer, datos.byteOffset, datos.byteLength);
        else if (typeof datos === 'string') u8 = new TextEncoder().encode(datos);
        else if (datos && Object.prototype.toString.call(datos) === '[object ArrayBuffer]') u8 = new Uint8Array(datos);
        else return;
        mandarPor(this._puente, 's|' + this._id + '|' + aBase64(u8));
      }

      close(codigo, motivo) {
        if (this.readyState >= 2) return;
        this.readyState = 2;
        mandarPor(this._puente, 'c|' + this._id);
        var yo = this;
        raiz.setTimeout(function () { yo._cerrar(codigo === undefined ? 1000 : codigo, motivo === undefined ? '' : String(motivo), true); }, 0);
      }

      _abrir() {
        if (this.readyState !== 0) return;
        this.readyState = 1;
        /* Contestó por el de arriba y no por el de este marco: ese no sirve, y los canales que sigan van directo por el de arriba. */
        if (this._primero) { sordo = this._primero; decir('el objeto de un marco no contestó y se fue por el de arriba'); }
        this.dispatchEvent(new win.Event('open'));
      }

      /*
       * La app no contestó. Si fue por el objeto de este marco (se quedó sin dueño al cambiar su página), se prueba una vez por el de
       * arriba; si al final nadie contesta, se cierra (el juego lo ve como una conexión que no abrió).
       */
      _insistir(ultima) {
        if (this.readyState !== 0) return;
        if (ultima) { this._cerrar(1006, '', false); return; }
        var otro = elDeArriba(), yo = this;
        if (otro && otro !== this._puente) {
          this._primero = this._puente;
          this._puente = otro;
          mandarPor(otro, 'o|' + this._id + '|' + this.url);
        }
        raiz.setTimeout(function () { yo._insistir(true); }, ESPERA_FINAL_MS);
      }

      _dato(base64) {
        if (this.readyState !== 1) return;
        var b = atob(base64), n = b.length, u8 = new win.Uint8Array(n), i = 0;
        for (; i < n; i++) u8[i] = b.charCodeAt(i);
        this.dispatchEvent(new win.MessageEvent('message', { data: this.binaryType === 'arraybuffer' ? u8.buffer : new win.Blob([u8]) }));
      }

      _cerrar(codigo, motivo, limpio) {
        if (this.readyState === 3) return;
        this.readyState = 3;
        delete registro.canales[this._id];
        if (!limpio) this.dispatchEvent(new win.Event('error'));
        this.dispatchEvent(new win.CloseEvent('close', { code: codigo, reason: motivo, wasClean: !!limpio }));
      }
    }
    [['CONNECTING', 0], ['OPEN', 1], ['CLOSING', 2], ['CLOSED', 3]].forEach(function (c) {
      Object.defineProperty(WebSocketEspejo, c[0], { value: c[1], enumerable: true });
      Object.defineProperty(WebSocketEspejo.prototype, c[0], { value: c[1], enumerable: true });
    });
    try { Object.defineProperty(WebSocketEspejo, 'name', { value: 'WebSocket' }); } catch (e) {}
    /* Fijo: la página no puede volver a poner el de verdad (y si lo intenta, no pasa nada). */
    try { Object.defineProperty(win, 'WebSocket', { get: function () { return WebSocketEspejo; }, set: function () {}, configurable: false }); }
    catch (e) { try { win.WebSocket = WebSocketEspejo; } catch (e2) {} }

    /* Lo que el cliente del juego guarda para volver a entrar tras recargarse: con eso entra directo al personaje, sin pedir cuenta. */
    function guardar(retomada) {
      if (!retomada || typeof retomada !== 'object' || !elPuente()) return;
      try {
        retomada.guardadaEm = Date.now();
        win.sessionStorage.setItem('ragidle:retomada', JSON.stringify(retomada));
        win.sessionStorage.removeItem('ragidle:saiu-sem-sessao');
      } catch (e) {}
    }

    /* Los marcos del juego que nacen aquí dentro: llevan el WebSocket de mentira desde antes de cargar su página. */
    function proteger(marco) {
      try {
        var w = marco.contentWindow;
        if (!w || w.origin !== win.origin || w.__roidleEnVivo) return;
        instalar(w, true);
      } catch (e) {}
    }
    function alCambiar(cambios) {
      try {
        for (var i = 0; i < cambios.length; i++) {
          var nuevos = cambios[i].addedNodes;
          for (var j = 0; j < nuevos.length; j++) {
            var n = nuevos[j];
            if (n.nodeType !== 1) continue;
            if (n.localName === 'iframe' || n.localName === 'frame') proteger(n);
            else if (n.querySelectorAll) { var l = n.querySelectorAll('iframe,frame'); for (var k = 0; k < l.length; k++) proteger(l[k]); }
          }
        }
      } catch (e) {}
    }
    var observado = null;
    function vigilarElDocumento() {
      var d = null;
      try { d = win.document; } catch (e) { return; }
      if (!d || d === observado) return;
      observado = d;
      try { new win.MutationObserver(alCambiar).observe(d, { childList: true, subtree: true }); } catch (e) {}
    }

    /* Esta ventana ya lo tiene. Si el guion vuelve a correr en ella (otra página en la misma ventana), se repasa con esto. */
    function repaso(retomada) { elPuente(); guardar(retomada || RETOMADA); vigilarElDocumento(); decir('el guion volvió a correr en una ventana que ya lo tenía'); }
    try { Object.defineProperty(win, '__roidleEnVivo', { value: repaso }); } catch (e) { try { win.__roidleEnVivo = repaso; } catch (e2) {} }

    guardar(RETOMADA);
    vigilarElDocumento();
    if (desdeArriba) decir('un marco quedó protegido desde la página que lo creó');
    else if (raiz !== win) decir('el guion corrió en un marco');

    /*
     * Cada 2 s: los marcos nuevos que se hayan escapado y, si el juego termina en su ventana de entrada (no pudo seguir con lo que
     * tenía), avisar a la app para que cargue la página de nuevo.
     */
    var avisado = false;
    function raices(d) {
      var salida = [], pila = [d];
      while (pila.length) {
        var r = pila.pop(); salida.push(r);
        try {
          var todos = r.querySelectorAll('*');
          for (var i = 0; i < todos.length; i++) if (todos[i].shadowRoot) pila.push(todos[i].shadowRoot);
        } catch (e) {}
      }
      return salida;
    }
    function revisar() {
      vigilarElDocumento();
      var d = win.document;
      if (!d || !d.documentElement) return;
      var rs = raices(d), i, j, l, enLaEntrada = false;
      for (i = 0; i < rs.length; i++) {
        try { l = rs[i].querySelectorAll('iframe,frame'); for (j = 0; j < l.length; j++) proteger(l[j]); } catch (e) {}
      }
      if (!elPuente()) return;
      for (i = 0; i < rs.length && !enLaEntrada; i++) {
        try {
          l = rs[i].querySelectorAll('#WinLogin');
          for (j = 0; j < l.length; j++) { var c = l[j].getBoundingClientRect(); if (c.width > 0 && c.height > 0) { enLaEntrada = true; break; } }
        } catch (e) {}
      }
      if (enLaEntrada && !avisado) { avisado = true; mandar('v|login'); }
      else if (!enLaEntrada) avisado = false;
    }
    var reloj = raiz.setInterval(function () {
      /* La ventana se fue, o ya es otra (la atiende quien la tenga ahora): este reloj se acaba. */
      var sigue = false;
      try { sigue = !win.closed && win.__roidleEnVivo === repaso; } catch (e) { sigue = false; }
      if (!sigue) { raiz.clearInterval(reloj); return; }
      try { revisar(); } catch (e) {}
    }, 2000);
  }
})();
