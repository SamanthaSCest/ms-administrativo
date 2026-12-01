-- =====================================================================================================
-- DADOS DE EXEMPLO (somente perfil "mock"). Todos os nomes, CPFs, CNPJs, telefones e endereços são
-- fictícios; CPFs e CNPJs têm dígitos verificadores válidos para passar nas validações da API.
-- Roda depois de todas as migrations (db/migration) porque a versão é 1000. Não vai para produção:
-- a pasta db/mock só entra no Flyway pelo application-mock.yml.
-- =====================================================================================================

-- ---------------------------------------------------------------- Especialidades (8, 1 inativa)
INSERT INTO especialidades (nome, descricao, uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao) VALUES
    ('Clínica Geral', 'Atendimento clínico geral e encaminhamentos', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Cardiologia', 'Doenças do coração e do sistema circulatório', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Pediatria', 'Saúde de crianças e adolescentes', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Dermatologia', 'Pele, cabelos e unhas', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Ortopedia', 'Ossos, articulações, músculos e tendões', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Ginecologia e Obstetrícia', 'Saúde da mulher, gestação e parto', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Oftalmologia', 'Saúde dos olhos e da visão', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Acupuntura', 'Especialidade desativada (exemplo de cadastro inativo)', CAST(gen_random_uuid() AS VARCHAR(36)), FALSE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- ---------------------------------------------------------------- Usuários de acesso (login = CPF)
-- O keycloak_id é fixo: ao subir, o mock/CargaIdentidadeMock cadastra cada um no Keycloak em memória.
INSERT INTO usuarios (login, ativo, keycloak_id, data_criacao, data_modificacao) VALUES
    ('52998224725', TRUE,  '7f1c0000-0000-4000-8000-000000000001', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('12345678909', TRUE,  '7f1c0000-0000-4000-8000-000000000002', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('11144477735', TRUE,  '7f1c0000-0000-4000-8000-000000000003', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('93541134780', TRUE,  '7f1c0000-0000-4000-8000-000000000004', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('39053344705', TRUE,  '7f1c0000-0000-4000-8000-000000000005', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('71460238001', TRUE,  '7f1c0000-0000-4000-8000-000000000011', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('28625587887', TRUE,  '7f1c0000-0000-4000-8000-000000000012', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('04183390150', TRUE,  '7f1c0000-0000-4000-8000-000000000013', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('15182943083', TRUE,  '7f1c0000-0000-4000-8000-000000000014', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('46872231254', TRUE,  '7f1c0000-0000-4000-8000-000000000015', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('73540811087', FALSE, '7f1c0000-0000-4000-8000-000000000016', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- ---------------------------------------------------------------- Funcionários (1 por cargo, 2 recepcionistas)
INSERT INTO funcionarios (nome, cpf, email, telefone, data_nascimento, matricula, cargo, setor, data_admissao, usuario_id,
                          uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT v.nome, v.cpf, v.email, v.telefone, CAST(v.nascimento AS DATE), v.matricula, v.cargo, v.setor, CAST(v.admissao AS DATE), u.id,
       CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('Ana Paula Ribeiro',      '52998224725', 'ana.ribeiro@clinica.mock',    '(34) 99811-2001', '1984-02-11', 'ADM-0001', 'ADMINISTRADOR',          'Diretoria',     '2019-03-01'),
    ('Carla Mendes Souza',     '12345678909', 'carla.souza@clinica.mock',    '(34) 99811-2002', '1993-06-25', 'REC-0001', 'RECEPCIONISTA',          'Recepção',      '2021-08-16'),
    ('Bruno Henrique Lima',    '11144477735', 'bruno.lima@clinica.mock',     '(34) 99811-2003', '1999-10-03', 'REC-0002', 'RECEPCIONISTA',          'Recepção',      '2023-02-01'),
    ('Diego Alves Martins',    '93541134780', 'diego.martins@clinica.mock',  '(34) 99811-2004', '1990-12-19', 'EST-0001', 'ESTOQUISTA',             'Almoxarifado',  '2020-05-04'),
    ('Fernanda Costa Rocha',   '39053344705', 'fernanda.rocha@clinica.mock', '(34) 99811-2005', '1987-04-08', 'FIN-0001', 'RESPONSAVEL_FINANCEIRO', 'Financeiro',    '2018-11-12')
) AS v(nome, cpf, email, telefone, nascimento, matricula, cargo, setor, admissao)
JOIN usuarios u ON u.login = v.cpf;

-- ---------------------------------------------------------------- Médicos (6, 1 inativo)
INSERT INTO medicos (nome, cpf, email, telefone, data_nascimento, crm, uf_crm, usuario_id,
                     uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT v.nome, v.cpf, v.email, v.telefone, CAST(v.nascimento AS DATE), v.crm, v.uf, u.id,
       CAST(gen_random_uuid() AS VARCHAR(36)), v.ativo, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('Dr. Ricardo Almeida Prado',      '71460238001', 'ricardo.prado@clinica.mock',   '(34) 99722-3001', '1975-05-17', '123456', 'MG', TRUE),
    ('Dra. Juliana Ferraz Nogueira',   '28625587887', 'juliana.nogueira@clinica.mock','(34) 99722-3002', '1982-09-30', '234567', 'MG', TRUE),
    ('Dr. Marcos Vinícius Teixeira',   '04183390150', 'marcos.teixeira@clinica.mock', '(34) 99722-3003', '1979-01-22', '345678', 'MG', TRUE),
    ('Dra. Beatriz Campos Leal',       '15182943083', 'beatriz.leal@clinica.mock',    '(11) 99722-3004', '1988-03-12', '456789', 'SP', TRUE),
    ('Dra. Patrícia Gomes Duarte',     '46872231254', 'patricia.duarte@clinica.mock', '(34) 99722-3005', '1981-07-04', '567890', 'MG', TRUE),
    ('Dr. Eduardo Santana Reis',       '73540811087', 'eduardo.reis@clinica.mock',    '(34) 99722-3006', '1970-11-27', '678901', 'GO', FALSE)
) AS v(nome, cpf, email, telefone, nascimento, crm, uf, ativo)
JOIN usuarios u ON u.login = v.cpf;

INSERT INTO medico_especialidades (medico_id, especialidade_id)
SELECT m.id, e.id
FROM (VALUES
    ('123456', 'Clínica Geral'),
    ('123456', 'Cardiologia'),
    ('234567', 'Pediatria'),
    ('345678', 'Ortopedia'),
    ('456789', 'Dermatologia'),
    ('567890', 'Ginecologia e Obstetrícia'),
    ('678901', 'Oftalmologia')
) AS v(crm, especialidade)
JOIN medicos m ON m.crm = v.crm
JOIN especialidades e ON e.nome = v.especialidade;

-- ---------------------------------------------------------------- Convênios (5, 1 inativo)
INSERT INTO convenios (nome, registro_ans, cnpj, telefone, email, uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao) VALUES
    ('Saúde Integral',                 '412345', '11222333000181', '0800 700 1001', 'atendimento@saudeintegral.mock', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Vida Plena Assistência Médica',  '356789', '45781092000122', '0800 700 1002', 'contato@vidaplena.mock',         CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('MedPrev Planos de Saúde',        '398765', '60841257000106', '0800 700 1003', 'relacionamento@medprev.mock',    CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Bem Cuidar Saúde',               '421098', '23915746000120', '0800 700 1004', 'sac@bemcuidar.mock',             CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Clínica Fácil (descredenciado)', '300111', '78103625000176', '0800 700 1005', 'contato@clinicafacil.mock',      CAST(gen_random_uuid() AS VARCHAR(36)), FALSE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- ---------------------------------------------------------------- Salas (7, 1 inativa)
INSERT INTO salas (numero, tipo, andar, observacoes, uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao) VALUES
    ('101', 'CONSULTORIO',  '1º andar', 'Consultório com maca e eletrocardiógrafo',  CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('102', 'CONSULTORIO',  '1º andar', 'Consultório pediátrico',                    CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('103', 'CONSULTORIO',  '1º andar', NULL,                                        CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('104', 'CONSULTORIO',  '1º andar', 'Em reforma (exemplo de sala inativa)',      CAST(gen_random_uuid() AS VARCHAR(36)), FALSE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('201', 'EXAME',        '2º andar', 'Ultrassom e mapeamento de retina',          CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('202', 'PROCEDIMENTO', '2º andar', 'Pequenos procedimentos e curativos',        CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('301', 'CIRURGIA',     '3º andar', 'Centro cirúrgico ambulatorial',             CAST(gen_random_uuid() AS VARCHAR(36)), TRUE,  'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- ---------------------------------------------------------------- Responsáveis legais (3)
INSERT INTO responsaveis_legais (nome, cpf, telefone, email, parentesco, uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao) VALUES
    ('Roberto Carlos Pereira', '80621795089', '(34) 99633-4001', 'roberto.pereira@email.mock', 'Pai', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Mariana Souza Pereira',  '30214775852', '(34) 99633-4002', 'mariana.pereira@email.mock', 'Mãe', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('Helena Martins Freitas', '61809324505', '(34) 99633-4003', 'helena.freitas@email.mock',  'Avó', CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- ---------------------------------------------------------------- Pacientes (12: 3 menores com responsável, 1 inativo)
INSERT INTO pacientes (nome, cpf, email, telefone, telefone_fixo, data_nascimento, sexo,
                       cep, logradouro, numero, complemento, bairro, cidade, uf, responsavel_id,
                       consentimento_lgpd, versao_termo_lgpd, data_consentimento_lgpd,
                       uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT v.nome, v.cpf, v.email, v.telefone, v.fixo, CAST(v.nascimento AS DATE), v.sexo,
       v.cep, v.logradouro, v.numero, v.complemento, v.bairro, v.cidade, v.uf, r.id,
       v.lgpd, CASE WHEN v.lgpd THEN '1.0' END, CASE WHEN v.lgpd THEN CURRENT_TIMESTAMP END,
       CAST(gen_random_uuid() AS VARCHAR(36)), v.ativo, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('João Pedro Silva',         '92736405161', 'joao.silva@email.mock',     '(34) 99544-5001', '(34) 3241-1001', '1985-03-14', 'MASCULINO', '38440001', 'Rua das Acácias',        '120',  NULL,         'Centro',          'Araguari',   'MG', NULL,          TRUE,  TRUE),
    ('Maria Eduarda Santos',     '24581603790', 'maria.santos@email.mock',   '(34) 99544-5002', NULL,             '1992-07-22', 'FEMININO',  '38440120', 'Avenida Brasil',         '1500', 'Apto 302',   'Goiás',           'Araguari',   'MG', NULL,          TRUE,  TRUE),
    ('Lucas Gabriel Pereira',    '58372016453', NULL,                        '(34) 99633-4001', NULL,             '2015-05-10', 'MASCULINO', '38442050', 'Rua dos Ipês',           '45',   NULL,         'Bosque',          'Araguari',   'MG', '80621795089', FALSE, TRUE),
    ('Sofia Pereira',            '16049382778', NULL,                        '(34) 99633-4002', NULL,             '2019-11-02', 'FEMININO',  '38442050', 'Rua dos Ipês',           '45',   NULL,         'Bosque',          'Araguari',   'MG', '30214775852', FALSE, TRUE),
    ('Antônio Carlos Oliveira',  '87421593691', 'antonio.oliveira@email.mock','(34) 99544-5005', '(34) 3241-1005', '1950-01-30', 'MASCULINO', '38400100', 'Rua Goiás',              '890',  'Casa',       'Centro',          'Uberlândia', 'MG', NULL,          TRUE,  TRUE),
    ('Francisca Lima Barbosa',   '43210876517', 'francisca.lima@email.mock', '(34) 99544-5006', NULL,             '1968-09-18', 'FEMININO',  '38441300', 'Rua Padre Anchieta',     '77',   NULL,         'Santa Helena',    'Araguari',   'MG', NULL,          FALSE, TRUE),
    ('Gabriel Henrique Moura',   '69753102461', 'gabriel.moura@email.mock',  '(34) 99544-5007', NULL,             '2001-12-05', 'MASCULINO', '38443010', 'Avenida Minas Gerais',   '2300', 'Bloco B',    'Industrial',      'Araguari',   'MG', NULL,          TRUE,  TRUE),
    ('Larissa Fernandes Cruz',   '35082641905', 'larissa.cruz@email.mock',   '(34) 99544-5008', NULL,             '1997-04-27', 'FEMININO',  '38408200', 'Rua Rio Grande do Sul',  '318',  NULL,         'Aparecida',       'Uberlândia', 'MG', NULL,          FALSE, TRUE),
    ('Pedro Henrique Araújo',    '81462957382', 'pedro.araujo@email.mock',   '(34) 99544-5009', '(34) 3241-1009', '1979-08-08', 'MASCULINO', '38440200', 'Praça Gaioso Neves',     '10',   'Sala 4',     'Centro',          'Araguari',   'MG', NULL,          TRUE,  TRUE),
    ('Valentina Freitas Gomes',  '20974136840', NULL,                        '(34) 99633-4003', NULL,             '2012-02-14', 'FEMININO',  '38444100', 'Rua Tiradentes',         '501',  NULL,         'Brasília',        'Araguari',   'MG', '61809324505', TRUE,  TRUE),
    ('Rafael Augusto Nunes',     '76135804235', 'rafael.nunes@email.mock',   '(34) 99544-5011', NULL,             '1988-06-19', 'MASCULINO', '38440300', 'Rua Coronel Belchior',   '66',   NULL,         'Centro',          'Araguari',   'MG', NULL,          FALSE, FALSE),
    ('Alex Rodrigues Dias',      '43826519728', 'alex.dias@email.mock',      '(34) 99544-5012', NULL,             '1995-10-10', 'OUTRO',     '38445000', 'Rua das Palmeiras',      '1020', NULL,         'Amorim',          'Araguari',   'MG', NULL,          TRUE,  TRUE)
) AS v(nome, cpf, email, telefone, fixo, nascimento, sexo, cep, logradouro, numero, complemento, bairro, cidade, uf, cpf_responsavel, lgpd, ativo)
LEFT JOIN responsaveis_legais r ON r.cpf = v.cpf_responsavel;

-- ---------------------------------------------------------------- Vínculos paciente x convênio
-- Vigentes, um vencido, um desvinculado (histórico) e um com convênio inativo (não vigente).
INSERT INTO pacientes_convenios (uuid, paciente_id, convenio_id, numero_carteirinha, validade, ativo,
                                 criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT CAST(gen_random_uuid() AS VARCHAR(36)), p.id, c.id, v.carteirinha, CAST(v.validade AS DATE), v.ativo,
       'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('92736405161', '412345', '0001234500018', '2027-12-31', TRUE),
    ('24581603790', '356789', '7788990011223', '2027-06-30', TRUE),
    ('24581603790', '398765', 'MP-20230045',   '2025-06-30', TRUE),
    ('58372016453', '412345', '0001234500026', '2027-03-31', TRUE),
    ('87421593691', '398765', 'MP-20190012',   NULL,         TRUE),
    ('81462957382', '421098', 'BC-554433',     '2027-01-31', TRUE),
    ('69753102461', '356789', '7788990099887', '2026-12-31', FALSE),
    ('16049382778', '300111', 'CF-000321',     '2027-12-31', TRUE)
) AS v(cpf, ans, carteirinha, validade, ativo)
JOIN pacientes p ON p.cpf = v.cpf
JOIN convenios c ON c.registro_ans = v.ans;

-- ---------------------------------------------------------------- Insumos (9)
INSERT INTO insumos (codigo, nome, descricao, unidade_medida, custo_unitario, uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao) VALUES
    ('INS-001', 'Luva de procedimento',        'Par de luvas de látex, tamanho M',  'PAR', 0.8500,  CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('INS-002', 'Seringa descartável 5 ml',    'Seringa sem agulha',                'UN',  0.6200,  CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('INS-003', 'Agulha 25x7',                 'Agulha hipodérmica descartável',    'UN',  0.1800,  CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('INS-004', 'Gaze estéril',                'Pacote com 10 compressas',          'PCT', 2.4000,  CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('INS-005', 'Álcool 70%',                  'Frasco de 1 litro',                 'L',   12.9000, CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('INS-006', 'Gel condutor',                'Gel para ultrassom, frasco de 1 kg','KG',  18.5000, CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('INS-007', 'Fio de sutura nylon 4-0',     'Fio com agulha, envelope',          'UN',  9.7500,  CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('INS-008', 'Eletrodo descartável',        'Eletrodo adulto para ECG',          'UN',  0.4500,  CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
    ('INS-009', 'Esparadrapo',                 'Rolo 10 cm x 4,5 m',                'RL',  7.3000,  CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- ---------------------------------------------------------------- Procedimentos e exames (7)
INSERT INTO procedimentos (especialidade_id, codigo_tuss, nome, descricao, duracao_minutos, valor_base, tipo,
                           uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT e.id, v.tuss, v.nome, v.descricao, v.duracao, v.valor, v.tipo,
       CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('Cardiologia',               '40101010', 'Eletrocardiograma (ECG)',                  'ECG convencional de 12 derivações',   20, 80.00,  'EXAME'),
    ('Clínica Geral',             '40901122', 'Ultrassonografia de abdome total',         'Exame de imagem do abdome',           30, 180.00, 'EXAME'),
    ('Clínica Geral',             '30101123', 'Curativo simples',                         'Limpeza e curativo de ferimento',     15, 60.00,  'PROCEDIMENTO'),
    ('Dermatologia',              '30101921', 'Exérese de lesão de pele',                 'Retirada de pequena lesão com sutura',40, 350.00, 'PROCEDIMENTO'),
    ('Ortopedia',                 '30725024', 'Infiltração articular',                    'Aplicação de medicamento na articulação', 30, 220.00, 'PROCEDIMENTO'),
    ('Ginecologia e Obstetrícia', '40601110', 'Coleta de citopatológico (Papanicolau)',   'Coleta de material cérvico-vaginal',  20, 90.00,  'PROCEDIMENTO'),
    ('Oftalmologia',              '41301250', 'Mapeamento de retina',                     'Exame de fundo de olho',              30, 150.00, 'EXAME')
) AS v(especialidade, tuss, nome, descricao, duracao, valor, tipo)
JOIN especialidades e ON e.nome = v.especialidade;

INSERT INTO insumos_procedimento (procedimento_id, insumo_id, quantidade, uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT p.id, i.id, v.quantidade, CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('40101010', 'INS-008', 10.000),
    ('40101010', 'INS-005', 0.050),
    ('40901122', 'INS-006', 0.100),
    ('40901122', 'INS-004', 1.000),
    ('30101123', 'INS-001', 1.000),
    ('30101123', 'INS-004', 2.000),
    ('30101123', 'INS-009', 0.100),
    ('30101123', 'INS-005', 0.020),
    ('30101921', 'INS-001', 2.000),
    ('30101921', 'INS-002', 1.000),
    ('30101921', 'INS-003', 2.000),
    ('30101921', 'INS-004', 2.000),
    ('30101921', 'INS-007', 1.000),
    ('30725024', 'INS-001', 1.000),
    ('30725024', 'INS-002', 1.000),
    ('30725024', 'INS-003', 1.000),
    ('30725024', 'INS-005', 0.020),
    ('40601110', 'INS-001', 1.000)
) AS v(tuss, codigo, quantidade)
JOIN procedimentos p ON p.codigo_tuss = v.tuss
JOIN insumos i ON i.codigo = v.codigo;

-- ---------------------------------------------------------------- Custos dos médicos (consulta e procedimento)
-- Dr. Ricardo tem um custo antigo (2025) e o vigente (2026 em diante) para mostrar o histórico de vigência.
INSERT INTO custos_medicos (tipo, medico_id, valor, vigencia_inicio, vigencia_fim, especialidade_id, procedimento_id,
                            uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT 'CONSULTA', m.id, v.valor, CAST(v.inicio AS DATE), CAST(v.fim AS DATE), e.id, NULL,
       CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('123456', 'Clínica Geral',             130.00, '2025-01-01', '2025-12-31'),
    ('123456', 'Clínica Geral',             150.00, '2026-01-01', NULL),
    ('123456', 'Cardiologia',               250.00, '2026-01-01', NULL),
    ('234567', 'Pediatria',                 200.00, '2026-01-01', NULL),
    ('345678', 'Ortopedia',                 220.00, '2026-01-01', NULL),
    ('456789', 'Dermatologia',              230.00, '2026-01-01', NULL),
    ('567890', 'Ginecologia e Obstetrícia', 210.00, '2026-01-01', NULL),
    ('678901', 'Oftalmologia',              190.00, '2026-01-01', NULL)
) AS v(crm, especialidade, valor, inicio, fim)
JOIN medicos m ON m.crm = v.crm
JOIN especialidades e ON e.nome = v.especialidade;

INSERT INTO custos_medicos (tipo, medico_id, valor, vigencia_inicio, vigencia_fim, especialidade_id, procedimento_id,
                            uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT 'PROCEDIMENTO', m.id, v.valor, CAST(v.inicio AS DATE), NULL, NULL, p.id,
       CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('123456', '40101010', 60.00,  '2026-01-01'),
    ('123456', '40901122', 120.00, '2026-01-01'),
    ('123456', '30101123', 40.00,  '2026-01-01'),
    ('456789', '30101921', 250.00, '2026-01-01'),
    ('345678', '30725024', 160.00, '2026-01-01'),
    ('567890', '40601110', 70.00,  '2026-01-01'),
    ('678901', '41301250', 110.00, '2026-01-01')
) AS v(crm, tuss, valor, inicio)
JOIN medicos m ON m.crm = v.crm
JOIN procedimentos p ON p.codigo_tuss = v.tuss;

-- ---------------------------------------------------------------- Disponibilidades (agenda semanal + exceções)
INSERT INTO disponibilidades_medicas (tipo, medico_id, sala_id, hora_inicial, hora_final, observacoes, dia_semana,
                                      uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT 'DIARIA', m.id, s.id, CAST(v.inicio AS TIME), CAST(v.fim AS TIME), v.obs, v.dia,
       CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('123456', '101', 'SEGUNDA', '08:00:00', '12:00:00', 'Clínica geral'),
    ('123456', '101', 'QUARTA',  '08:00:00', '12:00:00', 'Cardiologia'),
    ('123456', '101', 'SEXTA',   '13:00:00', '17:00:00', NULL),
    ('234567', '102', 'TERCA',   '08:00:00', '12:00:00', NULL),
    ('234567', '102', 'QUINTA',  '08:00:00', '12:00:00', NULL),
    ('345678', '103', 'SEGUNDA', '13:00:00', '18:00:00', NULL),
    ('345678', '202', 'QUARTA',  '13:00:00', '18:00:00', 'Infiltrações'),
    ('456789', '103', 'TERCA',   '13:00:00', '17:00:00', NULL),
    ('456789', '202', 'SEXTA',   '08:00:00', '12:00:00', 'Pequenas cirurgias de pele'),
    ('567890', '101', 'QUINTA',  '13:00:00', '18:00:00', NULL),
    ('567890', '102', 'SEXTA',   '08:00:00', '12:00:00', NULL)
) AS v(crm, sala, dia, inicio, fim, obs)
JOIN medicos m ON m.crm = v.crm
JOIN salas s ON s.numero = v.sala;

INSERT INTO disponibilidades_medicas (tipo, medico_id, sala_id, hora_inicial, hora_final, observacoes, data_excecao, disponivel, motivo,
                                      uuid, ativo, criado_por, atualizado_por, data_criacao, data_modificacao)
SELECT 'EXCECAO', m.id, s.id, CAST(v.inicio AS TIME), CAST(v.fim AS TIME), NULL, CAST(v.data AS DATE), v.disponivel, v.motivo,
       CAST(gen_random_uuid() AS VARCHAR(36)), TRUE, 'seed-mock', 'seed-mock', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (VALUES
    ('123456', NULL,  '2026-12-07', '08:00:00', '12:00:00', FALSE, 'Congresso de cardiologia'),
    ('123456', NULL,  '2026-12-25', '13:00:00', '17:00:00', FALSE, 'Feriado de Natal'),
    ('234567', '102', '2026-12-05', '08:00:00', '12:00:00', TRUE,  'Mutirão de vacinação (sábado extra)')
) AS v(crm, sala, data, inicio, fim, disponivel, motivo)
JOIN medicos m ON m.crm = v.crm
LEFT JOIN salas s ON s.numero = v.sala;
