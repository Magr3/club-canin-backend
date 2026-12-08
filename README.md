# Club Canin — Backend

API REST pour la gestion d'un club d'éducation canine, réalisée pendant ma formation CDA à Metz Numeric School.

Le frontend Angular est dans un autre dépôt : [club-canin-frontend](https://github.com/Magr3/club-canin-frontend).

## Le projet

Il y a trois types d'utilisateurs :

- les adhérents inscrivent leurs chiens et réservent des séances ;
- les coachs voient leur planning et valident les compétences des chiens ;
- l'administrateur gère les adhérents, les coachs, les séances et les réservations.

Il y a aussi un catalogue public des séances et une messagerie entre adhérents, coachs et administration.

## Technologies

Java 17, Spring Boot 3, Spring Security avec JWT, Spring Data JPA, PostgreSQL, Flyway, Docker Compose.

Tests avec JUnit, Mockito, MockMvc et Testcontainers.

## Lancer le projet

Il faut Java 17 et Docker.

```bash
cp .env.example .env    # puis mettre un mot de passe dans DB_PASSWORD
docker compose up -d    # démarre PostgreSQL
cd ClubCaninBackend
./mvnw spring-boot:run
```

L'API tourne sur http://localhost:8080 et la documentation Swagger est sur http://localhost:8080/swagger-ui.html.

Au démarrage, la base est remplie avec des données de test. Comptes disponibles (mot de passe `password123`) :

- admin : `admin@club.fr`
- coach : `sophie.martin@club.fr`
- adhérent : `mario@test.it`

En production, il faut activer le profil `prod` et définir `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` et `JWT_SECRET`.

## Tests

```bash
cd ClubCaninBackend
./mvnw test
```

Les tests avec Testcontainers ont besoin de Docker, sinon ils sont ignorés.
