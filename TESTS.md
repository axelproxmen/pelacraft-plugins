# Verificación local

Paper 26.3 build 272, JDK 25, Node 26 y SQLite JDBC 3.49.1.0.

- Se compilaron los cinco JAR. El inicio de Paper con los cinco plugins terminó con Done y la consola respondió a discord, redes, emotes, rangos, perfil, trabajos, misiones y banco. Apagado limpio con stop.
- Checks valida 50 nombres y colores únicos, horas crecientes hasta 500, costo propuesto de 7.500 Pelacoins y rechazo de filas repetidas.
- Se comprobó que hay tres diarias diferentes por actividad durante 365 fechas, que la semana cambia el lunes, que el mes cambia al pasar de año y que cada objetivo tiene su propio período.
- SQLite se cerró y volvió a abrir con un cobro pendiente. La misma solicitud no se pudo reservar dos veces. Otro jugador y otro día sí pudieron reservar.
- Las pruebas de consola no sustituyen la prueba de usuario. Faltan dos clientes Java y Bedrock para los menús y partículas, pruebas con Vault y pruebas de carga. No se habilitaron transferencias.

Para repetir las pruebas automáticas usá el comando de compilación del README. Los JAR del ZIP se distribuyen para ensayo, sin datos de jugadores, claves ni dependencias externas.
