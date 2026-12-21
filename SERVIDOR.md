# El programa del servidor · cómo se instala

La misma caza del celular, sin pantalla, en una máquina gratis de Oracle Cloud (fase 11 del plan; el programa, desde la v1.311; instalado
como servicio del sistema, desde la v1.313; en Oracle, desde la v1.314). Las cuentas que pongas ahí cazan solas: la máquina está siempre
prendida y el programa vuelve solo si algo falla o si la máquina se reinicia.

**Las 4 cuentas.** El juego deja 4 cuentas por persona, contando las que duermen. Entre el celular y el servidor son 4: una cuenta
juega en uno de los dos lados, nunca en los dos. Por ahora el celular no ve las del servidor (eso llega con la fase 11.3 y la 11.4):
se miran con `roidle`, en la máquina.

**Lo que hace falta:**
- una computadora (Windows, Mac o Linux) para crear la máquina y entrar a ella; después, solo para cambiar algo. Con el celular también
  se puede (paso 3), pero es más incómodo;
- una tarjeta de crédito, o de débito que funcione como de crédito, para que Oracle te verifique.

## Lo que cuesta: nada

Lo gratis para siempre de Oracle («Always Free»), en tu región de inicio:

- máquinas **ARM** (Ampere A1) que sumen hasta **2 procesadores (OCPU) y 12 GB** de memoria, y dos máquinas **AMD** chicas de 1 GB;
- **200 GB de disco** en total (cada máquina usa 50);
- **10 TB al mes** de lo que sale de las máquinas. La caza saca menos de 1 GB; `roidle` dice cuánto.

**La tarjeta no se cobra** mientras no pases la cuenta a pago: «Your credit card will not be charged unless you upgrade your account».
- Al verificarla, Oracle puede hacer una retención que el banco quita en 3 a 5 días.
- No acepta tarjetas prepagadas, virtuales ni de débito con NIP.
- Los primeros 30 días trae 300 USD de prueba para cosas que no son gratis. No hacen falta: al terminar, lo que se hizo con ellos se borra y
  lo gratis sigue.

**Lo que hay que cuidar:**

- **Que no parezca abandonada.** Oracle puede quitar las máquinas gratis que pasan 7 días con el procesador, la red y, en las ARM, la
  memoria por debajo del 20 %. En sus avisos dice que primero manda un correo, que las detiene y que se pueden volver a prender si hay
  lugar.
  - La caza casi no usa procesador ni red. Por eso la máquina va con **1 GB de memoria**: el sistema y el programa ocupan más del 20 %.
  - `roidle` dice cuánta memoria usa y avisa si es poca.
- **A veces no hay lugar** para las ARM gratis: «Out of host capacity». Oracle dice que es pasajero: se vuelve a intentar más tarde.

## 1. La cuenta

En **oracle.com/cloud/free**, el botón para empezar gratis (*Start for free*). Llena lo que pide:
- país, nombre y correo (llega un enlace para seguir);
- contraseña;
- el nombre de la cuenta en la nube;
- la **región de inicio**;
- dirección, teléfono y la tarjeta.

**Región de inicio:** **Brazil East (Sao Paulo)**, la más cerca del juego.
- **No se cambia después**, y las máquinas gratis van solo ahí.
- Si no aparece, elige la más cercana que haya.

Una cuenta gratis por persona: Oracle no deja hacer más.

En unos minutos llega el correo de que está lista. Entra en **cloud.oracle.com** con el nombre de la cuenta en la nube, tu correo y tu
contraseña.

## 2. La máquina

En la consola: menú **☰ › Recursos informáticos › Instancias › Crear instancia** (en inglés: *Compute › Instances › Create instance*). El
formulario puede ir por pasos («Siguiente»).

- **Nombre:** `roidle`.
- **Imagen:** «Cambiar imagen» › **Ubuntu** › **Canonical Ubuntu 24.04**, o una más nueva (la 22.04 trae un Java viejo) › «Seleccionar
  imagen».
- **Unidad** (*shape*): «Cambiar unidad» › **Ampere** › **VM.Standard.A1.Flex**.
  - Ahí mismo, **1 OCPU** y **1 GB** de memoria, y «Seleccionar unidad».
  - Tiene que llevar la etiqueta *Always Free*.
  - Si dice que la imagen no va con esa unidad, vuelve a «Cambiar imagen» y elige la de Ubuntu 24.04 para ARM (*aarch64*).
- **Claves SSH:** «Generar un par de claves para mí» › **Guardar clave privada** (*Save Private Key*). Baja un archivo como
  `ssh-key-2026-12-21.key`. **Guárdalo**: sin él no se entra a la máquina.
- **Red:** la que viene, una red nueva con una subred pública. Que quede marcado **asignar una dirección IPv4 pública**.
- **Disco:** el que viene.
- **Crear.**

En un par de minutos dice **En ejecución** (*Running*). En su página está su **dirección IP pública**: cuatro números con puntos, como
`150.230.12.34`. Anótala.

**Si dice «Out of host capacity»:** ahora no hay lugar para la ARM gratis en tu región.
- Oracle dice que es pasajero: «Crear» otra vez en un rato, o al otro día.
- Mientras, puedes usar la AMD gratis: **VM.Standard.E2.1.Micro**, con Ubuntu 24.04 normal.
  - Ahí la memoria no cuenta y la caza casi no usa procesador ni red, así que Oracle la puede quitar por poco uso (`roidle` lo recuerda).
  - Cuando haya lugar para la ARM, te pasas a ella.

## 3. Subir el programa y entrar

1. **Baja el programa** a tu computadora: en GitHub, en **Releases**, la última. Es `roidle-servidor-vNNN.jar` y está junto al APK.
2. **Abre una terminal:**
   - en Windows, **PowerShell** (en el menú Inicio, escribe «PowerShell»);
   - en Mac, **Terminal**.
3. **La primera vez, deja la clave en tu carpeta** con un nombre corto (pon el nombre de tu archivo):
   ```
   cd ~
   mv Downloads/ssh-key-2026-12-21.key roidle.key
   ```
   En Mac o Linux, además: `chmod 400 roidle.key`. Si no, `ssh` no la usa.
4. **Sube el programa.** Pon el número del archivo y la IP de tu máquina. La primera vez pregunta si confías en la máquina: escribe
   `yes`.
   ```
   scp -i roidle.key Downloads/roidle-servidor-vNNN.jar ubuntu@150.230.12.34:
   ```
5. **Entra:**
   ```
   ssh -i roidle.key ubuntu@150.230.12.34
   ```
   Desde aquí, lo que escribes corre en la máquina. Para salir: `exit`.

**Solo con el celular (Android):** la app **Termux** (de F-Droid) tiene las mismas órdenes.
- La primera vez: `pkg install openssh` y `termux-setup-storage`.
- Tus descargas quedan en `~/storage/downloads/`: úsalo donde dice `Downloads/`.
- Ctrl+D: la tecla CTRL de su barra y la d.

## 4. Java y el programa

En la máquina:

```
sudo apt-get update && sudo apt-get install -y default-jre-headless
sudo java -jar roidle-servidor-vNNN.jar instalar --zona America/Mexico_City
```

- Cambia `vNNN` por el número del archivo.
- Cambia `America/Mexico_City` por tu zona: `America/Bogota`, `America/Lima`, `America/Argentina/Buenos_Aires`, `Europe/Madrid`…
  La lista sale con `timedatectl list-timezones`.
- Con la zona van los días de la caza, como el tope de «Farmear el equipo» y el progreso de cada día, y las horas del registro.

Dice «Listo: el programa quedó instalado como servicio del sistema.». Ya no hace falta el `.jar` que subiste: el programa quedó en
`/opt/roidle`.

## 5. Las cuentas

La primera vez, con **una sola cuenta**: así se ve que el juego acepta la conexión desde Oracle Cloud.

1. **En el celular, primero apágalas:** Ajustes › Cuentas y grupos › toca la cuenta › «¿Dónde juega?» › **No se conecta**. Así no
   juegan en los dos lados a la vez.
2. **Cópialas:** Ajustes › **Guardar tus cuentas** › **Como lista**. Copia todas las que conoce la app y pégalas en una nota. Borra las
   que se quedan en el celular y copia lo que queda: solo las del servidor, hasta 4.
3. **Pégalas en la máquina:**
   ```
   roidle cuentas
   ```
   Pega, Enter y **Ctrl+D**. Dice cuáles quedaron (sin las contraseñas) y arranca la caza con ellas. Juegan juntas en un grupo: lo lleva
   la primera.

Las contraseñas quedan solo en la máquina, en una carpeta que únicamente lee el programa (`/var/lib/roidle`). Si las copiaste en una
nota, bórrala.

## 6. Cómo va

```
roidle
```

Muestra el servicio («anda»), la hora de la máquina, lo que salió de ella, cuánta memoria usa, las cuentas, qué hace la caza y lo último
del registro.

```
roidle registro
```

El registro mientras se escribe; **Ctrl+C** para dejar de verlo. Ahí se ve si las cuentas entraron al juego. Si no entran, pásame lo
que dice.

## Lo de todos los días

| Para | Escribe |
|---|---|
| Entrar a la máquina (en la terminal de tu computadora) | `ssh -i roidle.key ubuntu@TU_IP` |
| Ver cómo va | `roidle` |
| Ver el registro | `roidle registro` |
| Parar la caza (las cuentas se despiden del juego) | `roidle parar` |
| Que vuelva a cazar | `roidle arrancar` |
| Cambiar las cuentas | `roidle cuentas` (reemplaza a las de antes) |
| Actualizar el programa | sube el `.jar` nuevo (paso 3.4) y, en la máquina, `sudo java -jar roidle-servidor-vNNN.jar instalar` (la zona ya quedó) |
| Ver la ayuda | `roidle ayuda` |

Al actualizar, si cazaba, la caza vuelve a arrancar con el programa nuevo. Si la máquina se reinicia, o la prendes después de
detenerla, la caza arranca sola.

## Si algo no anda

- **`roidle` dice «detenido»:** le faltó algo (las cuentas) o algo falló. Abajo salen las cuentas y lo último del registro. Para que
  vuelva: `roidle arrancar`.
- **Falla 5 veces en media hora:** deja de intentar, para no entrar al juego una y otra vez. Cuando lo arregles: `roidle arrancar`.
- **«No hay cuentas en el servidor»:** `roidle cuentas`.
- **`roidle` dice «Ojo: la máquina usa solo el N % de su memoria»:** la máquina tiene más memoria de la que hace falta, y Oracle la podría
  contar como abandonada.
  - En la consola: la instancia › **Más acciones › Editar** › **Editar unidad**: 1 GB de memoria › **Guardar cambios**.
  - Se reinicia y la caza vuelve sola.
- **Oracle la detuvo** (avisa por correo): en la consola, la instancia › **Iniciar** (*Start*). La caza arranca sola. Si no hay lugar,
  vuelve a intentar más tarde.
- **`ssh` no conecta:** que la máquina diga «En ejecución» y que la IP sea la de su página.
- **`ssh` dice «Permission denied (publickey)»:** la clave no es la de esa máquina, o falta `ubuntu@` antes de la IP.
- **`ssh` dice «UNPROTECTED PRIVATE KEY FILE» o «Bad permissions»:**
  - en Mac o Linux: `chmod 400 roidle.key`;
  - en Windows: `icacls roidle.key /inheritance:r /grant:r "$($env:USERNAME):(R)"`.
- **Más detalle:** `sudo journalctl -u roidle -n 50`. Es lo que dijo el programa al arrancar y al fallar.

## Quitarlo

```
sudo java -jar /opt/roidle/roidle-servidor.jar desinstalar
```

Quita el servicio, el programa, la orden `roidle` y la carpeta **con tus cuentas**. También puedes terminar la máquina entera desde la
consola: la instancia › **Terminar** (*Terminate*), con su disco.

## Lo que deja en la máquina

- el usuario del sistema `roidle`, sin contraseña ni entrada: solo corre el programa;
- el programa, en `/opt/roidle/roidle-servidor.jar`;
- su carpeta, `/var/lib/roidle`: tus cuentas, lo guardado, `registro.log` y `estado.txt`, solo de ese usuario;
- el servicio del sistema, `/etc/systemd/system/roidle.service`:
  - arranca con la máquina;
  - vuelve al minuto si algo falla;
  - no vuelve si la caza se detuvo;
  - solo puede escribir en su carpeta;
- la orden `roidle`, en `/usr/local/bin/roidle`.

## En otra máquina

Desde el paso 4, todo es igual en cualquier máquina con Debian o Ubuntu y Java 17 o más nuevo.

- **Google Cloud:** cuesta unos 3,60 USD al mes, porque cobra la IP de la máquina (0,005 USD la hora).
  - La máquina: una e2-micro en us-east1, con Debian y disco estándar de 30 GB.
  - Su botón **SSH** abre la terminal en el navegador, y «Subir archivo» sube el programa.
  - Conviene una alerta de presupuesto de 5 USD.
  - `roidle` avisa si lo que sale pasa de 1 GB al mes, lo que Google da gratis.
- **Una computadora en casa,** prendida siempre.
