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
- [x] Cambiar entre control y mouse sin volver al inicio (0.8).

## Implementadas en la 0.5
- [x] **Iconos nuevos estilo PS2** en la app, el receptor y la portada.

## Implementadas en la 0.4
Listas en el código; falta que Axel las pruebe en su celular.
- [x] **Botones combo** (un toque lanza varios botones). Opcionales: apagados por defecto y configurables desde el menú de la app; solo aparecen si el usuario los activa. Usar jugando solo o entre amigos: algunos juegos en línea los prohíben.
- [x] **Stick flotante:** aparece donde se pone el dedo.
- [x] **Intensidad de vibración:** subir, bajar o apagar.

## Implementadas en la 0.11
Falta probarlas en el celular. El cable USB no se pudo probar: en la PC de Axel el adaptador "Remote NDIS" da error de inicio (código 10).
- [x] **Conectar sin Wi-Fi:** búsqueda equipo por equipo, pista según la conexión y IP a mano más clara.
- [x] **Receptor muestra sus direcciones** (cable USB, Wi-Fi).
- [ ] Arreglar el controlador RNDIS en Windows 11 (Administrador de dispositivos: actualizar controlador y elegir "Remote NDIS Compatible Device" o "USB RNDIS6 Adapter" de la lista de Microsoft), o usar el punto de acceso del celular.

## Implementadas en la 0.10.1
- [x] Aviso de que el control ya funciona (falta probarlo en el celular y con un juego real).

## Implementadas en la 0.10
Falta que Axel las pruebe en su celular y con el juego.
- [x] **Interruptor ataque/defensa** en fútbol.
- [x] **Botones de celebración** según el juego (eFootball: sin comandos documentados, usa combos grabados).
- [x] **Control inteligente** que se ajusta a tus manos tras un tiempo de juego.
- [x] **Sonido al conectar o desconectar** un jugador.
- [x] **Rediseño para no sobrecargar** la app y el receptor.

## Implementadas en la 0.9
Falta que Axel las pruebe en su celular y con el juego.
- [x] **Control de fútbol** (FIFA / EA FC y eFootball).
- [x] **Vibración distinta para cada botón.**
- [x] **Bienvenida con tu nombre y tu color.**

## Anotadas por Axel para después
- [ ] **Código por PC:** cada receptor muestra su propio código y con él el celular elige y controla esa PC. En la misma red Wi-Fi es sencillo; desde otra red haría falta un servidor intermedio y cifrado (decidir antes de construir).
- [ ] **Pasar la ventana a la TV** o al segundo monitor.
- [ ] **Estado de la PC:** temperatura y uso mientras juegas.
- [ ] **Escáner:** foto de un documento que aparece en la PC.
- [ ] **Respaldo de ajustes** para no perderlos al cambiar de celular.
- [ ] **Temas de temporada:** Navidad, Halloween y otras festividades.

## Implementadas en la 0.8
Falta que Axel las pruebe en su celular.
- [x] **Cambiar de control desde MENÚ** sin desconectarse.
- [x] **Ir al inicio sin desconectarse.**

## Implementadas en la 0.7
Falta que Axel las pruebe en su celular.
- [x] **Control arcade** (palanca y 8 botones).
- [x] **Lista de controles** en el inicio, para sumar más sin saturar.

## Implementadas en la 0.6
Listas en el código; la parte de la PC se probó con celulares simulados. Falta que Axel las pruebe en su celular.
- [x] **Pausa automática** si un celular se desconecta o entra una llamada.
- [x] **Ajustes sin desconectarte** (menú en partida).
- [x] **Nombre de jugador.**
- [x] **Color por jugador:** el 1 azul y el 2 rojo.
- [x] **Stick dentro de los combos.**
- [x] **Grabar combos jugando**, con sus tiempos.
- [x] **Gestos para ataques.**
- [x] **Agitar para cargar.**
- [x] **Probador de botones** en el receptor.

## Próxima tanda: conectar
- [ ] **Receptor que se actualiza solo.**
- [ ] **QR en el receptor** para descargar la app.
- [ ] **Control desde el navegador:** el invitado escanea un QR y juega sin instalar nada (también iPhone; Safari no permite vibrar).
- [ ] **Modo cable USB** para la menor demora.
- [ ] **Conexión cifrada** entre app y receptor (cambia la versión del protocolo).
- [ ] **Instalador** e **indicador de señal** (ver abajo).

## Próxima tanda: estilo
- [ ] **Arranque y sonidos estilo PS2** (propios, sin copiar los originales).
- [ ] **Fondo con foto propia** como tema.
- [ ] **Vibración con el sonido** de la PC, para juegos sin vibración.
- [ ] **Modo ahorro** (ver abajo).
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

## Propuestas sin decidir
Ofrecidas a Axel; no las ha elegido.
- [ ] Ayuda "¿Por qué no conecta?".
- [ ] Salir manteniendo presionado MENÚ.
- [ ] Jugar sin interrupciones (notificaciones).
- [ ] Intercambiar jugador 1 y 2.
- [ ] Guardar y cargar partida, captura y clip, marcador de torneo.
- [ ] Batería del celular en el receptor.
- [ ] Página web del proyecto en GitHub Pages.

## Elegidas de mouse y juego (versión por decidir)
- [ ] **Dictar por voz** en vez de escribir.
- [ ] **Modo vertical** para usar el mouse y teclado con una mano.
- [ ] **Modo disparos:** stick izquierdo como WASD y derecho como mouse, para juegos sin soporte de control.
## Ideas de mouse, teclado y extras (sin decidir)
Los números son los que se le dieron a Axel para elegir.
- [ ] 1. Velocidad del puntero ajustable.
- [ ] 2. Doble toque y arrastrar.
- [ ] 3. Pellizcar para hacer zoom.
- [ ] 4. Gestos de tres dedos: cambiar de ventana y ver el escritorio.
- [ ] 5. Puntero por movimiento: apuntar moviendo el celular.
- [ ] 6. Botones de copiar, pegar, deshacer y cambiar de ventana.
- [ ] 8. Modo película: pausa, adelantar, volumen y pantalla completa (se une con "Control multimedia").
- [ ] 9. Mandar un enlace o texto del celular a la PC con "Compartir".
- [ ] 11. Apagar o suspender la PC, con confirmación.
- [ ] 12. Encender la PC desde el celular (depende de que la PC lo permita).
- [ ] 14. Compartir combos y ajustes con un amigo por QR.
- [ ] 15. Acceso directo en el celular que conecte y abra el control de una vez.
- [ ] 16. Tiempo jugado por cada jugador.
- [ ] 18. Rueda de ataques: mantener un botón y deslizar para elegir entre varios combos.
- [ ] 19. Botón "cambio": mientras se mantiene, los demás botones hacen otra cosa.
- [ ] 20. Invitado solo control: ese celular no puede usar mouse ni teclado.
- [ ] 21. Fila de espera: un tercer celular entra cuando alguien cede su turno.
- [ ] 22. Modo concurso: los celulares como pulsadores para ver quién responde primero.
- [ ] 23. El receptor reconoce el juego abierto y carga su perfil (se une con "Perfiles por juego").
- [ ] 24. Elegir tu propio color para el control.
- [ ] 25. Modo baile o ritmo: cuatro flechas grandes.
- [ ] 26. Aviso para descansar después de un rato jugando.
- [ ] 28. Crear tu propio control: elegir botones y posiciones, y guardarlo en la lista.
- [ ] 29. Arcade con símbolos de PlayStation.
- [ ] 30. Arcade de 6 botones y tamaño de botones ajustable.
- [ ] 31. Sonido de botón de maquinita al presionar.
- [ ] 32. Colores de gabinete retro para el arcade.
- [ ] 33. Historial en pantalla de los últimos botones, para practicar.
- [ ] 34. Entrenador de combos: muestra el combo y dice si salió.
- [ ] 35. Control simple para quien no sabe jugar: palanca y 2 botones.
- [ ] 36. Saber qué celular eres: vibra una vez el jugador 1 y dos veces el 2.
- [ ] 37. "Buscar control": desde la PC haces sonar y vibrar un celular.
- [ ] 38. Chuleta de ataques: tus notas de combos de cada juego en la pantalla del control.
- [ ] 39. Resumen al terminar: botones más usados y quién presionó más rápido.
- [ ] 40. Turnos con cronómetro para pasarse el control entre amigos.
- [ ] 41. Tiempo límite de juego, para niños.
- [ ] 42. La pantalla del control destella cuando el juego vibra fuerte.
- [ ] 43. Oír el sonido de la PC en el celular con audífonos (puede tener algo de retraso).
- [ ] 44. Pasar fotos y archivos del celular a la PC.
- [ ] 45. Control accesible: botones que quedan presionados y todo a un solo lado.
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
