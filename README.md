# AgendaFácil

## Como rodar

### 1. Banco de dados

Crie um banco vazio chamado `agendaFacil` no PostgreSQL:

```sql
CREATE DATABASE "agendaFacil";
```

### 2. Backend

Ajuste o usuário e a senha do seu PostgreSQL em `src/main/resources/application.properties`, depois rode na raiz do projeto:

```bash
./mvnw spring-boot:run
```

A API sobe em `http://localhost:8080`.

### 3. Frontend

```bash
cd frontend
npm install
npm run dev
```

Acesse `http://localhost:5173`.

## Administrador inicial

Na inicialização, `AdminInitializer` implementa `CommandLineRunner` e cria uma
conta ADMIN somente quando ainda não existe nenhum administrador no banco.

- Email padrão: `admin@agendafacil.com`
- Senha padrão: `Admin@123`

A senha é armazenada com BCrypt. Reiniciar a aplicação não duplica a conta nem
redefine a senha de um administrador existente. Para definir outras credenciais
antes da primeira inicialização, use `ADMIN_EMAIL` e `ADMIN_PASSWORD`:

```powershell
$env:ADMIN_EMAIL = 'gestao@empresa.com'
$env:ADMIN_PASSWORD = 'SuaSenhaEscolhida'
.\mvnw.cmd spring-boot:run
```

Se o email configurado já pertencer a uma conta sem perfil ADMIN, a inicialização
informa o conflito para que outro `ADMIN_EMAIL` seja configurado; a conta existente
não é promovida automaticamente.

Depois de entrar como ADMIN, `/dashboard` abre o painel administrativo com as
contagens de contas e os acessos à gestão. A aba **Usuários** lista todas as contas
com busca por nome/email e filtro de perfil. `GET /usuarios` e
`GET /usuarios/resumo` são exclusivos de ADMIN e retornam DTOs sem senhas.

Os horários de expediente, intervalo e disponibilidade da tela de prestador são
exibidos em `HH:mm`. O formulário grava horários com precisão de minutos.


## Documentação da API (Swagger)

Com o backend rodando, acesse `http://localhost:8080/swagger-ui.html`. Para testar
rotas protegidas, faça `POST /auth/login`, copie o `token` e clique em **Authorize**.

## Módulos de Inteligência Artificial

Três módulos da proposta de IA estão implementados, com rotas em `/ia` (veja no Swagger):

| Módulo | Onde aparece | Rotas |
| --- | --- | --- |
| Recomendação de serviços | Início do cliente ("Recomendados para você" e "Hora de agendar de novo?") e página do negócio ("Parecidos em outros negócios") | `GET /ia/recomendacoes`, `GET /ia/prestadores/{id}/similares` |
| Análise das avaliações | Ao avaliar (comentário ofensivo é recusado e o sentimento é salvo) e no resumo das opiniões na página do negócio | `POST`/`PUT /avaliacoes`, `GET /ia/prestadores/{id}/resumo-avaliacoes` |
| Sugestão no cadastro de serviços | Botão **Sugerir com IA** no formulário de serviço: categorias, descrição, duração e preço de serviços parecidos | `POST /ia/servicos/sugestao` |

A recomendação é calculada pelo próprio sistema (histórico, notas e procura) e funciona
sem configuração. Os outros dois módulos usam um modelo de linguagem via LangChain4j, com
os prompts em `src/main/resources/prompts`. Para ativá-los, defina a chave antes de subir o backend:

```bash
OPENAI_API_KEY=sk-... ./mvnw spring-boot:run          # OpenAI (padrão: gpt-4o-mini)
OPENAI_API_KEY=ollama IA_BASE_URL=http://localhost:11434/v1 IA_MODELO=llama3 ./mvnw spring-boot:run   # Ollama local
```

Sem chave, o restante do sistema funciona normalmente: avaliações são publicadas sem
moderação e o cadastro de serviço mostra só a referência de duração e preço.

## Dados de demonstração

Na primeira inicialização, `DataSeeder` popula o banco com categorias, prestadores,
horários, serviços, clientes, agendamentos e avaliações. Ele roda uma única vez e
pode ser desligado com `SEED_ENABLED=false`. Todas as contas usam a senha `Senha@123`:

- Clientes: `cliente1@seed.agendafacil.com` até `cliente80@seed.agendafacil.com`
- Prestadores: `prestador1@seed.agendafacil.com` até `prestador22@seed.agendafacil.com`

## Contas de usuário

- `GET /usuarios/me` e `PUT /usuarios/me`: qualquer usuário consulta e edita o próprio
  nome, telefone e senha (a troca de senha exige a senha atual). A tela é **Meus dados**.
- `DELETE /usuarios/{id}`: exclusivo de ADMIN. Não é possível excluir a própria conta,
  nem contas com negócio cadastrado ou com agendamentos (o histórico é preservado).
