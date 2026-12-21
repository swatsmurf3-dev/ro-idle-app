# El programa del servidor · cómo se instala

La misma caza del celular, sin pantalla, en una máquina de Google Cloud (fase 11 del plan; el programa, desde la v1.311; instalado
como servicio del sistema, desde la v1.313). Las cuentas que pongas ahí cazan solas: la máquina está siempre prendida y el programa
vuelve solo si algo falla o si la máquina se reinicia.

**Las 4 cuentas.** El juego deja 4 cuentas por persona, contando las que duermen. Entre el celular y el servidor son 4: una cuenta
juega en uno de los dos lados, nunca en los dos. Por ahora el celular no ve las del servidor (eso llega con la fase 11.3 y la 11.4):
se miran con `roidle`, en la máquina.

## Lo que cuesta

Lo gratis de Google Cloud (su «nivel gratuito», mientras no pases de esto):

- una máquina **e2-micro** encendida todo el mes, en **us-west1**, **us-central1** o **us-east1**;
- **30 GB de disco estándar** (el «equilibrado», que viene marcado, se cobra);
- **1 GB al mes** de lo que sale de la máquina. `roidle` dice cuánto salió y a qué ritmo va.

Lo que **no** es gratis: la **dirección IP externa** de la máquina, la que necesita para salir a internet y llegar al juego. Google la
cobra a 0,005 USD la hora mientras la máquina está encendida (de gratis da 1 hora al mes): unos **3,60 USD al mes**. Las páginas de lo
gratis no la nombran; la de precios de la red, sí. A los 2 o 3 días mira **Facturación › Informes**: ahí sale lo que cobra de verdad.

Pon una **alerta de presupuesto** (Facturación › Presupuestos y alertas) de **5 USD al mes**: con la IP llega a unos 3,60, y si algo se
saliera de lo esperado te avisa por correo.

## 1. La máquina

En la consola de Google Cloud: **Compute Engine › Instancias de VM › Crear instancia**.

- **Nombre:** `roidle`.
- **Región:** `us-east1` (Carolina del Sur): de las tres gratis, la más cerca del juego, que está en Brasil. La zona, cualquiera.
- **Tipo de máquina:** serie **E2**, **e2-micro** (en «Núcleo compartido»).
- **Disco de arranque:** «Cambiar». El sistema, **Debian** (el que viene) o Ubuntu. El tipo, **Disco persistente estándar**, de
  **30 GB**. «Seleccionar».
- **Firewall:** nada marcado. El programa no recibe conexiones, solo las hace.
- **Crear.**

## 2. Java

En la lista de instancias, el botón **SSH** de la máquina abre una ventana con su terminal. Ahí:

```
sudo apt-get update && sudo apt-get install -y default-jre-headless
```

## 3. El programa

1. En GitHub, en **Releases**, la última: baja `roidle-servidor-vNNN.jar` (está junto al APK).
2. En la ventana de SSH, arriba: **Subir archivo**, y elige el `.jar`.
3. Instálalo con tu zona horaria (con ella van los días de la caza, como el tope de «Farmear el equipo» y el progreso de cada día, y
   las horas del registro):
   ```
   sudo java -jar roidle-servidor-vNNN.jar instalar --zona America/Mexico_City
   ```
   Cambia `vNNN` por el número del archivo y `America/Mexico_City` por tu zona (`America/Bogota`, `America/Lima`,
   `America/Argentina/Buenos_Aires`, `Europe/Madrid`…; la lista: `timedatectl list-timezones`).

Dice «Listo: el programa quedó instalado como servicio del sistema.». Ya no hace falta el `.jar` que subiste: el programa quedó en
`/opt/roidle`.

## 4. Las cuentas

La primera vez, con **una sola cuenta**: así se ve que el juego acepta la conexión desde Google Cloud.

1. **En el celular, primero apágalas:** Ajustes › Cuentas y grupos › toca la cuenta › «¿Dónde juega?» › **No se conecta**. Así no
   juegan en los dos lados a la vez.
2. **Cópialas:** Ajustes › **Guardar tus cuentas** › **Como lista**. Copia todas las que conoce la app: pégalas en una nota, borra las que
   se quedan en el celular y copia lo que queda (solo las del servidor, hasta 4).
3. **Pégalas en la máquina:**
   ```
   roidle cuentas
   ```
   Pega, Enter y **Ctrl+D**. Dice cuáles quedaron (sin las contraseñas) y arranca la caza con ellas. Juegan juntas en un grupo: lo lleva
   la primera.

Las contraseñas quedan solo en la máquina, en una carpeta que únicamente lee el programa (`/var/lib/roidle`). Si las copiaste en una
nota, bórrala.

## 5. Cómo va

```
roidle
```

El servicio («anda»), la hora de la máquina, lo que salió de ella, las cuentas, qué hace la caza y lo último del registro.

```
roidle registro
```

El registro mientras se escribe; **Ctrl+C** para dejar de verlo. Ahí se ve si las cuentas entraron al juego. Si no entran, pásame lo
que dice.

## Lo de todos los días

| Para | Escribe |
|---|---|
| Ver cómo va | `roidle` |
| Ver el registro | `roidle registro` |
| Parar la caza (las cuentas se despiden del juego) | `roidle parar` |
| Que vuelva a cazar | `roidle arrancar` |
| Cambiar las cuentas | `roidle cuentas` (reemplaza a las de antes) |
| Actualizar el programa | baja el `.jar` nuevo, súbelo y `sudo java -jar roidle-servidor-vNNN.jar instalar` (la zona ya quedó) |
| Ver la ayuda | `roidle ayuda` |

Al actualizar, si cazaba, la caza vuelve a arrancar con el programa nuevo. Si apagas la máquina desde la consola (**Detener**), no
cobra la IP mientras esté apagada; al prenderla, la caza arranca sola.

## Si algo no anda

- **`roidle` dice «detenido»:** le faltó algo (las cuentas) o algo falló. Abajo salen las cuentas y lo último del registro. Para que
  vuelva: `roidle arrancar`.
- **Falla 5 veces en media hora:** deja de intentar, para no entrar al juego una y otra vez. Cuando lo arregles: `roidle arrancar`.
- **«No hay cuentas en el servidor»:** `roidle cuentas`.
- **Más detalle:** `sudo journalctl -u roidle -n 50` (lo que dijo el programa al arrancar y al fallar).

## Quitarlo

```
sudo java -jar /opt/roidle/roidle-servidor.jar desinstalar
```

Quita el servicio, el programa, la orden `roidle` y la carpeta **con tus cuentas**. O borra la máquina entera desde la consola
(**Borrar**): ya no cobra nada.

## Lo que deja en la máquina

- el usuario del sistema `roidle`, sin contraseña ni entrada: solo corre el programa;
- el programa, en `/opt/roidle/roidle-servidor.jar`;
- su carpeta, `/var/lib/roidle`: tus cuentas, lo guardado, `registro.log` y `estado.txt`, solo de ese usuario;
- el servicio del sistema, `/etc/systemd/system/roidle.service`: arranca con la máquina, vuelve al minuto si algo falla, no vuelve si
  la caza se detuvo y solo puede escribir en su carpeta;
- la orden `roidle`, en `/usr/local/bin/roidle`.
