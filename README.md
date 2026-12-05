# Padrão de Commits

Este projeto utiliza o padrão **Conventional Commits**
Todos os commits precisam seguir este formato:

```
Escopo: descrição curta
```

---

## Estrutura

```
Exemplos
feat: cria sistema de login
fix: corrige erro de validação
docs: adiciona instruções do projeto
```

---

## Tipos De Commit's

| Tipo     | Uso                                   |
| -------- | ------------------------------------- |
| feat     | Nova funcionalidade                   |
| fix      | Correção de bug                       |
| refactor | Refatoração sem alterar comportamento |
| perf     | Melhoria de performance               |
| style    | Formatação / UI / indentação          |
| docs     | Documentação                          |
| test     | Testes                                |
| chore    | Configuração / dependências           |
| ci       | Integração contínua                   |
| build    | Build ou ferramentas                  |
| hotfix   | Correção urgente em produção          |

---

## Escopos Comuns

| Escopo      | Quando usar          |
| ----------- | -------------------- |
| auth        | Autenticação         |
| api         | Backend / endpoints  |
| db          | Banco de dados       |
| ui          | Interface            |
| infra       | Infraestrutura       |
| docs        | Documentação         |
| config      | Configurações        |
| integration | Integrações externas |

---

## Exemplos CORRETOS

```
feat: adiciona dashboard inicial
fix: corrige retorno 500 no cadastro
refactor: melhora modelagem das tabelas
docs: adiciona diagrama de arquitetura
```

---

## Fluxo de Branch

```
main → produção
homologation → integração
development → desenvolvimento
```

---

## Backup do banco de dados

O backend gera dumps SQL (`DROP` + `CREATE` + `INSERT`) e envia para a bucket
S3 de backup (`taotenshin-backup-<account_id>`, existente na conta e referenciada
pelo Terraform como `data.aws_s3_bucket.backup_geral`). Todo o
conteúdo do arquivo é explícito: tipo do backup, banco, data/hora, lista de
tabelas e contagem de registros por tabela.

### Endpoints (permissão `GERENCIAR_BACKUP`, exclusiva do Admin)

| Método | Rota | O que faz |
|---|---|---|
| GET | `/api/backup` | Mostra a configuração vigente (cron, retenção, bucket, tabelas) |
| POST | `/api/backup/completo` | Backup **completo** de `BACKUP_TABELAS_COMPLETAS` (sob demanda) |
| POST | `/api/backup/agendamentos` | Backup das tabelas de `BACKUP_TABELAS_AGENDAMENTO` (núcleo + contexto) |
| POST | `/api/backup/agendamentos/limpeza` | Remove agendamentos anteriores à retenção (em cascata) |
| POST | `/api/backup/rotina` | Roda na hora o que o cron faz: backup e, se der certo, limpeza |

Só uma execução por vez: uma segunda chamada durante um backup responde `409`.

### Variáveis de ambiente

| Variável | Default | Descrição |
|---|---|---|
| `BACKUP_ENABLED` | `true` | Liga/desliga o cron (endpoints continuam disponíveis) |
| `BACKUP_CRON` | `0 0 3 * * *` | Cron do Spring (6 campos) do backup recorrente de agendamentos |
| `BACKUP_RETENTION_MONTHS` | `3` | Meses de agendamentos mantidos; os anteriores são removidos **após** o backup |
| `BACKUP_TABELAS_COMPLETAS` | 21 tabelas | Tabelas do backup completo (ordem = ordem de restauração) |
| `BACKUP_TABELAS_AGENDAMENTO` | 11 tabelas | Tabelas do backup de agendamentos (agendamento + vínculos + contexto) |
| `BACKUP_S3_BUCKET` | — | Bucket de destino (obrigatória para executar) |
| `BACKUP_S3_PREFIX` | `backups` | Pasta dentro da bucket (`<prefixo>/<tipo>/backup-<tipo>-<data>.sql`) |
| `AWS_REGION` | `us-east-1` | Região do S3 |
| `AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY` | — | IAM limitado a `s3:PutObject`; sem eles, usa o instance profile da EC2 |

Em produção essas variáveis vêm das **Repository Variables/Secrets do GitHub**
→ workflow `terraform.yml` → Terraform → `docker run -e` (ver
`Infraestrutura/README.md`).

### Permissão

- Novos bancos: os seeds `Banco-de-dados/inserts.sql` e `script_completo.sql`
  já criam `GERENCIAR_BACKUP` (id 6) para o cargo Administrador.
- Bancos já existentes: execute
  `Banco-de-dados/atualizacao_permissao_backup.sql` uma única vez.

### Restaurar um dump

```bash
mysql -h <host> -u <usuario> -p <banco> < backup-agendamentos-20261205-030000.sql
```
