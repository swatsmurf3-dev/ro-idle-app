# Catálogo complementario de armas

Base del servidor: juego.json (351 armas) y la corrección de guitarra Edén ID 1931.
Complemento incluido en el APK: 357 identificadores clásicos adicionales y 13 armas del Edén de nivel 60 de referencia. Total complementario 370. Se usan para identificar por ID, incluso sin conexión, con datos de tipo, nivel, ATK, ranura, nivel mínimo, slots y clases de referencia. Los datos del servidor siempre prevalecen.

La lista complementaria no se incorpora a las tablas de venta, compra, drops, ni recomendaciones de adquisición; precios cero y refinado deshabilitado para evitar decisiones basadas solo en el catálogo externo. Si se observa un arma equipada, el motor puede identificar su tipo y evaluar compatibilidad. El ATK de referencia no es confirmación del valor exacto del servidor. Se priorizan los parámetros vivos. La guitarra del Edén previamente corregida conserva sus valores locales. Los objetos desconocidos siguen siendo Unknown.

Fuentes:
- rAthena, db/pre-re/item_db_equip.yml, commit 4cd08b739035721b2cbffa0310dbbf0eac081d9d: https://github.com/rathena/rathena/blob/4cd08b739035721b2cbffa0310dbbf0eac081d9d/db/pre-re/item_db_equip.yml (base de referencia, GPL-3.0-or-later, copyright rAthena Development Team). Solo se extrajeron campos factuales de identificación, no código/scripts de juego. No implica disponibilidad en el servidor.
- iRO Wiki/iW Database, https://irowiki.org/wiki/Eden_Equipment y https://db.irowiki.org/db/item-info/ (IDs registrados en el JSON).
