# Pendientes

Lista viva: al terminar algo se marca, y las ideas nuevas se anotan aquí.

## Bluetooth (aplazado)

### Con el receptor (primero)
- [ ] Conexión por Bluetooth (RFCOMM) entre la app y el receptor, sin depender del Wi-Fi.
- [ ] Que siga siendo un control de Xbox o PlayStation, con mouse y teclado.
- [ ] Emparejar una sola vez; después, el mismo botón de conectar.
- [ ] Delimitar los mensajes: RFCOMM es un flujo continuo, no paquetes sueltos como UDP.
- [ ] Medir la demora frente a Wi-Fi.
- [ ] Probar 2 celulares a la vez.

La PC de desarrollo ya tiene adaptador Bluetooth.

### Directo, sin instalar nada (para TV y cualquier PC)
- [ ] Usar `BluetoothHidDevice` (Android 9 o más nuevo) para que el celular sea un mando.
- [ ] Comprobar antes que el celular admite ese perfil (sin verificar).
- [ ] Se reconoce como mando genérico, no como Xbox: algunos juegos piden asignar botones.
- [ ] En TV Samsung o LG no hay confirmación de que funcione; probar en la TV concreta.

## Pulido del control
- [ ] Mover y agrandar botones, y guardar la distribución.
- [ ] Gatillos graduales (hoy son de todo o nada).
- [ ] Ajuste de sensibilidad y zona muerta de los sticks.
- [ ] Mejorar el diseño visual de Xbox, PlayStation y mouse.
- [ ] Cambiar entre control y mouse sin volver al inicio.

## Implementadas en la 0.5
- [x] **Iconos nuevos estilo PS2** en la app, el receptor y la portada.

## Implementadas en la 0.4
Listas en el código; falta que Axel las pruebe en su celular.
- [x] **Botones combo** (un toque lanza varios botones). Opcionales: apagados por defecto y configurables desde el menú de la app; solo aparecen si el usuario los activa. Usar jugando solo o entre amigos: algunos juegos en línea los prohíben.
- [x] **Stick flotante:** aparece donde se pone el dedo.
- [x] **Intensidad de vibración:** subir, bajar o apagar.

## Elegidas para la próxima versión
Axel avisa con "listo" cuando se empiece; hasta entonces solo se anotan ideas.
- [ ] **Control desde el navegador:** el invitado escanea un QR y juega sin instalar nada (también iPhone; Safari no permite vibrar).
- [ ] **Gestos para ataques:** deslizar o hacer un círculo lanza un combo.
- [ ] **Vibración con el sonido** de la PC, para juegos sin vibración.
- [ ] **Agitar para cargar:** sacudir mantiene un botón.
- [ ] **Color por jugador:** el 1 azul y el 2 rojo.
- [ ] **Modo cable USB** para la menor demora.
- [ ] **Stick dentro de los combos** (hoy solo usan la cruceta).
- [ ] **QR en el receptor** para descargar la app.
- [ ] **Probador de botones** en el receptor.
- [ ] **Arranque y sonidos estilo PS2** (propios, sin copiar los originales).
- [ ] **Grabar combos jugando**, con sus tiempos.
- [ ] **Fondo con foto propia** como tema.
- [ ] **Conexión cifrada** entre app y receptor (cambia la versión del protocolo).

## Mejoras de uso elegidas
- [ ] **Instalador:** un solo archivo para el receptor y lo que necesita (.NET 10 y ViGEmBus).
- [ ] **Indicador de señal:** mostrar la demora para saber si el problema es el Wi-Fi.
- [ ] **Modo ahorro:** pantalla oscura mientras se juega, para gastar menos batería.

## Guardadas (no por ahora)
No están descartadas; no empezarlas hasta que Axel las pida.
- [ ] **Biblioteca de juegos** con carátulas en el celular.
- [ ] **Ver el juego en el celular.**
- [ ] **Gritar el ataque** por el micrófono.
- [ ] **Botones de volumen como gatillos.**
- [ ] **Modo retro** (NES, SNES, Sega).
- [ ] **Modo zurdo.**
- [ ] **Gua de primera vez.**
- [ ] **Versión en inglés.**
- [ ] **Perfiles por juego:** guardar botones, tema y modo.
- [ ] **Turbo:** mantener presionado repite el botón.
- [ ] **Volante con inclinación** para juegos de carreras.
- [ ] **Receptor al encender la PC** (casilla de inicio automático).
- [ ] **Aviso de actualización** en la app (con el repositorio privado hay que resolver el acceso).
- [ ] **Control multimedia:** pausa, siguiente y volumen.
- [ ] **Atajos de PC** para abrir juegos o programas.
- [ ] **Control para presentaciones:** pasar diapositivas.
- [ ] **4 jugadores.**

## Ideas para más adelante
- [ ] Que los botones del control pulsen teclas, para juegos que solo aceptan teclado.
- [ ] Giroscopio para apuntar.

## Por comprobar en un celular real
- [x] Modo PlayStation (probado, sin problemas).
- [ ] Teclado: escribir, borrar, Enter, tildes y ñ.
- [ ] Reconexión al volver a la app o al cambiar la IP de la PC.
- [ ] Dos celulares reales a la vez (solo se probó con simulados).
- [ ] Vibración enviada por un juego.

## Al cerrar el proyecto
- [ ] Publicar la versión final en Releases.
- [ ] Dejar el receptor instalado en una carpeta fija de la PC.
- [ ] Borrar las herramientas de compilación (ver `CLAUDE.md`).
