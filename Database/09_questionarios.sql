-- Questionários e respostas (RF-24..RF-28) — persistência real, no mesmo estilo do schema que o Java já usa
-- (tabelas eventos / atividades / inscricoes / registros_frequencia / usuarios).
-- Rode UMA vez no SQL Editor do Supabase. É seguro rodar de novo (IF NOT EXISTS).
--
-- Os nomes têm prefixo "aval_" de propósito: o 01_schema.sql antigo já tem tabelas chamadas
-- questionarios/perguntas/respostas com outro formato, e assim não há colisão.

create table if not exists aval_questionarios (
    id           uuid primary key,
    atividade_id uuid not null references atividades(id) on delete cascade,
    titulo       varchar not null
);

create table if not exists aval_perguntas (
    id              uuid primary key,
    questionario_id uuid not null references aval_questionarios(id) on delete cascade,
    ordem           integer not null,
    enunciado       varchar not null,
    tipo            varchar not null,      -- TEXTO_LIVRE | ESCOLHA_UNICA | ESCALA_NUMERICA
    opcoes          text[]  not null default '{}'
);

-- Um "envelope" por participante x questionário (RN-14: no máximo uma resposta).
create table if not exists aval_respostas_questionario (
    id              uuid primary key,
    questionario_id uuid not null references aval_questionarios(id) on delete cascade,
    participante_id uuid not null references usuarios(id),
    criado_em       timestamp not null default now(),
    unique (questionario_id, participante_id)
);

create table if not exists aval_respostas (
    id                      uuid primary key,
    resposta_questionario_id uuid not null references aval_respostas_questionario(id) on delete cascade,
    pergunta_id             uuid not null references aval_perguntas(id) on delete cascade,
    valor                   varchar not null
);

create index if not exists idx_aval_questionarios_atividade on aval_questionarios(atividade_id);
create index if not exists idx_aval_perguntas_questionario  on aval_perguntas(questionario_id);
create index if not exists idx_aval_respostas_envelope      on aval_respostas(resposta_questionario_id);
