-- Dati di demo (solo profilo dev, non nei test).
-- Le date di corsi, nascite e prenotazioni sono relative a CURRENT_DATE, così la demo funziona in qualsiasi giorno.
-- Età dei tipi di corso in mesi; age_max NULL = nessun limite.
-- In fondo al file: quale dato serve a provare ciascun caso di rifiuto della prenotazione.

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

-- status va scritto: il default ACTIVE dell'entità vale per Hibernate, non per un INSERT SQL.
INSERT INTO coach (id, status) VALUES
    (9, 'ACTIVE'),
    (10, 'ACTIVE'),
    (11, 'ACTIVE'),
    (12, 'ACTIVE');

-- 2 Admins (id 13-14). admin@club.fr è l'admin che compare nella messaggistica.
INSERT INTO app_user (first_name, last_name, email, phone_number, password, photo, registration_date, is_admin) VALUES
    ('Admin', 'Principal', 'admin@club.fr', '0600000001', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2023-01-01', true),
    ('Admin', 'Adjoint', 'admin2@club.fr', '0600000002', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2023-06-01', true);

INSERT INTO breed (name) VALUES
    ('Labrador'),
    ('Berger Allemand'),
    ('Golden Retriever'),
    ('Bulldog Francais'),
    ('Caniche');

-- 14 Dogs: id 1-10 adulti, id 11-14 cuccioli e giovani per coprire tutte le fasce d'età.
INSERT INTO dog (name, sex, date_of_birth, medical_notes, photo, owner_id, breed_id) VALUES
    ('Rex', 'MALE', (CURRENT_DATE - INTERVAL '52 months')::date, NULL, NULL, 1, 2),               -- ~52 mesi
    ('Luna', 'FEMALE', (CURRENT_DATE - INTERVAL '37 months')::date, 'Allergie au poulet', NULL, 1, 1), -- ~37 mesi
    ('Max', 'MALE', (CURRENT_DATE - INTERVAL '56 months')::date, NULL, NULL, 2, 3),               -- ~56 mesi
    ('Bella', 'FEMALE', (CURRENT_DATE - INTERVAL '30 months')::date, NULL, NULL, 3, 4),           -- ~30 mesi
    ('Rocky', 'MALE', (CURRENT_DATE - INTERVAL '34 months')::date, 'Probleme articulation', NULL, 4, 1), -- ~34 mesi, proprietario SUSPENDED
    ('Coco', 'FEMALE', (CURRENT_DATE - INTERVAL '47 months')::date, NULL, NULL, 5, 5),           -- ~47 mesi
    ('Nala', 'FEMALE', (CURRENT_DATE - INTERVAL '41 months')::date, NULL, NULL, 6, 1),           -- ~41 mesi
    ('Oscar', 'MALE', (CURRENT_DATE - INTERVAL '46 months')::date, 'Regime special', NULL, 7, 3), -- ~46 mesi
    ('Daisy', 'FEMALE', (CURRENT_DATE - INTERVAL '28 months')::date, NULL, NULL, 7, 5),          -- ~28 mesi
    ('Bruno', 'MALE', (CURRENT_DATE - INTERVAL '55 months')::date, NULL, NULL, 8, 2),            -- ~55 mesi, proprietario BANNED
    ('Filou', 'MALE', (CURRENT_DATE - INTERVAL '3 months')::date, NULL, NULL, 1, 4),             -- ~3 mesi: cucciolo (0-5)
    ('Nino', 'MALE', (CURRENT_DATE - INTERVAL '2 months')::date, NULL, NULL, 2, 5),              -- ~2 mesi: cucciolo (0-5)
    ('Gribouille', 'FEMALE', (CURRENT_DATE - INTERVAL '7 months')::date, NULL, NULL, 3, 1),      -- ~8 mesi al corso (6-12)
    ('Junior', 'MALE', (CURRENT_DATE - INTERVAL '16 months')::date, NULL, NULL, 5, 3);           -- ~18 mesi al corso (12-24)

-- Tipi di corso (età in mesi): 1 Ecole du chiot 0-5 | 2 Education de base 6-12 | 3 Education intermediaire 12-24 | 4 Adulte 24+
INSERT INTO course_type (name, description, age_min, age_max, image) VALUES
    ('Ecole du chiot', 'Socialisation et premieres bases pour les chiots de moins de 5 mois', 0, 5, 'dogs/nakanoki-kojika-qcluyvXNGQY-unsplash.webp'),
    ('Education de base', 'Assis, couche, rappel: les fondamentaux pour les jeunes chiens de 6 a 12 mois', 6, 12, 'dogs/richard-bell-zz3ojIr2ywA-unsplash.webp'),
    ('Education intermediaire', 'Consolidation de l''obeissance et marche au pied pour les chiens de 12 a 24 mois', 12, 24, 'dogs/james-tiono-0dyNUybCrpY-unsplash.webp'),
    ('Adulte', 'Perfectionnement et parcours pour chiens adultes (plus de 24 mois), prerequis d''obeissance exiges', 24, NULL, 'dogs/alex-hay-vvyyy7hyEwA-unsplash.webp');

-- Séance: 1-4 future con posti, 5 piena, 6 annullata, 7 quasi piena, 8-9 passate.
-- La 1 è oggi e la 6 e la 7 sono la domenica di questa settimana (date_trunc('week') = lunedì):
-- così la dashboard del coach ha sempre qualcosa nella settimana corrente.
INSERT INTO course (date, course_status, min_participants, max_participants, start_time, end_time, coach_id, course_type_id) VALUES
    (CURRENT_DATE, 'OPEN', 2, 8, '09:00', '10:00', 9, 1),   -- 1: oggi, posti liberi
    ((CURRENT_DATE + INTERVAL '61 days')::date, 'OPEN', 2, 6, '10:30', '11:30', 10, 2),  -- 2: posti liberi
    ((CURRENT_DATE + INTERVAL '62 days')::date, 'OPEN', 2, 8, '14:00', '15:30', 11, 3),  -- 3: posti liberi
    ((CURRENT_DATE + INTERVAL '63 days')::date, 'OPEN', 2, 8, '16:00', '17:00', 12, 4),  -- 4: Adulte con requiredSkills
    ((CURRENT_DATE + INTERVAL '65 days')::date, 'OPEN', 2, 3, '09:00', '10:00', 12, 4),  -- 5: piena (3/3)
    ((date_trunc('week', CURRENT_DATE)::date + 6), 'CANCELLED', 2, 4, '11:00', '12:00', 9, 4),   -- 6: annullata
    ((date_trunc('week', CURRENT_DATE)::date + 6), 'OPEN', 2, 4, '14:00', '15:00', 12, 4),  -- 7: quasi piena (3/4)
    ((CURRENT_DATE - INTERVAL '90 days')::date, 'COMPLETED', 2, 8, '09:00', '10:00', 9, 1), -- 8: passata
    ((CURRENT_DATE - INTERVAL '60 days')::date, 'CANCELLED', 2, 6, '09:00', '10:30', 10, 2); -- 9: passata e annullata

-- Reservations. Solo le CONFIRMED occupano un posto.
INSERT INTO reservation (course_id, dog_id, reservation_status, made_at, comment) VALUES
    (1, 11, 'CONFIRMED', CURRENT_DATE - INTERVAL '12 days' + INTERVAL '8 hours', 'Premier cours pour Filou'),
    (2, 13, 'CONFIRMED', CURRENT_DATE - INTERVAL '12 days' + INTERVAL '9 hours', NULL),
    (2, 6,  'CANCELLED', CURRENT_DATE - INTERVAL '11 days' + INTERVAL '9 hours', 'Annule: ne compte pas dans les places'), -- CANCELLED: non occupa il posto
    (3, 14, 'CONFIRMED', CURRENT_DATE - INTERVAL '12 days' + INTERVAL '10 hours', NULL),
    (5, 6,  'CONFIRMED', CURRENT_DATE - INTERVAL '10 days' + INTERVAL '8 hours', NULL),           -- séance 5 piena (orari diversi per avere un ordine stabile)
    (5, 7,  'CONFIRMED', CURRENT_DATE - INTERVAL '10 days' + INTERVAL '8 hours 10 minutes', NULL),
    (5, 8,  'CONFIRMED', CURRENT_DATE - INTERVAL '10 days' + INTERVAL '8 hours 20 minutes', NULL),
    (6, 3,  'CANCELLED', CURRENT_DATE - INTERVAL '9 days' + INTERVAL '8 hours', NULL),            -- annullata insieme alla séance 6
    (6, 2,  'CANCELLED', CURRENT_DATE - INTERVAL '9 days' + INTERVAL '8 hours 10 minutes', NULL),
    (7, 1,  'CONFIRMED', CURRENT_DATE - INTERVAL '8 days' + INTERVAL '8 hours', NULL),            -- séance 7: 3/4
    (7, 4,  'CONFIRMED', CURRENT_DATE - INTERVAL '8 days' + INTERVAL '8 hours 10 minutes', NULL),
    (7, 9,  'CONFIRMED', CURRENT_DATE - INTERVAL '8 days' + INTERVAL '8 hours 20 minutes', NULL),
    (8, 4,  'CONFIRMED', CURRENT_DATE - INTERVAL '95 days' + INTERVAL '8 hours', 'Cours termine'); -- séance 8, passata

INSERT INTO skill (name) VALUES
    ('Assis'),
    ('Couche'),
    ('Rappel'),
    ('Pas bouger'),
    ('Marche au pied'),
    ('Saut d''obstacle');

-- Adulte (id 4) richiede Assis, Couche, Rappel.
INSERT INTO course_type_skill (course_type_id, skill_id) VALUES
    (4, 1),
    (4, 2),
    (4, 3);

-- Acquired skills. Max ha tutte le skill di Adulte, Rex no (manca Rappel).
-- Rocky e Bruno le hanno tutte: così sulla séance 4 l'unico motivo di rifiuto è lo stato del proprietario.
INSERT INTO acquired_skill (dog_id, skill_id, coach_id, acquisition_date) VALUES
    (1, 1, 10, (CURRENT_DATE - INTERVAL '5 months')::date),
    (1, 2, 10, (CURRENT_DATE - INTERVAL '4 months')::date),
    (2, 1, 9, (CURRENT_DATE - INTERVAL '4 months')::date),
    (3, 1, 10, (CURRENT_DATE - INTERVAL '7 months')::date),
    (3, 2, 10, (CURRENT_DATE - INTERVAL '6 months')::date),
    (3, 3, 10, (CURRENT_DATE - INTERVAL '5 months')::date),
    (7, 1, 9, (CURRENT_DATE - INTERVAL '4 months')::date),
    (5, 1, 11, (CURRENT_DATE - INTERVAL '6 months')::date),
    (5, 2, 11, (CURRENT_DATE - INTERVAL '5 months')::date),
    (5, 3, 11, (CURRENT_DATE - INTERVAL '4 months')::date),
    (10, 1, 12, (CURRENT_DATE - INTERVAL '8 months')::date),
    (10, 2, 12, (CURRENT_DATE - INTERVAL '7 months')::date),
    (10, 3, 12, (CURRENT_DATE - INTERVAL '6 months')::date);

-- Messaggistica: una conversazione per coppia (user_low_id < user_high_id).
-- I campi *_last_read_message_id sono l'id dell'ultimo messaggio letto: Mario ha un messaggio non letto nel thread 1.
INSERT INTO message_thread (user_low_id, user_high_id, low_last_read_message_id, high_last_read_message_id, last_message_at) VALUES
    -- Thread 1: Mario (1) <-> Sophie (9). Ultimo messaggio (4) non ancora letto da Mario.
    (1, 9,  3, 4,       CURRENT_DATE - INTERVAL '7 days' + INTERVAL '11 hours 30 minutes'),
    -- Thread 2: Paolo (5) <-> Sophie (9).
    (5, 9,  5, 6,       CURRENT_DATE - INTERVAL '6 days' + INTERVAL '9 hours'),
    -- Thread 3: Giulia (4) <-> Marie (11). La coach non ha ancora letto.
    (4, 11, 7, NULL,    CURRENT_DATE - INTERVAL '5 days' + INTERVAL '14 hours');

INSERT INTO message (thread_id, sender_id, content, sent_at) VALUES
    -- Thread 1
    (1, 1, 'Bonjour, est-ce que le cours pour chiot est adapte pour un chiot de 3 mois?', CURRENT_DATE - INTERVAL '7 days' + INTERVAL '10 hours'),
    (1, 9, 'Oui bien sur, l''Ecole du chiot est ouverte aux chiots des 2 mois.', CURRENT_DATE - INTERVAL '7 days' + INTERVAL '10 hours 30 minutes'),
    (1, 1, 'Merci beaucoup! Je vais inscrire Filou.', CURRENT_DATE - INTERVAL '7 days' + INTERVAL '11 hours'),
    (1, 9, 'N''hesitez pas si vous avez d''autres questions avant la premiere seance de Filou!', CURRENT_DATE - INTERVAL '7 days' + INTERVAL '11 hours 30 minutes'),
    -- Thread 2
    (2, 5, 'Je dois annuler la reservation de Coco, elle est malade.', CURRENT_DATE - INTERVAL '6 days' + INTERVAL '8 hours'),
    (2, 9, 'Pas de probleme, bon retablissement a Coco!', CURRENT_DATE - INTERVAL '6 days' + INTERVAL '9 hours'),
    -- Thread 3
    (3, 4, 'Bonjour coach, Rocky a un probleme aux articulations, faut-il adapter les exercices?', CURRENT_DATE - INTERVAL '5 days' + INTERVAL '14 hours');

-- Come provare i rifiuti della prenotazione con questi dati:
-- 1. Età non idonea: Rex (1) sulla séance 1 (Ecole du chiot)
-- 2. Séance piena: séance 5
-- 3. Cane di un altro: cane 11 prenotato da un socio diverso dal proprietario (1)
-- 4. Già iscritto: Filou (11) di nuovo sulla séance 1
-- 5. Séance passata: séance 8 o 9
-- 6. Séance non OPEN: séance 6, 8 o 9
-- 7. Socio non ACTIVE: Rocky (5) o Bruno (10) sulla séance 4
-- 8. Skill mancanti: Rex (1) sulla séance 4
-- OK: Nino (12) sulla séance 1, Max (3) sulla séance 4
