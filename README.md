# Control Móvil

Convierte un celular Android en un control de **Xbox** o **PlayStation**, o en **mouse y teclado**, para una PC con Windows. Funciona por Wi-Fi y admite 2 jugadores.

## Instalar

Descarga los dos archivos desde **Releases**.

### En la PC (Windows 10 u 11)
1. Instala [ViGEmBus](https://github.com/nefarius/ViGEmBus/releases), el driver del control virtual (el proyecto está retirado y ya no recibe actualizaciones).
2. Instala el [.NET 10 Desktop Runtime](https://dotnet.microsoft.com/download/dotnet/10.0).
3. Descomprime `ReceptorControl.zip` en una carpeta fija y abre `ReceptorControl.exe`.
4. Si Windows pregunta por el firewall, permítelo. Marca tu Wi-Fi de casa como red privada.

### En el celular (Android 7 o más nuevo)
1. Instala `ControlMovil.apk` (hay que permitir apps de origen desconocido).

## Usar
1. PC y celular en el mismo Wi-Fi.
2. Abre el receptor y la app.
3. Elige Xbox, PlayStation o Mouse y teclado, y toca **Conectar a (nombre de tu PC)**.
4. La primera vez, pulsa **Permitir** en la PC.

Hay 3 temas: Ondas, Cristal y Plata.

> Un celular permitido puede usar el mouse y el teclado de la PC. La conexión no va cifrada: úsalo solo en tu red de casa y cierra el receptor cuando no juegues.

## Compilar

- **APK:** `.\compilar-apk.ps1`. Necesita JDK 17 en `%LOCALAPPDATA%\Android\jdk-17` y, en `%LOCALAPPDATA%\Android\Sdk`, `platforms/android-35` y `build-tools/35.0.0`. No usa Gradle.
- **Receptor:** necesita el SDK de .NET 10.

```powershell
dotnet publish receptor\Receptor.csproj -c Release -r win-x64 --self-contained false -p:PublishSingleFile=true -o entrega\receptor
```

- **Pruebas:** `pruebas\` simula celulares contra el receptor. Cierra antes el receptor abierto; mueven el puntero un momento.

## Pendiente
- Bluetooth.
- Mover y agrandar botones, gatillos graduales y sensibilidad de los sticks.
- Más adelante: usarlo en TV y en PC sin instalar nada.
