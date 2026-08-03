-- Jeu d'essai — seed di dominio (run reale Postgres). OGGI = CURRENT_DATE (data reale del run).
-- Tutte le date DEGLI SCENARI (corsi, nascite, prenotazioni, competenze, messaggi) sono RELATIVE a
-- CURRENT_DATE, non ancorate a un giorno fisso: seance passata/futura/piena e fasce d'eta dei cani
-- restano coerenti con LocalDate.now() a qualsiasi distanza di tempo (demo, soutenance, deploy).
-- (Le registration_date di app_user restano letterali: sempre nel passato, non scenario-critiche.)
-- L'eta e valutata dalla BookingPolicy ALLA DATA DEL CORSO: poiche corsi e nascite sono entrambi
-- relativi a CURRENT_DATE, l'eta-al-corso e stabile nel tempo (a meno del drift di +-1 mese dovuto
-- ai giorni del mese; i margini sono ampi a bordo banda). NON caricato nei test (profilo test = H2).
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

-- status obbligatorio (Coach.status NOT NULL, ticket 16): il default d'entita' (ACTIVE) vale per
-- Hibernate, non per questo INSERT grezzo, quindi va esplicitato o il seed viola il NOT NULL.
INSERT INTO coach (id, status) VALUES
    (9, 'ACTIVE'),
    (10, 'ACTIVE'),
    (11, 'ACTIVE'),
    (12, 'ACTIVE');

-- 2 Admins (id 13-14, plain AppUser).
-- Messagerie: 'admin@club.fr' est l'admin CANONIQUE (contact unique « Club Canin (Administration) »),
-- resolu par la propriete messaging.canonical-admin-email. 'admin2@club.fr' reste un backup de login
-- (boite admin partagee multi-admin = axe d'amelioration, hors scope).
INSERT INTO app_user (first_name, last_name, email, phone_number, password, photo, registration_date, is_admin) VALUES
    ('Admin', 'Principal', 'admin@club.fr', '0600000001', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2023-01-01', true),
    ('Admin', 'Adjoint', 'admin2@club.fr', '0600000002', '$2a$10$qLa58yofEECTboAMuD7jsOnVZS7tvG.ksE1isdlTHWJCM8JolVzEO', NULL, '2023-06-01', true);

INSERT INTO breed (name) VALUES
    ('Labrador'),
    ('Berger Allemand'),
    ('Golden Retriever'),
    ('Bulldog Francais'),
    ('Caniche');

-- 14 Dogs. date_of_birth RELATIVA a CURRENT_DATE: l'eta (mesi) alla data del corso e ~ l'intervallo
-- indicato + il lead-time di QUELLA seance (0 per la seance 1, che e oggi; ~2 mesi per le seance 2-5).
-- id 1-10: adulti (> 24 mesi). id 11-14: cuccioli/giovani per coprire tutte le fasce.
-- Margini ampi dai bordi banda: robusti al mese reale.
INSERT INTO dog (name, sex, date_of_birth, medical_notes, photo, owner_id, breed_id) VALUES
    ('Rex', 'MALE', (CURRENT_DATE - INTERVAL '52 months')::date, NULL, NULL, 1, 2),               -- ~52 mesi (adulto)
    ('Luna', 'FEMALE', (CURRENT_DATE - INTERVAL '37 months')::date, 'Allergie au poulet', NULL, 1, 1), -- ~37 mesi (adulto)
    ('Max', 'MALE', (CURRENT_DATE - INTERVAL '56 months')::date, NULL, NULL, 2, 3),               -- ~56 mesi (adulto)
    ('Bella', 'FEMALE', (CURRENT_DATE - INTERVAL '30 months')::date, NULL, NULL, 3, 4),           -- ~30 mesi (adulto)
    ('Rocky', 'MALE', (CURRENT_DATE - INTERVAL '34 months')::date, 'Probleme articulation', NULL, 4, 1), -- ~34 mesi (adulto, owner SUSPENDED)
    ('Coco', 'FEMALE', (CURRENT_DATE - INTERVAL '47 months')::date, NULL, NULL, 5, 5),           -- ~47 mesi (adulto)
    ('Nala', 'FEMALE', (CURRENT_DATE - INTERVAL '41 months')::date, NULL, NULL, 6, 1),           -- ~41 mesi (adulto)
    ('Oscar', 'MALE', (CURRENT_DATE - INTERVAL '46 months')::date, 'Regime special', NULL, 7, 3), -- ~46 mesi (adulto)
    ('Daisy', 'FEMALE', (CURRENT_DATE - INTERVAL '28 months')::date, NULL, NULL, 7, 5),          -- ~28 mesi (adulto)
    ('Bruno', 'MALE', (CURRENT_DATE - INTERVAL '55 months')::date, NULL, NULL, 8, 2),            -- ~55 mesi (adulto, owner BANNED)
    ('Filou', 'MALE', (CURRENT_DATE - INTERVAL '3 months')::date, NULL, NULL, 1, 4),             -- ~3 mesi alla seance 1 (oggi): cucciolo, fascia 0-5, e coerente col messaggio di Mario ("chiot de 3 mois")
    ('Nino', 'MALE', (CURRENT_DATE - INTERVAL '2 months')::date, NULL, NULL, 2, 5),              -- ~2 mesi alla seance 1 (oggi): cucciolo, fascia 0-5, e l'eta minima annunciata dal coach ("des 2 mois")
    ('Gribouille', 'FEMALE', (CURRENT_DATE - INTERVAL '7 months')::date, NULL, NULL, 3, 1),      -- ~8 mesi al corso (fascia 6-12)
    ('Junior', 'MALE', (CURRENT_DATE - INTERVAL '16 months')::date, NULL, NULL, 5, 3);           -- ~18 mesi al corso (fascia 12-24)

-- CourseType con fasce d'eta in MESI. Adulte: age_max NULL = nessun tetto.
-- id 1: Ecole du chiot 0-5 | id 2: Education de base 6-12 | id 3: Education intermediaire 12-24 | id 4: Adulte 24-+inf
INSERT INTO course_type (name, description, age_min, age_max, image) VALUES
    ('Ecole du chiot', 'Socialisation et premieres bases pour les chiots de moins de 5 mois', 0, 5, 'dogs/nakanoki-kojika-qcluyvXNGQY-unsplash.webp'),
    ('Education de base', 'Assis, couche, rappel: les fondamentaux pour les jeunes chiens de 6 a 12 mois', 6, 12, 'dogs/richard-bell-zz3ojIr2ywA-unsplash.webp'),
    ('Education intermediaire', 'Consolidation de l''obeissance et marche au pied pour les chiens de 12 a 24 mois', 12, 24, 'dogs/james-tiono-0dyNUybCrpY-unsplash.webp'),
    ('Adulte', 'Perfectionnement et parcours pour chiens adultes (plus de 24 mois), prerequis d''obeissance exiges', 24, NULL, 'dogs/alex-hay-vvyyy7hyEwA-unsplash.webp');

-- Seances (course). id = ordine di insert. Date RELATIVE a CURRENT_DATE.
-- Future OPEN con posti liberi (1-4), piena (5), annullata/non-OPEN (6), quasi piena (7), passate (8-9).
--
-- SETTIMANA CORRENTE (demo/soutenance). Le seance 1, 6 e 7 sono ancorate alla settimana in corso, non a
-- un offset libero: senza di esse il riquadro « Cette semaine » del tableau de bord coach apre su 0/0/0%
-- e il planning si apre sulla seance piu vecchia. L'ancoraggio usa date_trunc('week', ...) — che in
-- Postgres cade sul LUNEDI, la stessa convenzione delle bornes lun->dim calcolate dal frontend
-- (coach/dashboard.ts, weekBounds) — e non un CURRENT_DATE + n giorni, che a seconda del giorno di
-- esecuzione scivolerebbe nella settimana successiva.
--   * seance 1 -> OGGI: e la « prochaine seance » del coach 9 e resta FUTURA (BookingPolicy verifica
--     isBefore(today): oggi non e passato), quindi i casi 1/3/4 e il successo di Nino restano validi.
--   * seance 6 e 7 -> DOMENICA di questa settimana (lunedi + 6): sempre >= oggi qualunque sia il giorno
--     corrente, quindi restano future come richiedono i casi 6 e 2 senza dipendere dal giorno del run.
INSERT INTO course (date, course_status, min_participants, max_participants, start_time, end_time, coach_id, course_type_id) VALUES
    (CURRENT_DATE, 'OPEN', 2, 8, '09:00', '10:00', 9, 1),   -- 1: Ecole du chiot, OGGI, posti liberi (Filou gia CONFIRMED -> duplicato; Nino puo prenotare)
    ((CURRENT_DATE + INTERVAL '61 days')::date, 'OPEN', 2, 6, '10:30', '11:30', 10, 2),  -- 2: Education de base, posti liberi
    ((CURRENT_DATE + INTERVAL '62 days')::date, 'OPEN', 2, 8, '14:00', '15:30', 11, 3),  -- 3: Education intermediaire, posti liberi
    ((CURRENT_DATE + INTERVAL '63 days')::date, 'OPEN', 2, 8, '16:00', '17:00', 12, 4),  -- 4: Adulte (requiredSkills) -> caso 8: Max ok, Rex no
    ((CURRENT_DATE + INTERVAL '65 days')::date, 'OPEN', 2, 3, '09:00', '10:00', 12, 4),  -- 5: Adulte, PIENA (3 CONFIRMED == max, status OPEN)
    ((date_trunc('week', CURRENT_DATE)::date + 6), 'CANCELLED', 2, 4, '11:00', '12:00', 9, 4),   -- 6: Adulte, DOMENICA di questa settimana, status non OPEN (CANCELLED) -> badge « Annulee » nel planning coach
    ((date_trunc('week', CURRENT_DATE)::date + 6), 'OPEN', 2, 4, '14:00', '15:00', 12, 4),  -- 7: Adulte, DOMENICA di questa settimana, quasi piena (3 CONFIRMED, 1 libero)
    ((CURRENT_DATE - INTERVAL '90 days')::date, 'COMPLETED', 2, 8, '09:00', '10:00', 9, 1), -- 8: PASSATA (+ status non OPEN)
    ((CURRENT_DATE - INTERVAL '60 days')::date, 'CANCELLED', 2, 6, '09:00', '10:30', 10, 2); -- 9: passata e annullata

-- Reservations (course_id, dog_id, status, made_at, comment). Solo CONFIRMED occupano posto.
INSERT INTO reservation (course_id, dog_id, reservation_status, made_at, comment) VALUES
    (1, 11, 'CONFIRMED', CURRENT_DATE - INTERVAL '12 days' + INTERVAL '8 hours', 'Premier cours pour Filou'), -- occupa 1 posto su seance 1
    (2, 13, 'CONFIRMED', CURRENT_DATE - INTERVAL '12 days' + INTERVAL '9 hours', NULL),
    (2, 6,  'CANCELLED', CURRENT_DATE - INTERVAL '11 days' + INTERVAL '9 hours', 'Annule: ne compte pas dans les places'), -- CANCELLED non conta
    (3, 14, 'CONFIRMED', CURRENT_DATE - INTERVAL '12 days' + INTERVAL '10 hours', NULL),
    (5, 6,  'CONFIRMED', CURRENT_DATE - INTERVAL '10 days' + INTERVAL '8 hours', NULL),           -- seance 5 piena: 3/3 (orari sfalsati -> ordine deterministico)
    (5, 7,  'CONFIRMED', CURRENT_DATE - INTERVAL '10 days' + INTERVAL '8 hours 10 minutes', NULL),
    (5, 8,  'CONFIRMED', CURRENT_DATE - INTERVAL '10 days' + INTERVAL '8 hours 20 minutes', NULL),
    (6, 3,  'CANCELLED', CURRENT_DATE - INTERVAL '9 days' + INTERVAL '8 hours', NULL),            -- seance 6 (status CANCELLED): iscrizioni annullate col corso
    (6, 2,  'CANCELLED', CURRENT_DATE - INTERVAL '9 days' + INTERVAL '8 hours 10 minutes', NULL),
    (7, 1,  'CONFIRMED', CURRENT_DATE - INTERVAL '8 days' + INTERVAL '8 hours', NULL),            -- seance 7 quasi piena: 3/4
    (7, 4,  'CONFIRMED', CURRENT_DATE - INTERVAL '8 days' + INTERVAL '8 hours 10 minutes', NULL),
    (7, 9,  'CONFIRMED', CURRENT_DATE - INTERVAL '8 days' + INTERVAL '8 hours 20 minutes', NULL),
    (8, 4,  'CONFIRMED', CURRENT_DATE - INTERVAL '95 days' + INTERVAL '8 hours', 'Cours termine'); -- seance 8 passata (historique, prima del corso a -90 gg)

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

-- Messagerie a rubrica (08a): un thread per COPPIA canonica (user_low_id < user_high_id), materializzazione
-- differita (A2 -> ogni thread ha >=1 messaggio). Le 3 conversazioni del seed sono tutte membre<->coach:
-- la matrice destinatari e rispettata (mai membre<->membre). Gli id dei thread sono assegnati dall'IDENTITY
-- nell'ordine d'inserimento (1,2,3) — come per course/reservation — e referenziati da message.thread_id.
-- Progresso di lettura calibrato per la demo/soutenance: Mario (membre di smoke, id 1) ha il thread 1 con
-- hasNew=true (ultimo messaggio dal coach, non ancora letto) -> pallino non-letto visibile in rubrica e card
-- dashboard. E' un ID DI MESSAGGIO, non un istante: allo stesso istante «letto» e «non letto» sono entrambi
-- veri (per il mittente e per il destinatario), l'id no. Gli id dei messaggi sono quelli dell'IDENTITY nella
-- INSERT qui sotto: thread 1 -> messaggi 1-4, thread 2 -> 5-6, thread 3 -> 7.
INSERT INTO message_thread (user_low_id, user_high_id, low_last_read_message_id, high_last_read_message_id, last_message_at) VALUES
    -- Thread 1: Mario (1, membre) <-> Sophie (9, coach). Dernier message du coach (4), NON lu par Mario (3) -> hasNew=true cote Mario.
    (1, 9,  3, 4,       CURRENT_DATE - INTERVAL '7 days' + INTERVAL '11 hours 30 minutes'),
    -- Thread 2: Paolo (5, membre) <-> Sophie (9, coach). Reponse du coach (6) pas encore lue par Paolo (5).
    (5, 9,  5, 6,       CURRENT_DATE - INTERVAL '6 days' + INTERVAL '9 hours'),
    -- Thread 3: Giulia (4, membre) <-> Marie (11, coach). Question en attente (7), coach pas encore lue (NULL).
    (4, 11, 7, NULL,    CURRENT_DATE - INTERVAL '5 days' + INTERVAL '14 hours');

INSERT INTO message (thread_id, sender_id, content, sent_at) VALUES
    -- Thread 1 (Mario 1 <-> Sophie 9)
    (1, 1, 'Bonjour, est-ce que le cours pour chiot est adapte pour un chiot de 3 mois?', CURRENT_DATE - INTERVAL '7 days' + INTERVAL '10 hours'),
    (1, 9, 'Oui bien sur, l''Ecole du chiot est ouverte aux chiots des 2 mois.', CURRENT_DATE - INTERVAL '7 days' + INTERVAL '10 hours 30 minutes'),
    (1, 1, 'Merci beaucoup! Je vais inscrire Filou.', CURRENT_DATE - INTERVAL '7 days' + INTERVAL '11 hours'),
    (1, 9, 'N''hesitez pas si vous avez d''autres questions avant la premiere seance de Filou!', CURRENT_DATE - INTERVAL '7 days' + INTERVAL '11 hours 30 minutes'),
    -- Thread 2 (Paolo 5 <-> Sophie 9)
    (2, 5, 'Je dois annuler la reservation de Coco, elle est malade.', CURRENT_DATE - INTERVAL '6 days' + INTERVAL '8 hours'),
    (2, 9, 'Pas de probleme, bon retablissement a Coco!', CURRENT_DATE - INTERVAL '6 days' + INTERVAL '9 hours'),
    -- Thread 3 (Giulia 4 <-> Marie 11)
    (3, 4, 'Bonjour coach, Rocky a un probleme aux articulations, faut-il adapter les exercices?', CURRENT_DATE - INTERVAL '5 days' + INTERVAL '14 hours');

-- =====================================================================================
-- MAPPATURA 8 casi di rifiuto (ticket 05a) -> seance/cane del seed:
--  1. Eta non idonea      : Rex (id 1, adulto ~52m) su seance 1 (Ecole du chiot 0-5).
--  2. Seance piena        : seance 5 (Adulte, max 3, 3 CONFIRMED -> 0 posti, status OPEN).
--  3. Cane non di proprieta: dog 11 (owner 1) prenotato da un altro member (owner != caller).
--  4. Duplicato           : Filou (id 11) gia CONFIRMED su seance 1 -> ritentare la stessa.
--  5. Seance passata      : seance 8 (CURRENT_DATE - 90 gg) e seance 9 (CURRENT_DATE - 60 gg), < OGGI.
--  6. Seance non OPEN     : seance 6 (CANCELLED), seance 8 (COMPLETED), seance 9 (CANCELLED).
--  7. Socio non ACTIVE    : Rocky (id 5, owner 4 SUSPENDED) o Bruno (id 10, owner 8 BANNED) su seance 4
--                           (Adulte OPEN/libera; entrambi adulti e con tutte le skill -> unico motivo = stato socio).
--  8. requiredSkills manc.: seance 4 (Adulte, richiede 1,2,3). Rex (id 1) manca Rappel -> KO;
--                           Max (id 3) possiede tutte -> OK.
-- Successo (CONFIRMED)     : Nino (id 12, cucciolo, owner 2 ACTIVE) su seance 1 (posti liberi);
--                           Max (id 3) su seance 4 (adulto ACTIVE con tutte le skill).
-- Quasi piena              : seance 7 (Adulte, 3/4).
-- =====================================================================================
