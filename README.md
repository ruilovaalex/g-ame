<p align="center">
  <img src="docs/img/banner.png" alt="G-AME: tu celular es el control de tu PC" width="100%">
</p>

<h3 align="center">
  <a href="https://github.com/ruilovaalex/g-ame/releases/latest">⬇ Descargar la última versión</a>
</h3>

<p align="center">
  <a href="#instalar">Instalar</a> ·
  <a href="#usar">Usar</a> ·
  <a href="CHANGELOG.md">Versiones</a> ·
  <a href="PENDIENTES.md">Lo que viene</a>
</p>

---

**G-AME** convierte un celular Android en un control de **Xbox** o **PlayStation**, o en **mouse y teclado**, para jugar en una PC con Windows: emuladores, juegos de navegador y más. Sin cables, por Wi-Fi.

## El control

| Xbox | PlayStation |
|:---:|:---:|
| <img src="docs/img/control-xbox.png" alt="Diseño Xbox"> | <img src="docs/img/control-playstation.png" alt="Diseño PlayStation"> |

| Arcade | Fútbol |
|:---:|:---:|
| <img src="docs/img/control-arcade.png" alt="Control arcade"> | <img src="docs/img/control-futbol.png" alt="Control de fútbol"> |

<sub>Ilustraciones del diseño de la app; C1 y C2 son botones combo opcionales.</sub>

## Lo que hace

| | | |
|:---:|---|---|
| <img src="docs/iconos/modo_b.png" width="44" alt=""> | **Varios controles** | Xbox, PlayStation, Arcade y Fútbol (FIFA / EA FC o eFootball), reconocidos como controles reales |
| <img src="docs/iconos/jugadores.png" width="44" alt=""> | **2 jugadores** | Un celular por jugador |
| <img src="docs/iconos/app.png" width="44" alt=""> | **Un toque** | La app encuentra tu PC; la primera vez pulsas *Permitir* |
| <img src="docs/iconos/stick.png" width="44" alt=""> | **Stick flotante** | Aparece donde pones el dedo |
| <img src="docs/iconos/combo.png" width="44" alt=""> | **Botones combo** | Hasta 4: a la vez, en secuencia o grabados jugando, y también con gestos. Apagados hasta que los actives |
| <img src="docs/iconos/ajustes.png" width="44" alt=""> | **Menú en partida** | Cambia de control o de ajustes sin desconectarte |
| <img src="docs/iconos/jugadores.png" width="44" alt=""> | **Pausa automática** | Si te llaman o se corta la señal, pulsa Start |
| <img src="docs/iconos/modo_a.png" width="44" alt=""> | **Tu nombre y tu color** | Jugador 1 azul, jugador 2 rojo |
| <img src="docs/iconos/ajustes.png" width="44" alt=""> | **Control inteligente** | Acomoda los botones a tus dedos con el uso |
| <img src="docs/iconos/vibracion.png" width="44" alt=""> | **Agitar** | Sacude el celular para mantener un botón |
| <img src="docs/iconos/vibracion.png" width="44" alt=""> | **Vibración a tu gusto** | Apagada, baja, media o alta |
| <img src="docs/iconos/mouse.png" width="44" alt=""> | **Mouse y teclado** | Para manejar la PC desde el sofá |
| <img src="docs/iconos/ajustes.png" width="44" alt=""> | **3 temas** | Ondas, Cristal y Plata |

## El receptor

<img src="docs/img/receptor.png" alt="Receptor de G-AME en sus tres temas" width="100%">

<sub>Imagen con datos de ejemplo.</sub>

## Instalar

Descarga los dos archivos desde la [última versión](https://github.com/ruilovaalex/g-ame/releases/latest).

### En la PC (Windows 10 u 11)
1. Instala [ViGEmBus](https://github.com/nefarius/ViGEmBus/releases), el driver del control virtual (el proyecto está retirado y ya no recibe actualizaciones).
2. Instala el [.NET 10 Desktop Runtime](https://dotnet.microsoft.com/download/dotnet/10.0).
3. Descomprime `G-AME-Receptor.zip` en una carpeta fija y abre `G-AME-Receptor.exe`.
4. Si Windows pregunta por el firewall, permítelo. Marca tu Wi-Fi de casa como red privada.

### En el celular (Android 7 o más nuevo)
Instala `G-AME.apk` (hay que permitir apps de origen desconocido).

## Usar
1. PC y celular en el mismo Wi-Fi.
2. Abre el receptor y la app.
3. Elige un control de la lista (Xbox, PlayStation, Arcade o Fútbol) o Mouse y teclado, y toca **Conectar a (nombre de tu PC)**.
4. La primera vez, pulsa **Permitir** en la PC.

**Ajustes** tiene cuatro pestañas: General, Control, Vibración y Combos. Durante la partida, **MENÚ** permite cambiar de control, abrir Ajustes o ir al inicio sin desconectarte.

> **Seguridad:** un celular permitido puede usar el mouse y el teclado de la PC y la conexión no va cifrada. Úsalo solo en tu red de casa y cierra el receptor cuando no juegues.
>
> Los botones combo pueden estar prohibidos en juegos en línea.

## Compilar

- **APK:** `.\compilar-apk.ps1`. Necesita JDK 17 en `%LOCALAPPDATA%\Android\jdk-17` y, en `%LOCALAPPDATA%\Android\Sdk`, `platforms/android-35` y `build-tools/35.0.0`. No usa Gradle.
- **Receptor** (SDK de .NET 10):

```powershell
dotnet publish receptor\Receptor.csproj -c Release -r win-x64 --self-contained false -p:PublishSingleFile=true -o entrega\receptor
```

- **Pruebas:** `pruebas\` simula celulares contra el receptor.
- **Imágenes:** `docs\generar-imagenes.ps1` y `G-AME-Receptor.exe --captura docs\img\receptor.png`.

<sub>Proyecto independiente, sin relación con Microsoft ni Sony. Xbox y PlayStation son marcas de sus dueños.</sub>
