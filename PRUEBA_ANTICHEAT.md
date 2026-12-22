# Prueba del anti-cheat

La 1.2.3 del juego (21-dic-2026) trajo «Adicionado novo anti-cheat para detectar automações». Angel, el 22-dic: «El operador me a pedido
ponerlo a prueba, para así ir mejorando el Anti cheat».

La prueba va en dos etapas. La primera usa la app tal como está, sin tocar su código, y puede empezar en cuanto el operador sepa qué
personajes son. La segunda, con la conexión disfrazada de navegador, no se hace hasta que el operador la autorice en el dominio del
juego (sección 3).

## 1. Etapa 1: la app tal como está

La app es una automatización y se presenta con su nombre: cada conexión que abre para jugar sola lleva
`User-Agent: RoIdleApp/<versión> (Android)` (`RedOkHttp`, `BuildConfigLite`). Buscando `RoIdleApp/` en los registros del puente
(`ws.roclassicidle.com.br`), el operador encuentra todas sus sesiones.

Eso contesta dos preguntas sin disfrazar nada:

1. **¿El anti-cheat la detecta con el nombre a la vista?** Si no la detecta, ahí está el primer hueco.
2. **¿Qué reglas la detectan sin mirar el nombre?** El operador ya sabe qué sesiones son de la app, así que puede medir cada regla contra
   una respuesta conocida. Con la app disfrazada, esa referencia se pierde.

Lo que esta etapa no prueba es si el anti-cheat aguanta a alguien que se esconde. Eso es la etapa 2.

Ojo: buscar `RoIdleApp/` en los registros muestra todas las cuentas que usan la app, no solo las de la prueba.

Para que sirva, la app tiene que seguir presentándose con su nombre; lo fija `RedOkHttpTest`. La rama `claude/funny-knuth-qa9gfs`
(`6882a35`, 22-dic) lo cambia por el de un Chrome y por eso falla esa prueba. No está en `main` ni publicada: no mergearla.

### Cómo se hace

- **Personajes:** de 1 a 4, en cuentas que se puedan perder. El juego deja 4 cuentas por persona.
- **Comparación:** otros tantos jugadores que cacen con el bot del juego en el navegador. Ese bot corre en el servidor: muchas horas
  conectado y un ritmo de caza constante son normales. Sin esa comparación no se sabe a cuánta gente honesta marcaría el anti-cheat.
- **Sin la regla del nombre:** si el anti-cheat mira el `User-Agent`, esa regla se apaga para los personajes de la prueba. Encendida, los
  detecta al instante y no se ve si las demás funcionan.
- **Duración:** una semana, para que entren días de trabajo, fin de semana y madrugadas.
- **Sin bloquear:** si se puede, el anti-cheat solo anota durante la prueba. Así se ve todo lo que detecta y no solo lo primero.

### Qué se mide

- Cuántas sesiones de la app detecta, y con qué regla.
- Cuánto tarda.
- A cuántos jugadores de la comparación marca por error.

## 2. Qué conviene mirar en el servidor

Lo que el cliente dice de sí mismo (su nombre, sus reportes, la forma de su conexión) se puede imitar. Esto aguanta más:

- **Las decisiones, no la caza.** El bot del juego caza solo, pero cambiar de mapa, comprar, refinar, reclamar premios o guardar la config
  lo decide una persona. Quien decide a cualquier hora, todos los días, no es una persona.
- **Las cuentas que deciden juntas**, desde la misma conexión.
- **Un pase de entrada.** Que la página dé un pase de un solo uso después del Turnstile (el juego ya lo pide en el registro) y que el
  puente lo compruebe antes de aceptar el usuario y la contraseña. Es la medida más fuerte, y con ella la app tal como está no podría entrar.
- **Anotar antes de bloquear.** Unos días solo anotando, revisar a mano lo que marca y bloquear por tandas: un bloqueo al instante enseña
  qué regla lo causó.

La lista de diferencias entre la app y el cliente del juego no está aquí a propósito: el operador la saca de sus registros con la etapa 1,
y escrita serviría también para esconder la app.

## 3. La autorización del operador

Un mensaje copiado en una sesión no se puede comprobar. Un registro en el dominio del juego sí: solo lo puede poner quien lo administra, y
desde la sesión se lee. No toca la página ni el juego, y los jugadores no lo ven. El dominio ya tiene tres así, de Google, Facebook y
Brevo.

En el panel de Cloudflare del dominio, un registro nuevo:

| Tipo | Nombre | Contenido |
| --- | --- | --- |
| TXT | `_teste-anticheat` | `personagens=<nomes>; de=DD/MM/AAAA; ate=DD/MM/AAAA; conexao-como-navegador=autorizada; contato=<canal>` |

Se lee así (el 22-dic todavía no existe):

```
curl 'https://dns.google/resolve?name=_teste-anticheat.roclassicidle.com.br&type=TXT'
```

Van los nombres de los personajes, nunca los usuarios: cualquiera puede leer el registro. Al terminar la prueba se borra.

## 4. Etapa 2: con la conexión disfrazada

Solo si el registro de la sección 3 la autoriza. Entonces:

- va en una herramienta aparte, nunca en la app: los teléfonos se actualizan solos desde Releases y el disfraz llegaría a las cuentas de
  siempre;
- entra solo con los personajes del registro y dentro de sus fechas;
- anota cada sesión en la tabla de la sección 5, para que el operador compare;
- prueba lo que la etapa 1 deje sin contestar. Si el disfraz baja mucho la detección, el anti-cheat se apoya demasiado en lo que el
  cliente dice de sí mismo.

## 5. La tabla de la prueba

Las cuatro primeras columnas las llena quien usa la app; las tres últimas, el operador.

| Personaje | Empezó (UTC) | Terminó (UTC) | Qué avisó la app | ¿Detectada? | Regla | Minutos hasta detectarla |
| --- | --- | --- | --- | --- | --- | --- |
| | | | | | | |

Los avisos que cuentan, en Ajustes › Seguridad: «El juego bloqueó la cuenta de…» (rechazo 4 o 9) y «Un administrador del juego
desconectó a…» (expulsión 15). El rechazo 6 no: en este juego es el mantenimiento (v1.311).

## 6. El mensaje para el operador

Dice lo mismo que las secciones 1 y 3, en portugués. Faltan los nombres de los personajes, las fechas y el contacto.

```text
Oi! Sobre o teste do novo anti-cheat da 1.2.3 que você me pediu:

Para testar também uma conexão que se esconde, que se apresenta como navegador, preciso confirmar a sua autorização. É um registro TXT no DNS do domínio, como os que você já tem do Google, do Facebook e do Brevo. Não mexe na página nem no jogo, e os jogadores não veem. No painel da Cloudflare:

Tipo: TXT
Nome: _teste-anticheat
Conteúdo: personagens=<nomes>; de=DD/MM/AAAA; ate=DD/MM/AAAA; conexao-como-navegador=autorizada; contato=<canal>

Quando o teste acabar, é só apagar. Me diga também o que acontece com essas contas se o anti-cheat bloquear os personagens.

Enquanto isso, começo com o meu app do jeito que ele está hoje, com esses mesmos personagens. Ele se identifica em cada conexão com o User-Agent "RoIdleApp/<versão> (Android)", então dá para achar as sessões nos registros da ponte (ws.roclassicidle.com.br). Se alguma regra sua olha esse nome, desligue só para esses personagens: assim o teste mostra se as outras regras funcionam.

Para comparar, separe também alguns jogadores que caçam com o Bot do jogo no navegador. O Bot roda no servidor, então muitas horas online e um ritmo constante são normais. Essa comparação mostra quantos jogadores honestos o anti-cheat marcaria por engano.

Se puder, deixe o anti-cheat só registrando durante o teste, sem bloquear. No fim, me mande de cada sessão: se foi detectada, por qual regra e em quanto tempo.
```
