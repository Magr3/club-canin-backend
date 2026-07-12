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

-- 10 Dogs
INSERT INTO dog (name, sex, date_of_birth, medical_notes, photo, owner_id, breed_id) VALUES
    ('Rex', 'MALE', '2022-03-15', NULL, NULL, 1, 2),
    ('Luna', 'FEMALE', '2023-06-20', 'Allergie au poulet', NULL, 1, 1),
    ('Max', 'MALE', '2021-11-05', NULL, NULL, 2, 3),
    ('Bella', 'FEMALE', '2024-01-10', NULL, NULL, 3, 4),
    ('Rocky', 'MALE', '2023-09-01', 'Probleme articulation', NULL, 4, 1),
    ('Coco', 'FEMALE', '2022-07-25', NULL, NULL, 5, 5),
    ('Nala', 'FEMALE', '2023-02-14', NULL, NULL, 6, 1),
    ('Oscar', 'MALE', '2022-08-30', 'Regime special', NULL, 7, 3),
    ('Daisy', 'FEMALE', '2024-03-18', NULL, NULL, 7, 5),
    ('Bruno', 'MALE', '2021-12-01', NULL, NULL, 8, 2);

INSERT INTO course_type (name, description, age_min, age_max, image) VALUES
    ('Socialisation', 'Apprendre a votre chien a interagir avec les autres chiens et les humains', 0, 2, 'dogs/james-tiono-0dyNUybCrpY-unsplash.webp'),
    ('Dressage', 'Cours de dressage et obeissance de base: assis, couche, rappel', 1, 10, 'dogs/richard-bell-zz3ojIr2ywA-unsplash.webp'),
    ('Parcours Sportifs', 'Parcours d''agility avec obstacles, tunnels et slaloms', 2, 8, 'dogs/alex-hay-vvyyy7hyEwA-unsplash.webp'),
    ('Education Chiot', 'Programme adapte aux chiots pour les bases de l''education', 0, 1, 'dogs/nakanoki-kojika-qcluyvXNGQY-unsplash.webp');

INSERT INTO course (date, course_status, min_participants, max_participants, start_time, end_time, coach_id, course_type_id) VALUES
    ('2026-04-15', 'OPEN', 2, 8, '09:00', '10:00', 9, 1),
    ('2026-04-15', 'OPEN', 2, 6, '10:30', '11:30', 10, 2),
    ('2026-04-16', 'OPEN', 3, 10, '14:00', '15:30', 11, 3),
    ('2026-04-17', 'FULL', 2, 4, '09:00', '10:00', 12, 4),
    ('2026-04-18', 'OPEN', 2, 8, '16:00', '17:00', 9, 2),
    ('2026-04-20', 'CANCELLED', 2, 6, '09:00', '10:30', 10, 1);

-- Reservations (course_id, dog_id)
INSERT INTO reservation (course_id, dog_id, reservation_status, made_at, comment) VALUES
    (1, 1, 'CONFIRMED', '2026-04-10 08:00:00', NULL),
    (1, 2, 'CONFIRMED', '2026-04-10 09:30:00', 'Premier cours pour Luna'),
    (1, 7, 'CONFIRMED', '2026-04-11 10:00:00', NULL),
    (2, 3, 'CONFIRMED', '2026-04-10 14:00:00', NULL),
    (2, 1, 'CONFIRMED', '2026-04-11 08:00:00', NULL),
    (3, 5, 'CONFIRMED', '2026-04-12 11:00:00', 'Attention articulation'),
    (3, 8, 'CONFIRMED', '2026-04-12 12:00:00', NULL),
    (4, 4, 'CONFIRMED', '2026-04-13 09:00:00', NULL),
    (4, 9, 'CONFIRMED', '2026-04-13 10:00:00', NULL),
    (5, 6, 'CANCELLED', '2026-04-14 08:00:00', 'Annule pour raison medicale');

-- Skills
INSERT INTO skill (name) VALUES
    ('Assis'),
    ('Couche'),
    ('Rappel'),
    ('Pas bouger'),
    ('Marche au pied'),
    ('Saut d''obstacle');

-- CourseType <-> Skill (required skills per course type)
INSERT INTO course_type_skill (course_type_id, skill_id) VALUES
    (2, 1),
    (2, 2),
    (2, 3),
    (3, 3),
    (3, 5),
    (3, 6);

-- Acquired skills (dog_id, skill_id, coach_id, acquisition_date)
INSERT INTO acquired_skill (dog_id, skill_id, coach_id, acquisition_date) VALUES
    (1, 1, 10, '2026-02-10'),
    (1, 2, 10, '2026-03-05'),
    (2, 1, 9, '2026-03-20'),
    (3, 1, 10, '2025-12-15'),
    (3, 2, 10, '2026-01-20'),
    (3, 3, 10, '2026-02-28'),
    (7, 1, 9, '2026-03-25');

-- Messages
INSERT INTO message (content, is_read, sent_at, sender_id, receiver_id) VALUES
    ('Bonjour, est-ce que le cours de socialisation est adapte pour un chiot de 6 mois?', true, '2026-04-08 10:00:00', 1, 9),
    ('Oui bien sur, le cours est ouvert aux chiots des 3 mois.', true, '2026-04-08 10:30:00', 9, 1),
    ('Merci beaucoup! Je vais inscrire Luna.', true, '2026-04-08 11:00:00', 1, 9),
    ('Je dois annuler la reservation de Coco pour le dressage, elle est malade.', true, '2026-04-13 08:00:00', 5, 9),
    ('Pas de probleme, bon retablissement a Coco!', false, '2026-04-13 09:00:00', 9, 5),
    ('Bonjour coach, Rocky a un probleme aux articulations, faut-il adapter les exercices?', false, '2026-04-14 14:00:00', 4, 11);