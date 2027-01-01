(() => {
  "use strict";

  // Diagnóstico de capacidades del WebExtension en el documento del juego.
  // No modifica el DOM, el WebSocket, el almacenamiento ni señales del navegador.
  let port;
  try {
    port = browser.runtime.connectNative("roidle.bridge");
  } catch (_) {
    return;
  }

  port.onMessage.addListener((message) => {
    if (!message || typeof message !== "object") return;
    if (message.type === "ack") {
      document.documentElement.dataset.roidleBridge = "connected";
    }
  });

  port.onDisconnect.addListener(() => {
    if (document.documentElement) {
      delete document.documentElement.dataset.roidleBridge;
    }
  });

  port.postMessage({
    type: "page-ready",
    href: location.href,
    topFrame: window === window.top,
    hasWrappedJSObject: typeof window.wrappedJSObject !== "undefined",
    hasExportFunction: typeof exportFunction === "function",
    hasCloneInto: typeof cloneInto === "function"
  });
})();