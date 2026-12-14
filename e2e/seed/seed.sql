CREATE TABLE IF NOT EXISTS RESUME (
    resume_id INTEGER PRIMARY KEY,
    name TEXT,
    title TEXT,
    shortSummary TEXT,
    summary TEXT
);

CREATE TABLE IF NOT EXISTS EXPERIENCE (
    experience_id INTEGER PRIMARY KEY AUTOINCREMENT,
    resume_id INTEGER,
    role TEXT,
    company TEXT,
    duration TEXT,
    description TEXT,
    order_text TEXT
);

CREATE TABLE IF NOT EXISTS EDUCATION (
    education_id INTEGER PRIMARY KEY AUTOINCREMENT,
    resume_id INTEGER,
    degree TEXT,
    school TEXT,
    duration TEXT
);

CREATE TABLE IF NOT EXISTS SKILLS (
    skill_id INTEGER PRIMARY KEY AUTOINCREMENT,
    resume_id INTEGER,
    label TEXT
);

CREATE TABLE IF NOT EXISTS Projects (
    project_id INTEGER PRIMARY KEY AUTOINCREMENT,
    title TEXT,
    category TEXT,
    short_description TEXT,
    long_description TEXT,
    image_url TEXT
);

CREATE TABLE IF NOT EXISTS ProjectTechnologies (
    project_id INTEGER,
    technology_name TEXT
);

CREATE TABLE IF NOT EXISTS auth (
    password TEXT
);

DELETE FROM ProjectTechnologies;
DELETE FROM Projects;
DELETE FROM SKILLS;
DELETE FROM EDUCATION;
DELETE FROM EXPERIENCE;
DELETE FROM RESUME;
DELETE FROM auth;
DELETE FROM sqlite_sequence WHERE name IN ('Projects','EXPERIENCE','EDUCATION','SKILLS');

INSERT INTO RESUME VALUES (1, 'Phillip', 'Software Engineer', 'Building great software.', 'Full career summary here.');
INSERT INTO EXPERIENCE (resume_id, role, company, duration, description, order_text)
    VALUES (1, 'Senior Engineer', 'Acme Corp', '2020-2023', 'Led development efforts.', '1');
INSERT INTO EDUCATION (resume_id, degree, school, duration)
    VALUES (1, 'BS Computer Science', 'State University', '2016-2020');
INSERT INTO SKILLS (resume_id, label) VALUES (1, 'TypeScript');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Portfolio Site', 'Web', 'My personal portfolio site.', 'A full-stack site built with Spring Boot and React.');
INSERT INTO ProjectTechnologies VALUES (1, 'React');
INSERT INTO ProjectTechnologies VALUES (1, 'TypeScript');
-- Extra projects so /projects has several rows of cards (telemetry interaction tests).
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 2', 'Web', 'Sample project 2 for telemetry tests.', 'Details for sample project 2.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 3', 'Web', 'Sample project 3 for telemetry tests.', 'Details for sample project 3.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 4', 'Web', 'Sample project 4 for telemetry tests.', 'Details for sample project 4.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 5', 'Web', 'Sample project 5 for telemetry tests.', 'Details for sample project 5.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 6', 'Web', 'Sample project 6 for telemetry tests.', 'Details for sample project 6.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 7', 'Web', 'Sample project 7 for telemetry tests.', 'Details for sample project 7.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 8', 'Web', 'Sample project 8 for telemetry tests.', 'Details for sample project 8.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 9', 'Web', 'Sample project 9 for telemetry tests.', 'Details for sample project 9.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 10', 'Web', 'Sample project 10 for telemetry tests.', 'Details for sample project 10.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 11', 'Web', 'Sample project 11 for telemetry tests.', 'Details for sample project 11.');
INSERT INTO Projects (title, category, short_description, long_description)
    VALUES ('Sample Project 12', 'Web', 'Sample project 12 for telemetry tests.', 'Details for sample project 12. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window. A long write-up that makes this detail page taller than the window.');
INSERT INTO auth VALUES ('$2a$10$qeM1y0NL4F98RifFcHcyv.9iF/HzvgVviuGh5Txd2JS4bGFYo0bQK');
