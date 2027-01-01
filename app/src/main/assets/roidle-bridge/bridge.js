(() => {
  "use strict";

  // Este puente solo transporta mensajes entre la página autorizada y la app.
  // No altera el comportamiento del sitio ni intenta modificar señales del navegador.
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
    delete document.documentElement.dataset.roidleBridge;
  });

  port.postMessage({
    type: "page-ready",
    href: location.href
  });
})();