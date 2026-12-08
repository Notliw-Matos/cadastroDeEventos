# Como executar a Plataforma de Gestão de Eventos (POO II)

Este guia mostra como subir o projeto, com foco na **configuração do banco (Supabase/PostgreSQL)**.
Os caminhos são relativos à pasta `POO/` do projeto.

---

## 1. Visão geral

O sistema tem duas formas de funcionar:

| Modo | Quando ocorre | Dados |
|---|---|---|
| **Memória** | Nenhuma variável de banco definida | Somem ao reiniciar a API. Já vem com um organizador de demonstração. |
| **Banco (Supabase)** | As 3 variáveis `DB_URL`, `DB_USER` e `DB_PASSWORD` estão definidas | Persistem no Postgres. |

A API Java (`app.ServidorApi`) escolhe o modo na inicialização. Ao subir, ela imprime
`Modo: EM MEMORIA` ou `Modo: BANCO`. **Confira essa linha no terminal sempre que for testar com o banco.**

Fluxo completo:

```
Supabase (SQL Editor)  →  variáveis de ambiente  →  seed (opcional)  →  API Java  →  site/index.html
```

---

## 2. Pré-requisitos

- **JDK 11 ou superior** (`java -version` e `javac -version` devem funcionar).
- Conta no **Supabase** com um projeto criado.
- Nenhum Maven, Gradle, npm ou PostgreSQL local é necessário.
- O driver JDBC já está em `lib/postgresql-42.7.13.jar`.

---

## 3. Configurar o banco (Supabase)

### 3.1 Pegar a string de conexão

1. Abra o painel do projeto no Supabase.
2. Vá em **Project Settings → Database → Connection string**.
3. Escolha a aba **Session pooler**. Ela usa a porta `5432`.
4. Anote o **host** e o **usuário**. O usuário tem este formato: `postgres.<ID-DO-PROJETO>`.
5. A **senha** é a senha do banco, definida quando o projeto foi criado. Se não lembrar, use
   **Reset database password** na mesma tela.

### 3.2 Montar as três variáveis

| Variável | Valor | Exemplo |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://HOST:5432/postgres` | `jdbc:postgresql://aws-0-sa-east-1.pooler.supabase.com:5432/postgres` |
| `DB_USER` | usuário do pooler | `postgres.jrqlzhxbpfodteflnypu` |
| `DB_PASSWORD` | senha do banco | *(não escreva aqui nem no código)* |

Atenção:

- A `DB_URL` começa com `jdbc:postgresql://`, não com `postgresql://` nem `https://`.
- Não coloque a senha dentro da URL. Ela vai só na `DB_PASSWORD`.
- Caracteres especiais na senha (como `@`, `#`, `%`) funcionam sem codificação, porque a senha é
  passada separada da URL.
- **Nunca** salve essas variáveis em arquivos versionados no Git. Use a própria sessão do terminal
  ou a configuração da IDE.

### 3.3 Definir as variáveis

Defina-as **no mesmo terminal** em que vai rodar a API. Elas não ficam salvas entre sessões.

**Windows (cmd):**
```bat
set DB_URL=jdbc:postgresql://HOST:5432/postgres
set DB_USER=postgres.SEU-ID
set DB_PASSWORD=SUA-SENHA
```

**Windows (PowerShell):**
```powershell
$env:DB_URL = "jdbc:postgresql://HOST:5432/postgres"
$env:DB_USER = "postgres.SEU-ID"
$env:DB_PASSWORD = "SUA-SENHA"
```

**Linux / macOS / Git Bash:**
```bash
export DB_URL="jdbc:postgresql://HOST:5432/postgres"
export DB_USER="postgres.SEU-ID"
export DB_PASSWORD="SUA-SENHA"
```

**Eclipse:** *Run Configurations → aba Environment → New*, uma entrada para cada variável.

Para conferir se as variáveis estão definidas no terminal:
```bash
echo $DB_URL        # Linux/macOS
echo %DB_URL%       # Windows cmd
```

---

## 4. Criar o schema no Supabase

Rode os scripts de `Database/` no **SQL Editor** do Supabase, **nesta ordem**. Cole o conteúdo do
arquivo, clique em **Run** e só avance se der sucesso.

| Ordem | Arquivo | Função |
|---|---|---|
| 0 | `00_reset.sql` | **Opcional.** Apaga tudo. Use só se quiser recomeçar do zero. |
| 1 | `01_schema.sql` | Cria enums, tabelas e RLS. |
| 2 | `02_seed_usuarios.sql` | Usuários de demonstração (ver seção 6). |
| 3 | `03_seed_evento_locais.sql` | Um evento publicado e 10 locais. |
| 4 | `04_seed_atividades.sql` | 100 atividades. |
| 5 | `05_seed_inscricoes_frequencia.sql` | Inscrições e frequências de exemplo. |
| 6 | `06_policies_leitura_publica.sql` | Leitura pública de atividades e locais. |
| 7 | `07_indices_performance.sql` | Índices nas chaves estrangeiras. |
| 8 | `08_regras_negocio.sql` | Triggers e checks das regras RN. |
| 9 | `09_questionarios.sql` | Tabelas de questionários. |
| 10 | `10_certificados_emitidos.sql` | Tabela de certificados emitidos. |

### 4.1 Migração (só para banco que já existia)

Se o seu banco foi criado **antes** do `01_schema.sql` atual, rode também
`Database/migracao_s4.sql`. Ele adiciona colunas com `ADD COLUMN IF NOT EXISTS`, então é seguro rodar
de novo.

> ⚠️ O início do arquivo faz `DELETE FROM eventos WHERE titulo = 'Evento de Teste'`. Confira antes
> se não há nenhum evento que você queira manter.

### 4.2 Ajustes que tivemos de fazer no banco (lições do projeto)

Um banco criado a partir da mistura desses scripts pode não bater com o código Java. Estes foram os
ajustes necessários no nosso caso. **Rode só o que o seu banco precisar** (confira antes com as
consultas da seção 8):

```sql
-- Eventos antigos sem organizador quebravam a listagem (erro "Organizador não pode ser nulo").
alter table eventos alter column organizador_id set not null;   -- rode após corrigir linhas nulas

-- Atividades: o Java grava "local" (sempre nulo hoje) e "capacidade_maxima" (nulo quando não há limite).
alter table atividades alter column local drop not null;
alter table atividades alter column capacidade_maxima drop not null;

-- Inscrições: a constraint do banco precisa aceitar os valores que o Java grava.
alter table inscricoes drop constraint inscricoes_status_check;
alter table inscricoes add constraint inscricoes_status_check
  check (status in ('CONFIRMADA', 'CANCELADA', 'LISTA_ESPERA'));
```

Para corrigir eventos sem organizador antes de travar a coluna:

```sql
update eventos
   set organizador_id = (select id from usuarios where perfil = 'ORGANIZADOR' limit 1)
 where organizador_id is null;
```

---

## 5. Carregar dados de demonstração (seed, opcional)

O seed pelo Java cria **500 participantes** e atividades de exemplo. Ele precisa das três variáveis
definidas (seção 3.3). Rode **uma vez**.

```bat
scripts\seed.bat          (Windows)
```
```bash
./scripts/seed.sh         (Linux/macOS/Git Bash)
```

Os scripts compilam o código e executam `app.SeedDemo`. Se o seed já tiver rodado, ele reaproveita
os usuários existentes.

Se você já rodou os SQLs da seção 4, pode pular o seed Java, porque o `02` e o `04` já criam dados.

---

## 6. Rodar a API

Com as variáveis definidas no mesmo terminal:

```bat
scripts\api.bat           (Windows)
```
```bash
./scripts/api.sh          (Linux/macOS/Git Bash)
```

Saída esperada:
```
Modo: BANCO (DB_URL configurada) - dados persistem de verdade.
API rodando em http://127.0.0.1:8080
```

A API fica em `http://127.0.0.1:8080`. **Use `127.0.0.1`, não `localhost`**, porque o site está
configurado com esse endereço.

Para mudar a porta, defina `API_PORT` antes de rodar (ex.: `set API_PORT=8081`). Nesse caso, altere
também `API_BASE` em `site/index.html`.

---

## 7. Abrir o site

Dê dois cliques em `site/index.html`. O site abre no navegador e consome a API em `127.0.0.1:8080`.
Deixe o terminal da API aberto enquanto usa o site.

---

## 8. Usuários de teste

| Origem | E-mail | Senha | Perfil |
|---|---|---|---|
| Modo memória | `organizador@demo.com` | `Senha123` | ORGANIZADOR |
| Seed Java (`SeedDemo`) | `organizador.seed@evento.com` | `Demo1234` | ORGANIZADOR |
| Seed Java | `participante1@seed-demo.com` … `participante500@seed-demo.com` | `Demo1234` | PARTICIPANTE |
| `02_seed_usuarios.sql` | e-mails `...@exemplo-admin.com` e `...@exemplo-organizador.com` | `Demo@123` | ADMINISTRADOR / ORGANIZADOR |

Os usuários criados pelo SQL usam `Demo@123`, e os do seed Java usam `Demo1234`. Não confunda.

Para dar perfil de administrador a uma conta sua:

```sql
update usuarios set perfil = 'ADMINISTRADOR' where email = 'seu-email@exemplo.com';
```

---

## 9. Consultas úteis de diagnóstico

Rode no SQL Editor para conferir o estado do banco.

```sql
-- Colunas e nulabilidade de uma tabela
select column_name, is_nullable, data_type
from information_schema.columns
where table_name = 'atividades'
order by ordinal_position;

-- Eventos sem organizador
select id, titulo, estado from eventos where organizador_id is null;

-- Constraint de status das inscrições
select pg_get_constraintdef(oid) from pg_constraint where conname = 'inscricoes_status_check';

-- Valores de status que já existem
select distinct status from inscricoes;
```

---

## 10. Testes (opcional)

```bat
scripts\testar.bat        (Windows)
```
```bash
./scripts/testar.sh       (Linux/macOS/Git Bash)
```

- **Sem `DB_PASSWORD`:** roda só os testes unitários.
- **Com `DB_PASSWORD`:** roda também os testes de integração contra o banco.

---

## 11. Solução de problemas

| Mensagem | Causa provável | O que fazer |
|---|---|---|
| `Defina a variável de ambiente DB_URL` | Variável não definida no terminal que roda a API | Refaça a seção 3.3 no mesmo terminal |
| `Modo: EM MEMORIA` quando você queria o banco | Alguma das 3 variáveis está vazia | Confira as três com `echo` |
| `Não consegui falar com a API em ...` | API não está rodando, ou a porta é outra | Rode `scripts\api.bat` e confira `127.0.0.1:8080` |
| `Erro interno: Organizador não pode ser nulo` | Evento com `organizador_id` nulo | Seção 4.2 (update e `set not null`) |
| `null value in column "local"` | Coluna `local` de `atividades` é NOT NULL | `alter table atividades alter column local drop not null;` |
| `null value in column "capacidade_maxima"` | Atividade sem vagas com coluna NOT NULL | `alter table atividades alter column capacidade_maxima drop not null;` |
| `violates check constraint "inscricoes_status_check"` | Constraint não aceita `CONFIRMADA` | Seção 4.2 (recriar a constraint) |
| `relation "..." does not exist` | Script SQL da seção 4 não foi rodado | Rode o script que cria a tabela, na ordem |
| `password authentication failed` | Senha errada ou usuário sem o ID do projeto | Confira `DB_USER` (`postgres.ID`) e redefina a senha se preciso |
| `Address already in use` | Outra API já usa a porta 8080 | Feche a outra ou use `API_PORT` |

---

## 12. Boas práticas

- Não cole a senha do banco em código, README, scripts `.bat`/`.sh` ou no Git.
- `.gitignore` já ignora `.env` e `*.env`. Se usar um arquivo local com as variáveis, mantenha-o fora do Git.
- Se a senha vazar, redefina em **Project Settings → Database**.
- Depois de mudar o schema no Supabase, atualize este documento e os scripts em `Database/`, para que
  o banco novo e o código continuem iguais.
