-- Jeu d'essai — seed di dominio (run reale Postgres, OGGI = 2026-07-13).
-- NON caricato nei test (profilo test = H2, spring.sql.init.mode=never).
-- Fasce d'eta dei CourseType in MESI. age_max NULL = nessun limite superiore (band aperto).
-- Mappatura degli 8 casi di rifiuto (ticket 05a) in fondo al file.

-- 8 Members (id 1-8)
INSERT INTO app_user (first_name, last_name, email, phone_number, password, photo, registration_date, is_admin) VALUES
    ('Mario', 'Rossi', 'mario@test.it', '3331112222', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2025-01-10', false),
    ('Luca', 'Bianchi', 'luca@test.it', '3332223333', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2025-02-15', false),
    ('Anna', 'Verdi', 'anna@test.it', NULL, '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2025-03-20', false),
    ('Giulia', 'Neri', 'giulia@test.it', '3334445555', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', 'giulia.jpg', '2025-04-05', false),
    ('Paolo', 'Gialli', 'paolo@test.it', '3335556666', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2025-05-12', false),
    ('Claire', 'Moreau', 'claire.moreau@test.fr', '0611223344', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2025-06-01', false),
    ('Thomas', 'Leroy', 'thomas.leroy@test.fr', '0622334455', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2025-07-10', false),
    ('Emma', 'Petit', 'emma.petit@test.fr', NULL, '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2025-08-20', false);

INSERT INTO member (id, member_status) VALUES
    (1, 'ACTIVE'),
    (2, 'ACTIVE'),
    (3, 'ACTIVE'),
    (4, 'SUSPENDED'),
    (5, 'ACTIVE'),
    (6, 'ACTIVE'),
    (7, 'ACTIVE'),
    (8, 'BANNED');

-- 4 Coaches (id 9-12)
INSERT INTO app_user (first_name, last_name, email, phone_number, password, photo, registration_date, is_admin) VALUES
    ('Sophie', 'Martin', 'sophie.martin@club.fr', '0612345678', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2024-01-01', false),
    ('Jean', 'Dupont', 'jean.dupont@club.fr', '0698765432', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2024-01-01', false),
    ('Marie', 'Bernard', 'marie.bernard@club.fr', '0633445566', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2024-03-15', false),
    ('Pierre', 'Dubois', 'pierre.dubois@club.fr', '0644556677', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2024-06-01', false);

INSERT INTO coach (id) VALUES
    (9),
    (10),
    (11),
    (12);

-- 2 Admins (id 13-14, plain AppUser)
INSERT INTO app_user (first_name, last_name, email, phone_number, password, photo, registration_date, is_admin) VALUES
    ('Admin', 'Principal', 'admin@club.fr', '0600000001', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2023-01-01', true),
    ('Admin', 'Adjoint', 'admin2@club.fr', '0600000002', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2023-06-01', true);

INSERT INTO breed (name) VALUES
    ('Labrador'),
    ('Berger Allemand'),
    ('Golden Retriever'),
    ('Bulldog Francais'),
    ('Caniche');

-- 14 Dogs. Eta calcolata su OGGI = 2026-07-13.
-- id 1-10: adulti (> 24 mesi). id 11-14: cuccioli/giovani per coprire tutte le fasce.
INSERT INTO dog (name, sex, date_of_birth, medical_notes, photo, owner_id, breed_id) VALUES
    ('Rex', 'MALE', '2022-03-15', NULL, NULL, 1, 2),               -- ~52 mesi (adulto)
    ('Luna', 'FEMALE', '2023-06-20', 'Allergie au poulet', NULL, 1, 1), -- ~37 mesi (adulto)
    ('Max', 'MALE', '2021-11-05', NULL, NULL, 2, 3),               -- ~56 mesi (adulto)
    ('Bella', 'FEMALE', '2024-01-10', NULL, NULL, 3, 4),           -- ~30 mesi (adulto)
    ('Rocky', 'MALE', '2023-09-01', 'Probleme articulation', NULL, 4, 1), -- ~34 mesi (adulto, owner SUSPENDED)
    ('Coco', 'FEMALE', '2022-07-25', NULL, NULL, 5, 5),           -- ~47 mesi (adulto)
    ('Nala', 'FEMALE', '2023-02-14', NULL, NULL, 6, 1),           -- ~41 mesi (adulto)
    ('Oscar', 'MALE', '2022-08-30', 'Regime special', NULL, 7, 3), -- ~46 mesi (adulto)
    ('Daisy', 'FEMALE', '2024-03-18', NULL, NULL, 7, 5),          -- ~28 mesi (adulto)
    ('Bruno', 'MALE', '2021-12-01', NULL, NULL, 8, 2),            -- ~55 mesi (adulto, owner BANNED)
    ('Filou', 'MALE', '2026-04-01', NULL, NULL, 1, 4),            -- ~3 mesi (cucciolo, fascia 0-5)
    ('Nino', 'MALE', '2026-05-05', NULL, NULL, 2, 5),             -- ~2 mesi (cucciolo, fascia 0-5)
    ('Gribouille', 'FEMALE', '2025-09-01', NULL, NULL, 3, 1),     -- ~10 mesi (fascia 6-12)
    ('Junior', 'MALE', '2025-01-10', NULL, NULL, 5, 3);           -- ~18 mesi (fascia 12-24)

-- CourseType con fasce d'eta in MESI. Adulte: age_max NULL = nessun tetto.
-- id 1: Ecole du chiot 0-5 | id 2: Education de base 6-12 | id 3: Education intermediaire 12-24 | id 4: Adulte 24-+inf
INSERT INTO course_type (name, description, age_min, age_max, image) VALUES
    ('Ecole du chiot', 'Socialisation et premieres bases pour les chiots de moins de 5 mois', 0, 5, 'dogs/nakanoki-kojika-qcluyvXNGQY-unsplash.webp'),
    ('Education de base', 'Assis, couche, rappel: les fondamentaux pour les jeunes chiens de 6 a 12 mois', 6, 12, 'dogs/richard-bell-zz3ojIr2ywA-unsplash.webp'),
    ('Education intermediaire', 'Consolidation de l''obeissance et marche au pied pour les chiens de 12 a 24 mois', 12, 24, 'dogs/james-tiono-0dyNUybCrpY-unsplash.webp'),
    ('Adulte', 'Perfectionnement et parcours pour chiens adultes (plus de 24 mois), prerequis d''obeissance exiges', 24, NULL, 'dogs/alex-hay-vvyyy7hyEwA-unsplash.webp');

-- Seances (course). id = ordine di insert.
-- Future OPEN con posti liberi (1-4), piena (5), FULL/non-OPEN (6), quasi piena (7), passate (8-9).
INSERT INTO course (date, course_status, min_participants, max_participants, start_time, end_time, coach_id, course_type_id) VALUES
    ('2026-09-15', 'OPEN', 2, 8, '09:00', '10:00', 9, 1),   -- 1: Ecole du chiot, posti liberi (Filou gia CONFIRMED -> duplicato; Nino puo prenotare)
    ('2026-09-16', 'OPEN', 2, 6, '10:30', '11:30', 10, 2),  -- 2: Education de base, posti liberi
    ('2026-09-17', 'OPEN', 2, 8, '14:00', '15:30', 11, 3),  -- 3: Education intermediaire, posti liberi
    ('2026-09-18', 'OPEN', 2, 8, '16:00', '17:00', 12, 4),  -- 4: Adulte (requiredSkills) -> caso 8: Max ok, Rex no
    ('2026-09-20', 'OPEN', 2, 3, '09:00', '10:00', 12, 4),  -- 5: Adulte, PIENA (3 CONFIRMED == max, status OPEN)
    ('2026-09-22', 'FULL', 2, 4, '11:00', '12:00', 9, 4),   -- 6: Adulte, status non OPEN (FULL)
    ('2026-09-25', 'OPEN', 2, 4, '14:00', '15:00', 12, 4),  -- 7: Adulte, quasi piena (3 CONFIRMED, 1 libero)
    ('2026-04-15', 'COMPLETED', 2, 8, '09:00', '10:00', 9, 1), -- 8: PASSATA (+ status non OPEN)
    ('2026-05-10', 'CANCELLED', 2, 6, '09:00', '10:30', 10, 2); -- 9: passata e annullata

-- Reservations (course_id, dog_id, status, made_at, comment). Solo CONFIRMED occupano posto.
INSERT INTO reservation (course_id, dog_id, reservation_status, made_at, comment) VALUES
    (1, 11, 'CONFIRMED', '2026-07-01 08:00:00', 'Premier cours pour Filou'), -- occupa 1 posto su seance 1
    (2, 13, 'CONFIRMED', '2026-07-01 09:00:00', NULL),
    (2, 6,  'CANCELLED', '2026-07-02 09:00:00', 'Annule: ne compte pas dans les places'), -- CANCELLED non conta
    (3, 14, 'CONFIRMED', '2026-07-01 10:00:00', NULL),
    (5, 6,  'CONFIRMED', '2026-07-03 08:00:00', NULL),   -- seance 5 piena: 3/3
    (5, 7,  'CONFIRMED', '2026-07-03 08:10:00', NULL),
    (5, 8,  'CONFIRMED', '2026-07-03 08:20:00', NULL),
    (6, 3,  'CONFIRMED', '2026-07-04 08:00:00', NULL),   -- seance 6 (status FULL)
    (6, 2,  'CONFIRMED', '2026-07-04 08:10:00', NULL),
    (7, 1,  'CONFIRMED', '2026-07-05 08:00:00', NULL),   -- seance 7 quasi piena: 3/4
    (7, 4,  'CONFIRMED', '2026-07-05 08:10:00', NULL),
    (7, 9,  'CONFIRMED', '2026-07-05 08:20:00', NULL),
    (8, 4,  'CONFIRMED', '2026-04-10 08:00:00', 'Cours termine'); -- seance 8 passata (historique)

-- Skills
INSERT INTO skill (name) VALUES
    ('Assis'),
    ('Couche'),
    ('Rappel'),
    ('Pas bouger'),
    ('Marche au pied'),
    ('Saut d''obstacle');

-- CourseType <-> Skill: Adulte (id 4) richiede Assis, Couche, Rappel (skill 1,2,3).
INSERT INTO course_type_skill (course_type_id, skill_id) VALUES
    (4, 1),
    (4, 2),
    (4, 3);

-- Acquired skills (dog_id, skill_id, coach_id, acquisition_date).
-- Max (id 3) possiede TUTTE le skill richieste da Adulte (1,2,3) -> idoneo. Rex (id 1) ha solo 1,2 -> manca Rappel.
-- Rocky (id 5, owner SUSPENDED) e Bruno (id 10, owner BANNED) hanno anch'essi 1,2,3: cosi su una seance Adulte
-- OPEN/libera (seance 4) l'UNICO motivo di rifiuto e lo stato del socio -> caso 7 isolabile (non maschera skill/eta).
INSERT INTO acquired_skill (dog_id, skill_id, coach_id, acquisition_date) VALUES
    (1, 1, 10, '2026-02-10'),
    (1, 2, 10, '2026-03-05'),
    (2, 1, 9, '2026-03-20'),
    (3, 1, 10, '2025-12-15'),
    (3, 2, 10, '2026-01-20'),
    (3, 3, 10, '2026-02-28'),
    (7, 1, 9, '2026-03-25'),
    (5, 1, 11, '2026-01-15'),
    (5, 2, 11, '2026-02-15'),
    (5, 3, 11, '2026-03-15'),
    (10, 1, 12, '2025-11-10'),
    (10, 2, 12, '2025-12-10'),
    (10, 3, 12, '2026-01-10');

-- Messages
INSERT INTO message (content, is_read, sent_at, sender_id, receiver_id) VALUES
    ('Bonjour, est-ce que le cours pour chiot est adapte pour un chiot de 3 mois?', true, '2026-07-06 10:00:00', 1, 9),
    ('Oui bien sur, l''Ecole du chiot est ouverte aux chiots des 2 mois.', true, '2026-07-06 10:30:00', 9, 1),
    ('Merci beaucoup! Je vais inscrire Filou.', true, '2026-07-06 11:00:00', 1, 9),
    ('Je dois annuler la reservation de Coco, elle est malade.', true, '2026-07-07 08:00:00', 5, 9),
    ('Pas de probleme, bon retablissement a Coco!', false, '2026-07-07 09:00:00', 9, 5),
    ('Bonjour coach, Rocky a un probleme aux articulations, faut-il adapter les exercices?', false, '2026-07-08 14:00:00', 4, 11);

-- =====================================================================================
-- MAPPATURA 8 casi di rifiuto (ticket 05a) -> seance/cane del seed:
--  1. Eta non idonea      : Rex (id 1, adulto ~52m) su seance 1 (Ecole du chiot 0-5).
--  2. Seance piena        : seance 5 (Adulte, max 3, 3 CONFIRMED -> 0 posti, status OPEN).
--  3. Cane non di proprieta: dog 11 (owner 1) prenotato da un altro member (owner != caller).
--  4. Duplicato           : Filou (id 11) gia CONFIRMED su seance 1 -> ritentare la stessa.
--  5. Seance passata      : seance 8 (2026-04-15) e seance 9 (2026-05-10), < OGGI.
--  6. Seance non OPEN     : seance 6 (FULL), seance 8 (COMPLETED), seance 9 (CANCELLED).
--  7. Socio non ACTIVE    : Rocky (id 5, owner 4 SUSPENDED) o Bruno (id 10, owner 8 BANNED) su seance 4
--                           (Adulte OPEN/libera; entrambi adulti e con tutte le skill -> unico motivo = stato socio).
--  8. requiredSkills manc.: seance 4 (Adulte, richiede 1,2,3). Rex (id 1) manca Rappel -> KO;
--                           Max (id 3) possiede tutte -> OK.
-- Successo (CONFIRMED)     : Nino (id 12, cucciolo, owner 2 ACTIVE) su seance 1 (posti liberi);
--                           Max (id 3) su seance 4 (adulto ACTIVE con tutte le skill).
-- Quasi piena              : seance 7 (Adulte, 3/4).
-- =====================================================================================
