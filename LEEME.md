# RapidMex – Proyecto final de Bases de Datos NoSQL

Plataforma de entregas a domicilio con **persistencia políglota**: tres aplicaciones Spring Boot y cuatro
bases NoSQL (MongoDB, Redis, Cassandra y Neo4j), todo en un solo `docker-compose.yml`.

Autor: Silva Castro Francisco Javier · FI UNAM · semestre 2027-1.
El diseño completo está en `RapidMex-documento-tecnico.pdf`.

| Aplicación | Puerto | Bases | Función |
|---|---|---|---|
| `app-principal` | 8080 | MongoDB, Redis | Interfaz web, cuentas, menús, carrito, pedidos y pago simulado |
| `ms-tracking` | 8081 | Cassandra, Redis | Simula el reparto: estados y posiciones GPS |
| `ms-recomendaciones` | 8082 | Neo4j, Redis | Registra compras y sugiere platillos |

Las aplicaciones se comunican por REST (consultas de `app-principal`) y por eventos en el Redis Stream
`eventos:pedidos` (`pedido.aceptado` y `pedido.entregado`, un grupo de consumidores por aplicación).

## Requisitos

Docker con Compose, JDK 17 (`/usr/lib/jvm/java-17-openjdk-amd64`) y unos 6 GB de RAM libres.
Los puertos 8080–8082, 27017, 6379, 9042, 7474 y 7687 deben estar libres en `127.0.0.1`.

## Ejecución

```bash
cp .env.example .env          # escribir las cinco contraseñas
./construye-apps.sh           # compila las aplicaciones y crea sus imágenes
docker compose up -d          # levanta las bases y las aplicaciones (1 a 2 minutos)
```

Abrir http://localhost:8080. Al arrancar, `app-principal` crea una cuenta por cada cliente de prueba
(`ana.garcia@rapidmex.mx`, `carlos.mendoza@rapidmex.mx`, …) con la contraseña `DEMO_PASSWORD` de `.env`.
También se puede crear una cuenta nueva desde la página de registro.

- Pago simulado: cualquier tarjeta de 16 dígitos; las que terminan en `0000` se rechazan.
- El recorrido simulado dura unos 45 segundos; la página del pedido muestra el mapa y los estados.

Para correr una aplicación fuera de Docker (con las bases arriba): `./ejecuta-local.sh app-principal`.

## Pruebas

| Comando | Qué hace | Último resultado (22 dic 2026) |
|---|---|---|
| `set -a; source .env; set +a; ./gradlew test` | Pruebas unitarias y de integración (bases reales, stream de prueba) | 14 de 14 (`pruebas/gradle-test-output.txt`) |
| `infra/prueba-esquemas.sh` | Validadores, índices y duplicados en las cuatro bases | 14 de 14 |
| `pruebas/prueba-completa.sh` | Compra desde la web y revisa las cuatro bases | 32 de 32 |
| `pruebas/demo-falla.sh` | Apaga `ms-recomendaciones` y detiene `ms-tracking` a mitad del recorrido | 15 de 15 |

Las salidas de cada script están junto a él (`*-output.txt`). Capturas de pantalla en `capturas/app-principal/`.

## Estructura

```
docker-compose.yml   .env.example   build.gradle   settings.gradle   gradlew
construye-apps.sh    ejecuta-local.sh
infra/               esquemas y datos de prueba de las cuatro bases
comun-eventos/       librería de eventos (formato, publicación, grupos de consumidores)
app-principal/       aplicación web (Thymeleaf) y su Dockerfile
ms-tracking/         simulador de reparto y su Dockerfile
ms-recomendaciones/  recomendaciones y su Dockerfile
pruebas/             prueba de punta a punta y demostración de falla
fuente/              fuente del documento técnico (fuente/construye.sh)
```
