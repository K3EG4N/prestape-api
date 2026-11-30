-- =============================================================================
-- Prestape API · Datos de prueba
-- -----------------------------------------------------------------------------
-- Ejecutar después de database/schema.sql, sólo en bases de desarrollo o
-- evaluación. NUNCA en producción: crea usuarios con contraseñas conocidas.
--
-- Las contraseñas están cifradas con BCrypt (los usuarios se crearon con el
-- endpoint de registro de la API). Usuarios de prueba: ver database/README.md.
--
-- Contenido: 5 usuarios (uno por rol) con perfil, 5 categorías, 12 equipos
-- (uno en mantenimiento), 1 kit, menús por rol y 6 préstamos que cubren todos
-- los estados: PENDING_PICKUP, ACTIVE, RETURNED y CANCELLED.
-- =============================================================================

--
-- PostgreSQL database dump
--


SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Data for Name: equipment_categories; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.equipment_categories (id, name, description, created_at, updated_at, deleted_at) VALUES
	(1, 'Laptops', 'Computadoras portátiles para prácticas', '2026-11-29 23:22:58.230242-05', '2026-11-29 23:22:58.230242-05', NULL),
	(2, 'Proyectores', 'Proyectores multimedia', '2026-11-29 23:22:58.230242-05', '2026-11-29 23:22:58.230242-05', NULL),
	(3, 'Cámaras', 'Cámaras fotográficas y de video', '2026-11-29 23:22:58.230242-05', '2026-11-29 23:22:58.230242-05', NULL),
	(4, 'Audio', 'Micrófonos, parlantes y grabadoras', '2026-11-29 23:22:58.230242-05', '2026-11-29 23:22:58.230242-05', NULL),
	(5, 'Electrónica', 'Microcontroladores, sensores y multímetros', '2026-11-29 23:22:58.230242-05', '2026-11-29 23:22:58.230242-05', NULL);

--
-- Data for Name: equipments; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.equipments (id, name, code, serial_number, description, availability, equipment_condition, condition_notes, equipment_category_id, created_at, updated_at, deleted_at) VALUES
	(2, 'Laptop Lenovo ThinkPad E14', 'EQ-NF4F', 'LNV-E14-002', NULL, 'AVAILABLE', 'GOOD', NULL, 1, '2026-11-29 23:22:58.605986-05', '2026-11-29 23:22:58.605986-05', NULL),
	(12, 'Multímetro Fluke 101', 'EQ-JCU5', 'FLK-101-001', NULL, 'AVAILABLE', 'WORN', NULL, 5, '2026-11-29 23:22:58.825391-05', '2026-11-29 23:22:58.825391-05', NULL),
	(6, 'Proyector BenQ MS560', 'EQ-NBBQ', 'BNQ-560-001', 'Lámpara dañada', 'IN_MAINTENANCE', 'DAMAGED', 'Lámpara quemada; en revisión técnica', 2, '2026-11-29 23:22:58.688637-05', '2026-11-29 23:22:58.92828-05', NULL),
	(1, 'Laptop Lenovo ThinkPad E14', 'EQ-2KDX', 'LNV-E14-001', NULL, 'LOANED', 'GOOD', NULL, 1, '2026-11-29 23:22:58.582886-05', '2026-11-29 23:22:59.233208-05', NULL),
	(3, 'Laptop HP ProBook 440', 'EQ-7YCM', 'HP-440-001', NULL, 'AVAILABLE', 'WORN', NULL, 1, '2026-11-29 23:22:58.627515-05', '2026-11-29 23:22:59.430918-05', NULL),
	(11, 'Arduino Uno R3', 'EQ-GB74', 'ARD-UNO-001', NULL, 'AVAILABLE', 'GOOD', NULL, 5, '2026-11-29 23:22:58.804281-05', '2026-11-29 23:22:59.430918-05', NULL),
	(4, 'Laptop Dell Latitude 3420', 'EQ-MK5M', 'DEL-3420-001', NULL, 'LOANED', 'GOOD', NULL, 1, '2026-11-29 23:22:58.650958-05', '2026-11-29 23:22:59.474283-05', NULL),
	(8, 'Trípode Manfrotto Compact', 'EQ-E5ZB', 'MAN-TRI-001', NULL, 'AVAILABLE', 'GOOD', NULL, 3, '2026-11-29 23:22:58.735943-05', '2026-11-29 23:22:59.663131-05', NULL),
	(9, 'Micrófono Rode VideoMic Go', 'EQ-EVV3', 'ROD-VMG-001', NULL, 'AVAILABLE', 'GOOD', NULL, 3, '2026-11-29 23:22:58.760125-05', '2026-11-29 23:22:59.663131-05', NULL),
	(7, 'Cámara Canon EOS Rebel T7', 'EQ-8N5G', 'CAN-T7-001', NULL, 'AVAILABLE', 'GOOD', NULL, 3, '2026-11-29 23:22:58.716816-05', '2026-11-29 23:22:59.663131-05', NULL),
	(5, 'Proyector Epson PowerLite X49', 'EQ-TWTE', 'EPS-X49-001', NULL, 'LOANED', 'GOOD', NULL, 2, '2026-11-29 23:22:58.67093-05', '2026-11-29 23:22:59.690007-05', NULL),
	(10, 'Parlante JBL Flip 6', 'EQ-QSPA', 'JBL-F6-001', NULL, 'LOANED', 'GOOD', NULL, 4, '2026-11-29 23:22:58.7825-05', '2026-11-29 23:22:59.701192-05', NULL);

--
-- Data for Name: kits; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.kits (id, name, code, description, created_at, updated_at, deleted_at) VALUES
	(1, 'Kit de grabación audiovisual', 'KT-667E', 'Cámara, trípode y micrófono', '2026-11-29 23:22:58.993675-05', '2026-11-29 23:22:58.993675-05', NULL);

--
-- Data for Name: kit_items; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.kit_items (kit_id, equipment_id) VALUES
	(1, 9),
	(1, 7),
	(1, 8);

--
-- Data for Name: users; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.users (id, username, email, password, created_at, updated_at, deleted_at, profile_completed, status) VALUES
	(1, NULL, 'admin@prestape.test', '$2a$10$7qIIICxGqx7KckkUGjoE5u3Wg/IMeTktAo3QqZBUdDcY/V5L.rrfu', '2026-11-29 23:22:29.71053-05', '2026-11-29 23:22:31.010127-05', NULL, true, 'ACTIVE'),
	(2, NULL, 'supervisor@prestape.test', '$2a$10$bqjQBVabaA.GOU.K4kML5eiMQCTFmRuCI3T8Q8ey1rzqX/fGd/9Pe', '2026-11-29 23:22:30.321054-05', '2026-11-29 23:22:31.11727-05', NULL, true, 'ACTIVE'),
	(3, NULL, 'estudiante1@prestape.test', '$2a$10$M/u/qtgVYzyHXFG.z.LMAe1tct3qupC2b8y1Y46j4LeYGwFMExkW6', '2026-11-29 23:22:30.56653-05', '2026-11-29 23:22:31.221781-05', NULL, true, 'ACTIVE'),
	(4, NULL, 'estudiante2@prestape.test', '$2a$10$FjOgT4F6sLRyPmepTf6pbOAF.WfOtuMU6GwnHHHPIpSn4ce4wWpsu', '2026-11-29 23:22:30.65601-05', '2026-11-29 23:22:31.322496-05', NULL, true, 'ACTIVE'),
	(5, NULL, 'docente@prestape.test', '$2a$10$1S9iZBzTYLnBbfasKdTM2.cn5J09Dzd9lOkb/ZZTEPiM6cI9Ovtme', '2026-11-29 23:22:30.732752-05', '2026-11-29 23:22:31.418199-05', NULL, true, 'ACTIVE');

--
-- Data for Name: loans; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.loans (id, code, requester_id, kit_id, status, scheduled_pickup_at, picked_up_at, scheduled_return_at, returned_at, cancelled_at, registered_by_id, delivered_by_id, received_by_id, notes, created_at, updated_at, deleted_at, returned_late) VALUES
	(1, 'PR-UTN9', 3, NULL, 'CANCELLED', '2026-12-15 09:00:00-05', NULL, '2026-12-15 17:00:00-05', NULL, '2026-11-29 23:22:59.198606-05', 1, NULL, NULL, 'Cancelado por el estudiante', '2026-11-29 23:22:59.132874-05', '2026-11-29 23:22:59.201211-05', NULL, false),
	(2, 'PR-5TKU', 3, NULL, 'PENDING_PICKUP', '2026-12-15 09:00:00-05', NULL, '2026-12-15 17:00:00-05', NULL, NULL, 1, NULL, NULL, 'Proyecto de base de datos', '2026-11-29 23:22:59.23218-05', '2026-11-29 23:22:59.23218-05', NULL, false),
	(3, 'PR-UJ2R', 4, NULL, 'RETURNED', '2026-12-15 09:00:00-05', '2026-11-29 23:22:59.390538-05', '2026-12-15 17:00:00-05', '2026-11-29 23:22:59.428908-05', NULL, 1, 1, 1, 'Práctica de IoT', '2026-11-29 23:22:59.304114-05', '2026-11-29 23:22:59.430918-05', NULL, false),
	(4, 'PR-HCMB', 4, NULL, 'ACTIVE', '2026-12-15 09:00:00-05', '2026-11-29 23:22:59.532305-05', '2026-12-15 17:00:00-05', NULL, NULL, 1, 1, NULL, 'Laboratorio de redes', '2026-11-29 23:22:59.472775-05', '2026-11-29 23:22:59.534312-05', NULL, false),
	(5, 'PR-QJMZ', 5, 1, 'RETURNED', '2026-12-15 09:00:00-05', '2026-11-29 23:22:59.631357-05', '2026-12-15 17:00:00-05', '2026-11-29 23:22:59.657601-05', NULL, 1, 1, 1, 'Grabación de clase modelo', '2026-11-29 23:22:59.573952-05', '2026-11-29 23:22:59.659611-05', NULL, false),
	(6, 'PR-9H8B', 5, NULL, 'PENDING_PICKUP', '2026-12-15 09:00:00-05', NULL, '2026-12-15 17:00:00-05', NULL, NULL, 1, NULL, NULL, 'Exposición de tesis', '2026-11-29 23:22:59.690007-05', '2026-11-29 23:22:59.690007-05', NULL, false);

--
-- Data for Name: loan_items; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.loan_items (id, loan_id, equipment_id, pickup_condition, return_condition) VALUES
	(1, 1, 1, NULL, NULL),
	(2, 2, 1, NULL, NULL),
	(3, 3, 11, 'GOOD', 'GOOD'),
	(4, 3, 3, 'WORN', 'WORN'),
	(5, 4, 4, 'GOOD', NULL),
	(6, 5, 8, 'GOOD', 'GOOD'),
	(7, 5, 9, 'GOOD', 'GOOD'),
	(8, 5, 7, 'GOOD', 'GOOD'),
	(9, 6, 5, NULL, NULL),
	(10, 6, 10, NULL, NULL);

--
-- Data for Name: menus; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.menus (id, name, "position", url, icon, created_at, updated_at, deleted_at) VALUES
	(1, 'Inicio', 1, '/', 'home', '2026-11-29 23:22:58.35779-05', '2026-11-29 23:22:58.35779-05', NULL),
	(2, 'Préstamos', 2, '/loans', 'loans', '2026-11-29 23:22:58.35779-05', '2026-11-29 23:22:58.35779-05', NULL),
	(3, 'Catálogo', 3, '/catalogs', 'catalog', '2026-11-29 23:22:58.35779-05', '2026-11-29 23:22:58.35779-05', NULL),
	(4, 'Usuarios', 4, '/users', 'users', '2026-11-29 23:22:58.35779-05', '2026-11-29 23:22:58.35779-05', NULL),
	(5, 'Configuración', 5, '/settings', 'settings', '2026-11-29 23:22:58.35779-05', '2026-11-29 23:22:58.35779-05', NULL);

--
-- Data for Name: menu_roles; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.menu_roles (menu_id, role_id) VALUES
	(1, 1),
	(1, 4),
	(1, 5),
	(1, 6),
	(2, 1),
	(2, 4),
	(2, 5),
	(2, 6),
	(3, 1),
	(3, 4),
	(3, 5),
	(3, 6),
	(4, 1),
	(4, 6),
	(5, 1),
	(5, 6);

--
-- Data for Name: people; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.people (id, code, document_number, first_name, middle_name, paternal_surname, maternal_surname, phone, user_id, created_at, updated_at, deleted_at) VALUES
	(1, '3SPK2M', '40000001', 'Carlos', 'Alberto', 'Ramírez', 'Torres', '987000001', 1, '2026-11-29 23:22:31.006374-05', '2026-11-29 23:22:31.006374-05', NULL),
	(2, 'DFW7G4', '40000002', 'María', NULL, 'Quispe', 'Huamán', '987000002', 2, '2026-11-29 23:22:31.11727-05', '2026-11-29 23:22:31.11727-05', NULL),
	(3, 'EDWUQ3', '70000001', 'Luis', 'Miguel', 'Fernández', 'Rojas', '987000003', 3, '2026-11-29 23:22:31.220782-05', '2026-11-29 23:22:31.220782-05', NULL),
	(4, 'ZGWV6M', '70000002', 'Ana', 'Lucía', 'Mendoza', 'Paredes', '987000004', 4, '2026-11-29 23:22:31.322496-05', '2026-11-29 23:22:31.322496-05', NULL),
	(5, 'NF9XFM', '10000001', 'Jorge', NULL, 'Salazar', 'Vega', '987000005', 5, '2026-11-29 23:22:31.418199-05', '2026-11-29 23:22:31.418199-05', NULL);

--
-- Data for Name: user_roles; Type: TABLE DATA; Schema: public; Owner: -
--

INSERT INTO public.user_roles (user_id, role_id) VALUES
	(3, 4),
	(4, 4),
	(5, 5),
	(1, 1),
	(2, 6);

--
-- Name: equipment_categories_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.equipment_categories_id_seq', 5, true);

--
-- Name: equipments_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.equipments_id_seq', 12, true);

--
-- Name: kits_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.kits_id_seq', 1, true);

--
-- Name: loan_items_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.loan_items_id_seq', 10, true);

--
-- Name: loans_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.loans_id_seq', 6, true);

--
-- Name: menu_items_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.menu_items_id_seq', 5, true);

--
-- Name: people_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.people_id_seq', 5, true);

--
-- Name: users_id_seq; Type: SEQUENCE SET; Schema: public; Owner: -
--

SELECT pg_catalog.setval('public.users_id_seq', 5, true);

--
-- PostgreSQL database dump complete
--


