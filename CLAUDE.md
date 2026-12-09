# Contexto para Claude

Lee este archivo y `PENDIENTES.md` antes de tocar nada.

## Qué es
El proyecto se llama **G-AME** (repositorio `ruilovaalex/g-ame`). El paquete Android sigue siendo `com.axel.controlmovil` para que las actualizaciones se instalen encima: no cambiarlo.

Un celular Android como control de Xbox 360, DualShock 4 o arcade (se presenta como Xbox), o como mouse y teclado, para una PC con Windows. Hasta 2 jugadores, por Wi-Fi. Versión actual: **0.11**.

## Cómo trabajar con Axel (dueño del proyecto)
- Habla en español, informal. Responder claro y sin tecnicismos innecesarios.
- Le gusta planear antes de construir y probar cada fase en su celular.
- Estilo visual: años 2000, PSP / PS2, cristal y cromo, sin logotipos oficiales y sin saturar.
- Commits y pull requests **sin** líneas `Co-Authored-By` ni atribución a Claude.
- Pedir permiso antes de descargar o instalar algo (nombre, origen y peso) y decir si se puede desinstalar.
- El Bluetooth está aplazado: no empezarlo hasta que lo pida.
- Trabajar siempre en `Escritorio\PROYECTOS\G-AME`. El APK y el receptor vigentes quedan en `entrega\` (el acceso directo del escritorio abre ese receptor: no mover la carpeta).
- Guardar cada cambio en Git: commit y push a `main`.

## Diseño (pedido por Axel)
Actuar como diseñador profesional: interfaz intuitiva y sin saturar.
- En el control solo va lo que se usa jugando; lo demás, en MENÚ o en Ajustes.
- Botones secundarios (Back, Guide, L3, R3, MENÚ) discretos.
- Ajustes se reparten en pestañas: General, Control, Vibración y Combos.
- Antes de añadir un botón a la pantalla, ver si cabe en el menú.

## Iconos
`docs/iconos/hoja.png` es la hoja original (3x3). `docs\recortar-iconos.ps1` genera `docs/iconos/` (portada y receptor) y `app/res/drawable-nodpi/` (app).

## Correo en los commits
El repositorio es público. Antes de hacer commit en una copia nueva: `git config user.email 188242738+ruilovaalex@users.noreply.github.com` (solo en este repositorio).

## Versiones
Numeración como en los videojuegos (pedido por Axel):
- `0.8.1`, `0.8.2`: arreglos y cambios pequeños.
- `0.9`, `0.10`: funciones nuevas.
- `1.0`: cuando Axel dé el programa por completo.

`versionCode` sube en 1 en cada publicación, sea grande o pequeña. La etiqueta es `vX.Y` o `vX.Y.Z`.
Cada versión: subir `versionCode`, `versionName` y `<Version>` del receptor, anotar en `CHANGELOG.md`, marcar en `PENDIENTES.md`, etiqueta `vX.Y` y Release con `G-AME.apk` y `G-AME-Receptor.zip`.

## Estructura
| Ruta | Contenido |
|---|---|
| `app/` | App Android en Java, sin librerías ni Gradle. Paquete `com.axel.controlmovil` |
| `app/src/.../Link.java` | Envío del control y búsqueda de la PC |
| `app/src/.../DeskLink.java`, `DeskScreen.java` | Mouse y teclado |
| `app/src/.../PadView.java` | Dibujo del control y toques |
| `app/src/.../SmartFit.java` | Aprende donde caen los dedos y acomoda botones |
| `app/src/.../HomeScreen.java`, `Theme.java` | Inicio y temas |
| `receptor/` | WinForms en .NET 10. `Server.cs` (red y permisos), `Player.cs` (control virtual), `Desktop.cs` (SendInput), `MainForm.cs` (ventana) |
| `app/src/.../SettingsScreen.java`, `Options.java`, `Haptics.java` | Ajustes: nombre, pausa, agitar, combos, gestos, stick flotante y vibración |
| `docs/` | Imgenes de la portada y su generador (repite las medidas de `PadView`) |
| `pruebas/` | Celulares simulados contra el receptor |
| `compilar-apk.ps1` | aapt2, javac, d8, zipalign y apksigner |

Los 3 temas (Ondas, Cristal, Plata) están duplicados en `Theme.java` y `MainForm.cs`: cambiar los dos.

## Protocolo (UDP, puerto 28410)
Todo mensaje empieza con `'C' 'M' 2 tipo`. Enteros en little-endian. `id` es un int32 aleatorio fijo por celular.

| Tipo | Sentido | Contenido |
|---|---|---|
| 1 | celular → PC | Buscar la PC |
| 0x81 | PC → celular | Nombre de la PC (UTF-8) |
| 2 | celular → PC | Estado, 28 bytes: `id`(4), 0(2), esPlayStation(1), opciones(1), botones(2), LT(1), RT(1), LX, LY, RX, RY (int16), secuencia(4) |
| 3 | celular → PC | Desconexión, mismo formato que 2 |
| 4 | celular → PC | Mouse/teclado, 20 bytes: `id`(4), 0(2), clase(1), arg(1), a(int16), b(int16), secuencia(4) |
| 5 | celular → PC | `id`(4) y nombre del celular |
| 0x82 | PC → celular | estado, jugador, motor grande, motor chico; con estado 0 sigue: juegoRespondió(1) y programa en pantalla (UTF-8, hasta 50 bytes) |

- Fútbol usa el esquema por defecto del juego. FIFA / EA FC: A pase, B tiro, Y hueco, X centro. eFootball: A pase, X tiro, Y hueco, B centro. RT correr en ambos.
- El celular puede cambiar esPlayStation sin desconectarse: la PC reemplaza el control virtual en el mismo puesto.
- Opciones (byte 11): bit 0 = pausa automática activada; bit 1 = interrumpido (solo en tipo 3): la PC pulsa Start y guarda el sitio.
- Estado de la respuesta: 0 bien, 2 lleno, 3 pendiente de permiso, 4 rechazado.
- Bits de botones: A, B, X, Y, LB, RB, Back, Start, L3, R3, Arriba, Abajo, Izquierda, Derecha, Guide (0 a 14).
- Clase en tipo 4: 0 mantener viva, 1 mover (a, b), 2 clic (arg 0 izq. o 1 der.; a 1 = apretado), 3 rueda (a), 4 letra UTF-16 (a), 5 tecla (arg = código virtual, solo las de la lista en `Desktop.cs`).
- Clics y teclas se envían 3 veces; la PC descarta copias por secuencia.
- Si cambia el protocolo, subir el número de versión: APK y receptor deben coincidir.

## Compilar y probar

```powershell
.\compilar-apk.ps1
```

```powershell
dotnet publish receptor\Receptor.csproj -c Release -r win-x64 --self-contained false -p:PublishSingleFile=true -o entrega\receptor
```

```powershell
.\pruebas\prueba.ps1 -Exe (Resolve-Path .\entrega\receptor\G-AME-Receptor.exe).Path
```

- Cerrar el receptor antes de compilarlo o probarlo.
- `G-AME-Receptor.exe --captura salida.png` dibuja los 3 temas en una imagen.
- La pantalla de la app no se puede probar desde la PC: la prueba Axel en su celular.
- Subir `versionCode` y `versionName` en `AndroidManifest.xml` en cada versión.

## Herramientas
- JDK 17 (Temurin) en `%LOCALAPPDATA%\Android\jdk-17`.
- SDK en `%LOCALAPPDATA%\Android\Sdk`. Las herramientas nuevas de Google se instalan con `cmdline-tools\latest\bin\android.exe --no-metrics --sdk=<ruta> sdk install platforms/android-35 build-tools/35.0.0` (hay que aceptar la licencia).
- Firma: `%USERPROFILE%\.android\debug.keystore`. **No borrarla ni subirla**: sin ella la app nueva no se instala encima de la anterior.
- Para limpiar: `%LOCALAPPDATA%\Android`, `%USERPROFILE%\.android\cli` y `%USERPROFILE%\.android\bin`. **No tocar** `%USERPROFILE%\.android\avd`: es de otra cosa.
- ViGEmBus 1.22.0 instalado (proyecto retirado). Se necesita para jugar.

## Cosas que ya dieron problemas
- El Wi-Fi "ITS 3" (institución) no deja que los equipos se vean entre sí: la búsqueda no encuentra la PC. Alternativas: punto de acceso del celular o cable USB (compartir internet por USB).
- Cable USB en la PC de Axel: el adaptador "Remote NDIS based Internet Sharing Device" aparece con error de inicio (código 10) en Windows 11 build 26100; se arregla eligiendo a mano el controlador en el Administrador de dispositivos.
- La prueba del botón Permitir falla si otra ventana tapa el receptor (WinForms ignora el clic); el script la pone al frente.
- Windows PowerShell 5.1 lee mal las tildes en `.ps1` sin BOM: escribir los scripts sin tildes.
- Un servicio `ViGEmBus` puede existir sin el driver activo: comprobar que está en ejecución.
- La prueba de teclado automática no logra el foco de la ventana: el teclado sigue sin verificar.
- La conexión no va cifrada y el permiso se basa en el `id`: suficiente para red de casa, no para redes ajenas.
