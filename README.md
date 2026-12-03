# Club Canin — Backend

API REST d'un club d'éducation canine : les adhérents inscrivent leurs chiens et réservent des séances,
les coachs suivent leurs séances et valident les compétences des chiens, l'administration gère le club.

Le frontend Angular est dans un dépôt séparé : `club-canin-frontend`.

## Présentation

Projet réalisé pendant la formation CDA (Concepteur Développeur d'Applications).
Trois rôles, chacun avec son espace :

- **Adhérent** (`USER`) : ses chiens, ses réservations, son profil, la messagerie.
- **Coach** (`COACH`) : son planning, la fiche de chaque séance (participants, notes médicales),
  la validation des compétences acquises.
- **Administrateur** (`ADMIN`) : adhérents, coachs, chiens, séances, réservations et statistiques.

## Fonctionnalités

- Inscription et connexion avec un **JWT** (stateless, pas de session serveur).
- Catalogue public des séances, sans compte.
- **Réservation** d'une séance pour un chien, avec 8 règles métier (âge du chien, compétences requises,
  séance complète, séance passée, adhérent suspendu…) et un **verrou pessimiste** contre la double
  réservation de la dernière place.
- Annulation d'une réservation (la ligne est conservée avec le statut `CANCELLED`).
- Suspension / bannissement d'un adhérent et annulation d'une séance : les réservations futures sont
  annulées **dans la même transaction**.
- **Messagerie** entre adhérents, coachs et administration, avec des règles sur qui peut écrire à qui.
- Protection **anti-IDOR** : le propriétaire d'une ressource est toujours lu dans le token, jamais dans
  la requête.
- Statistiques pour le tableau de bord de l'administrateur.

## Stack

- Java 17, Spring Boot 3.5
- Spring Security + JWT (jjwt 0.12), mots de passe hachés avec BCrypt
- Spring Data JPA / Hibernate, PostgreSQL 17
- Flyway (migrations, profil `prod`)
- springdoc-openapi (Swagger UI)
- Tests : JUnit 5, Mockito, MockMvc, H2, Testcontainers
- Docker Compose (base de données)

## Architecture

Architecture en couches classique :

```
controller  →  service  →  dao (Spring Data JPA)  →  PostgreSQL
    │             │
   dto         model (entités JPA)
```

```
ClubCaninBackend/src/main/java/org/mns/clubcaninbackend/
├── controller/   endpoints REST + gestionnaires d'exceptions (@RestControllerAdvice)
├── service/      règles métier (BookingPolicy, MessagePolicy, annulations en cascade…)
├── dao/          repositories Spring Data
├── model/        entités JPA (AppUser → Member / Coach, Dog, Course, Reservation…)
├── dto/          objets de requête et de réponse
├── view/         @JsonView : quels champs sortent dans quelle réponse
└── security/     JwtFilter, JwtService, SecurityConfig, annotations @IsAdmin, @IsActiveMember…
```

Profils Spring :

| Profil | Base de données | Schéma | Données |
|---|---|---|---|
| défaut (dev) | PostgreSQL local | Hibernate `create-drop` | `data.sql` (jeu de démo) |
| `prod` | `DB_URL` | Flyway + `ddl-auto=validate` | aucune |
| `test` | H2 en mémoire | Hibernate `create-drop` | créées par chaque test |

## Lancer le projet

Prérequis : Java 17 ou plus, Docker.

1. Créer le fichier `.env` à partir de l'exemple et choisir un mot de passe pour la base :

   ```bash
   cp .env.example .env
   # puis remplir DB_PASSWORD dans .env
   ```

2. Démarrer PostgreSQL avec Docker Compose :

   ```bash
   docker compose up -d
   ```

3. Démarrer l'API (elle lit le même fichier `.env`) :

   ```bash
   cd ClubCaninBackend
   ./mvnw spring-boot:run
   ```

L'API écoute sur `http://localhost:8080`. La documentation Swagger est sur
`http://localhost:8080/swagger-ui.html`.

En dev, le schéma est recréé à chaque démarrage et rempli avec le jeu de démo.
Comptes de démo (mot de passe `password123` pour tous) :

| Rôle | Email |
|---|---|
| Administrateur | `admin@club.fr` |
| Coach | `sophie.martin@club.fr` |
| Adhérent | `mario@test.it` |

Si `JWT_SECRET` n'est pas défini, un secret aléatoire est généré au démarrage (les tokens ne survivent
donc pas à un redémarrage). En production, `JWT_SECRET` est obligatoire.

### Variables d'environnement

| Variable | Dev | Prod |
|---|---|---|
| `DB_PASSWORD` | obligatoire | obligatoire |
| `DB_USERNAME` | `postgres` par défaut | obligatoire |
| `DB_URL` | `jdbc:postgresql://localhost:5432/club_canin` par défaut | obligatoire |
| `JWT_SECRET` | facultatif (aléatoire) | obligatoire, au moins 32 caractères |
| `SPRING_PROFILES_ACTIVE` | — | `prod` |

## Lancer les tests

```bash
cd ClubCaninBackend
./mvnw test
```

- Tests unitaires (JUnit + Mockito) : `BookingPolicyTest`, `MessagePolicyTest`, services…
- Tests d'intégration avec MockMvc sur une base H2 (profil `test`).
- Tests Testcontainers sur un vrai PostgreSQL : `FlywayMigrationTest` (migrations + profil `prod`)
  et `SeedSchemaBootstrapTest` (jeu de démo). Ils sont ignorés si Docker n'est pas lancé.
- `FrontendPayloadContractTest` vérifie que l'API accepte les requêtes réellement envoyées par le
  frontend (fichiers dans `src/test/resources/fe-contracts`).

## Principaux endpoints

Tous les endpoints sauf ceux marqués « public » demandent un header `Authorization: Bearer <token>`.

| Méthode | Endpoint | Accès | Description |
|---|---|---|---|
| POST | `/api/auth/register` | public | Inscription d'un adhérent |
| POST | `/api/auth/login` | public | Connexion, renvoie le JWT |
| GET | `/course/catalogue` | public | Séances à venir avec les places libres |
| GET | `/course-type/list` | public | Types de cours |
| GET / PUT | `/profile/me` | connecté | Lire / modifier son profil |
| POST | `/profile/me/password` | connecté | Changer son mot de passe |
| GET / POST | `/dog` | adhérent | Ses chiens / ajouter un chien |
| GET | `/reservation` | adhérent | Ses réservations |
| POST | `/reservation` | adhérent | Réserver une séance pour un de ses chiens |
| POST | `/reservation/{courseId}/{dogId}/cancel` | adhérent | Annuler une réservation |
| GET | `/course/mine` | coach | Son planning |
| GET | `/course/{id}/participants` | coach | Participants d'une de ses séances |
| POST | `/acquired-skill` | coach | Valider une compétence pour un chien |
| GET | `/contacts` | connecté | Personnes à qui on peut écrire |
| GET | `/thread`, `/thread/{id}` | connecté | Conversations |
| POST | `/messages` | connecté | Premier message (crée la conversation) |
| GET / POST / PUT / DELETE | `/member`, `/coach`, `/course`… | admin | Gestion du club |
| GET | `/reservation/list`, `/dog/list` | admin | Listes avec filtres |
| GET | `/admin/stats` | admin | Indicateurs du tableau de bord |

La liste complète est dans Swagger UI.
