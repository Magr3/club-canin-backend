INSERT INTO app_user (first_name, last_name, email, phone_number, password, photo, registration_date)
VALUES
    ('Mario', 'Rossi', 'mario@test.it', '3331112222', 'password123', NULL, '2025-01-10'),
    ('Luca', 'Bianchi', 'luca@test.it', '3332223333', 'password123', NULL, '2025-02-15'),
    ('Anna', 'Verdi', 'anna@test.it', NULL, 'password123', NULL, '2025-03-20'),
    ('Giulia', 'Neri', 'giulia@test.it', '3334445555', 'password123', 'giulia.jpg', '2025-04-05'),
    ('Paolo', 'Gialli', 'paolo@test.it', '3335556666', 'password123', NULL, '2025-05-12');

INSERT INTO breed (name) VALUES
    ('Labrador'),
    ('Berger Allemand'),
    ('Golden Retriever'),
    ('Bulldog Francais'),
    ('Caniche');

INSERT INTO dog (name, sex, date_of_birth, medical_notes, photo, user_id, breed_id) VALUES
    ('Rex', 'MALE', '2022-03-15', NULL, NULL, 1, 2),
    ('Luna', 'FEMALE', '2023-06-20', 'Allergie au poulet', NULL, 1, 1),
    ('Max', 'MALE', '2021-11-05', NULL, NULL, 2, 3),
    ('Bella', 'FEMALE', '2024-01-10', NULL, NULL, 3, 4),
    ('Rocky', 'MALE', '2023-09-01', 'Probleme articulation', NULL, 4, 1),
    ('Coco', 'FEMALE', '2022-07-25', NULL, NULL, 5, 5);