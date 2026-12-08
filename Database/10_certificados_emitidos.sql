-- Certificados emitidos (RF-33). Rode UMA vez no SQL Editor do Supabase (seguro rodar de novo).
--
-- Nome "certificados_emitidos" de propósito: o 01_schema.sql antigo já tem uma tabela "certificados"
-- com outro formato. Aqui a linha é um "retrato" do momento da emissão (RN-17): nome, título e
-- horários ficam copiados, então não há FK para atividades/eventos — apagar ou editar a atividade
-- depois não pode mudar nem apagar um certificado já emitido.

create table if not exists certificados_emitidos (
    id                uuid primary key,
    codigo            varchar not null unique,          -- código de verificação impresso no PDF
    participante_id   uuid not null,
    atividade_id      uuid not null,
    evento_id         uuid not null,
    nome_participante varchar not null,
    titulo_atividade  varchar not null,
    tipo_atividade    varchar not null,                 -- PALESTRA | OFICINA | ... (enum Atividade.TipoAtividade)
    cidade_evento     varchar not null,
    data_hora_inicio  timestamp not null,
    data_hora_fim     timestamp not null,
    nome_organizador  varchar,
    cidade_emissao    varchar not null,
    emitido_em        timestamp not null,
    unique (participante_id, atividade_id)              -- um certificado por participante x atividade
);
