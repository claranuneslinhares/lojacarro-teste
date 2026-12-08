# LojaCarro

Projeto acadêmico individual para gerenciamento de veículos, autenticação de usuários e agendamento de test drives.

**Autora:** Maria.

O sistema disponibiliza um catálogo público com fotografias reais e funções protegidas para clientes e equipe da loja. O backend utiliza Java e Spring Boot; o frontend utiliza Angular.

A auditoria de alterações de veículos e agendamentos é enviada pelo RabbitMQ para um serviço de logs separado.

Este README considera aplicados os arquivos de empacotamento `Inicializador.java`, `gerar-entrega.ps1` e o `pom.xml` revisado.

A publicação na EC2 e a revisão do frontend atual ainda precisam ser concluídas. As pendências estão registradas ao final.

## 1. Tecnologias utilizadas

| Componente | Tecnologia |
|---|---|
| Backend | Java 17 e Spring Boot 3.5.7 |
| Persistência | Spring Data JPA e Hibernate |
| Banco principal | MySQL — banco `maria` |
| Banco de auditoria | MySQL — banco `maria_logs` |
| Autenticação | Spring Security e JWT HS256 |
| Senhas | BCrypt |
| Mensageria | Spring AMQP e RabbitMQ |
| Frontend | Angular e TypeScript |
| Testes backend | JUnit 5, Mockito, Spring Boot Test e MockMvc |
| Banco dos testes | H2 |
| Cobertura disponível | JaCoCo no módulo TestDrive |
| Testes de navegador | Selenium IDE e Selenium WebDriver |
| Versionamento | Git e GitHub |
| Publicação prevista | AWS EC2 fornecida pelo professor |

MySQL e RabbitMQ são instalados localmente, sem Docker.

## 2. Requisitos para executar

Para compilar e executar o backend:

- JDK 17 ou uma versão compatível com o projeto;
- MySQL em execução;
- RabbitMQ em execução;
- acesso aos bancos `maria` e `maria_logs`;
- portas 8080, 8081 e 8083 disponíveis.

Os testes desta revisão foram executados com Java 17.

Para o frontend:

- Node.js compatível com a versão do Angular declarada no `package.json`;
- npm;
- dependências instaladas pelo arquivo `package-lock.json`.

Conferir as ferramentas no PowerShell:

```powershell
java -version
```

Na raiz do backend:

```powershell
.\mvnw.cmd -version
```

Para o frontend:

```powershell
node --version
npm --version
```

O Maven Wrapper acompanha o backend. Não é necessário instalar Maven separadamente.

As primeiras compilações e a instalação das dependências do frontend precisam de internet.

## 3. Organização dos projetos

| Projeto | Responsabilidade | Porta |
|---|---|---:|
| LojaCarro, na raiz de `lojacarro-teste` | Catálogo, CRUD e fotografias | 8080 |
| `gerencia-usuario` | Cadastro, login e usuários | 8081 |
| `lojacarro-teste/TestDrive` | Disponibilidade e agendamentos | 8083 |
| `lojacarro-teste/Log` | Consumo de mensagens e persistência da auditoria | Sem HTTP |
| Frontend Angular | Interface do usuário | 4200 em desenvolvimento |

O backend está organizado em camadas:

- **Controllers:** recebem as requisições HTTP;
- **Services:** aplicam as regras de negócio;
- **Repositories:** acessam o banco;
- **Entities:** representam os dados persistidos;
- **DTOs:** representam dados de entrada, saída e mensagens;
- **Configurações:** definem segurança, CORS, mensageria e outras integrações.

As regras de agendamento ficam em `TestDriveService`.

O controle de acesso está nos arquivos `SecurityConfig` e nas verificações de titularidade dos serviços e controllers.

## 4. Arquitetura

```mermaid
flowchart TB
    Navegador["Navegador"] --> Angular["Frontend Angular"]
    Angular --> Carros["LojaCarro :8080"]
    Angular --> Usuarios["GerenciaUsuarios :8081"]
    Angular --> Agenda["TestDrive :8083"]

    Carros --> Principal[("MySQL: maria")]
    Usuarios --> Principal
    Agenda --> Principal

    Carros --> Rabbit["RabbitMQ: maria.auditoria"]
    Agenda --> Rabbit
    Rabbit --> Auditoria["Microserviço Log"]
    Auditoria --> Historico[("MySQL: maria_logs")]
```

### Empacotamento da entrega

A entrega reúne os serviços em um arquivo:

```text
lojacarro.jar
```

O iniciador:

1. Extrai os três JARs auxiliares para uma pasta temporária.
2. Inicia o Log.
3. Inicia o GerenciaUsuarios.
4. Inicia o TestDrive.
5. Inicia o LojaCarro.

Portanto, existe **um arquivo e um comando de execução, com quatro processos Java**.

O serviço Log permanece separado, e a comunicação de auditoria continua pelo RabbitMQ.

O JAR não inclui:

- frontend;
- MySQL;
- RabbitMQ;
- fotografias já existentes no computador de desenvolvimento.

O artefato gerado nesta revisão possui aproximadamente 225 MB. A máquina precisa ter memória disponível para os quatro processos Java.

O empacotamento não configura automaticamente proxy, CORS de produção ou regras de rede da EC2.

## 5. Perfis e autenticação

| Perfil | Permissões principais |
|---|---|
| Visitante | Consultar catálogo, detalhes e fotos dos veículos disponíveis |
| CLIENTE | Criar conta, entrar, consultar disponibilidade, reservar e consultar/cancelar os próprios agendamentos futuros |
| VENDEDOR | Consultar a gestão de veículos, cadastrar e editar veículos |
| GERENTE | Administrar veículos, usuários e agendamentos |

O perfil `GERENTE` corresponde ao administrador solicitado no documento do projeto.

O cadastro público cria exclusivamente usuários `CLIENTE`. Informar um campo `papel` no cadastro público não concede privilégios administrativos.

### Funcionamento do JWT

O login retorna um token com:

- ID do usuário no campo `sub`;
- perfil no campo `papel`;
- emissor `gerencia-usuarios`;
- assinatura HS256;
- expiração emitida de uma hora.

As APIs validam assinatura, emissor, expiração e identificador do usuário.

Os três serviços HTTP precisam utilizar a mesma chave configurada em:

```properties
app.jwt.secret
```

Para acessar um endpoint protegido:

```http
Authorization: Bearer TOKEN_OBTIDO_NO_LOGIN
```

O backend identifica o usuário pelo token. O cliente não escolhe outro usuário para a reserva enviando um `usuarioId` no corpo.

As senhas são armazenadas com BCrypt em `senha_hash`. Esse campo não é devolvido nas respostas de usuário.

## 6. Configuração dos bancos

| Banco | Tabelas |
|---|---|
| `maria` | `usuario`, `carro`, `test_drive` |
| `maria_logs` | `logs` |

O banco principal foi denominado `maria` seguindo a orientação posterior do professor de utilizar o nome do aluno.

A auditoria utiliza um banco separado, `maria_logs`.

Configuração didática da apresentação:

| Serviço | Host | Porta | Usuário | Senha |
|---|---|---:|---|---|
| MySQL | localhost | 3306 | aluno | 12345 |
| RabbitMQ | localhost | 5672 | aluno | 12345 |

A conta fornecida na EC2 precisa ter acesso aos dois bancos. Essa permissão ainda deve ser confirmada na infraestrutura fornecida.

### 6.1. Preparação no computador local

No DBeaver, conectar ao MySQL local com uma conta administradora e executar:

```sql
CREATE DATABASE IF NOT EXISTS maria
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE DATABASE IF NOT EXISTS maria_logs
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'aluno'@'localhost'
    IDENTIFIED BY '12345';

ALTER USER 'aluno'@'localhost'
    IDENTIFIED BY '12345';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON maria.* TO 'aluno'@'localhost';

GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
    ON maria_logs.* TO 'aluno'@'localhost';
```

Esses comandos de conta são apenas para preparar o computador local.

Na EC2, utilizar a conta entregue pelo professor. Não alterar sua senha ou as configurações do servidor.

Depois, testar uma conexão no DBeaver:

| Campo | Valor |
|---|---|
| Host | localhost |
| Porta | 3306 |
| Banco | maria |
| Usuário | aluno |
| Senha | 12345 |

### 6.2. Criação das tabelas

Os serviços utilizam:

```properties
spring.jpa.hibernate.ddl-auto=update
```

O Hibernate cria e atualiza as tabelas durante o desenvolvimento.

Não utilizar `create` ou `create-drop` no banco com os dados da apresentação.

O arquivo [docs/banco.sql](docs/banco.sql) contém o modelo físico de referência, derivado das entidades, para criação manual em bancos vazios.

Esse script:

- não apaga dados;
- não migra tabelas antigas;
- não corrige automaticamente diferenças em tabelas já existentes.

Se as tabelas já existem, preferir inspecionar o esquema gerado pela aplicação.

Não criar tabelas adicionais chamadas:

```text
usuarios
carros
cliente_agenda
carro_agenda
```

`ClienteAgenda` consulta a tabela `usuario`.

`CarroAgenda` consulta a tabela `carro`.

Não apagar tabelas antigas sem conferir seus dados e dependências.

## 7. Modelo entidade-relacionamento

```mermaid
erDiagram
    USUARIO ||--o{ TEST_DRIVE : agenda
    CARRO ||--o{ TEST_DRIVE : recebe

    USUARIO {
        BIGINT id PK
        VARCHAR nome
        VARCHAR papel
        VARCHAR email UK
        VARCHAR senha_hash
    }

    CARRO {
        BIGINT id PK
        VARCHAR marca
        VARCHAR modelo
        INT ano_fabricacao
        INT ano
        VARCHAR cor
        INT quilometragem
        VARCHAR combustivel
        VARCHAR transmissao
        DECIMAL preco
        VARCHAR descricao
        ENUM situacao
        VARCHAR arquivo_foto
    }

    TEST_DRIVE {
        BIGINT id PK
        BIGINT carro_id FK
        BIGINT usuario_id FK
        DATETIME data_hora
        DATETIME criado_em
        VARCHAR observacoes
        VARCHAR status
    }

    LOGS {
        BIGINT id PK
        BIGINT usuario_id
        VARCHAR nome
        DATETIME timestamp
        DATE data
        VARCHAR acao
        VARCHAR modulo
        VARCHAR operacao
        VARCHAR entidade
        BIGINT entidade_id
        VARCHAR descricao
        LONGTEXT dados
    }
```

As tabelas `usuario`, `carro` e `test_drive` pertencem ao banco `maria`.

A tabela `logs` pertence ao banco `maria_logs`.

Não existe chave estrangeira entre a auditoria e o banco principal. O log guarda os identificadores e os dados históricos recebidos pela mensagem.

### Relacionamentos

- Um usuário pode possuir vários agendamentos.
- Um veículo pode possuir vários agendamentos.
- Cada agendamento referencia um usuário e um veículo.
- Os logs registram identificadores históricos sem depender de uma relação física com o banco principal.

O campo físico `carro.ano` corresponde a `anoModelo` no Java.

`test_drive.data_hora` representa o início do test drive. O término é calculado somando 30 minutos.

O índice `idx_testdrive_horario` auxilia as consultas por veículo, situação e horário.

A prevenção de sobreposição utiliza transação e bloqueio pessimista do veículo, seguidos de nova consulta de conflitos.

Não existe uma restrição simples `UNIQUE(carro_id, data_hora)`, pois:

- uma reserva cancelada deve permitir uma nova reserva;
- horários diferentes também podem se sobrepor, como 14:00 e 14:15.

### 7.1. Gerar o DER no DBeaver

1. Iniciar os serviços para o Hibernate criar as tabelas, ou executar `docs/banco.sql` em bancos vazios.
2. Atualizar a conexão no DBeaver.
3. Abrir o banco `maria` e a pasta de tabelas.
4. Selecionar `usuario`, `carro` e `test_drive`.
5. Abrir a visualização de diagrama, ou a aba de diagrama do esquema.
6. Conferir as duas relações de `test_drive`.
7. Organizar as tabelas e exportar a imagem.
8. Documentar `maria_logs.logs` separadamente ou adicioná-la a um diagrama personalizado, identificando o banco separado.

Para consultar a estrutura real:

```sql
SHOW CREATE TABLE maria.usuario;
SHOW CREATE TABLE maria.carro;
SHOW CREATE TABLE maria.test_drive;
SHOW CREATE TABLE maria_logs.logs;
```

## 8. Arquivos de configuração

Cada serviço mantém seu próprio arquivo:

```text
lojacarro-teste/src/main/resources/application.properties

gerencia-usuario/src/main/resources/application.properties

lojacarro-teste/TestDrive/src/main/resources/application.properties

lojacarro-teste/Log/src/main/resources/application.properties
```

Isso é esperado: cada serviço possui seu próprio contexto Spring.

O Log aponta para `maria_logs`.

Os outros três serviços apontam para `maria`.

Propriedades importantes:

| Propriedade | Finalidade |
|---|---|
| `spring.datasource.*` | Conexão com o banco |
| `spring.rabbitmq.*` | Conexão com o RabbitMQ |
| `app.jwt.secret` | Chave compartilhada do JWT |
| `app.cors.allowed-origins` | Origens autorizadas do frontend |
| `app.auditoria.fila` | Nome da fila |
| `app.fotos.diretorio` | Diretório das fotografias |
| `agenda.abertura` | Abertura da agenda |
| `agenda.fechamento` | Fechamento da agenda |

A fila é:

```text
maria.auditoria
```

Ela é durável e utiliza o virtual host padrão:

```text
/
```

As aplicações declaram a fila. A conta RabbitMQ precisa de permissões de configuração, leitura e escrita nesse virtual host.

O painel de gerenciamento é opcional para a aplicação, mas útil na demonstração.

### 8.1. Variáveis de ambiente

Nesta configuração didática não há variáveis de ambiente obrigatórias. Os valores estão nos arquivos de propriedades, conforme a opção adotada para a apresentação.

O documento original pede variáveis de ambiente para informações confidenciais. Esse ponto de RNF01 permanece pendente.

Não publicar senhas pessoais, tokens ou a chave JWT real de um ambiente de produção.

### 8.2. CORS e endereços

As origens locais atualmente autorizadas são:

```text
http://localhost:4200
http://127.0.0.1:4200
```

Após definir o endereço do frontend publicado:

1. Incluir sua origem exata em `app.cors.allowed-origins`.
2. Fazer isso nos três serviços HTTP.
3. Gerar novamente a entrega.

CORS controla chamadas feitas pelo navegador. Ele não substitui JWT, proxy ou liberação de rede.

Uma origem pode estar autorizada e a API ainda estar inacessível por uma porta bloqueada.

`localhost` no navegador de outro computador aponta para esse computador, não para a EC2.

## 9. Executar o backend

### 9.1. Gerar a entrega no Windows

Manter `TestDrive` e `Log` dentro de `lojacarro-teste`.

O GerenciaUsuarios pode continuar em outra pasta.

Na raiz de `lojacarro-teste`, onde estão `pom.xml`, `mvnw.cmd` e `gerar-entrega.ps1`, executar:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\gerar-entrega.ps1
```

Quando solicitado o parâmetro `Usuarios`, informar o caminho da pasta do GerenciaUsuarios que contém seu `pom.xml`.

No IntelliJ, o caminho pode ser copiado pelo menu `Copy Path/Reference` da pasta principal.

O script:

1. Executa `clean verify` nos quatro projetos.
2. Copia os três JARs auxiliares para `empacotamento/servicos`.
3. Gera o JAR principal.
4. Confere se os serviços foram incluídos.

Se as verificações passarem, a saída final informa:

```text
Entrega gerada: ...\lojacarro-teste\target\lojacarro.jar
```

### 9.2. Executar o JAR completo

1. Iniciar MySQL.
2. Iniciar RabbitMQ.
3. Parar execuções anteriores dos serviços no IntelliJ.
4. Na raiz do LojaCarro, executar:

```powershell
java -jar .\target\lojacarro.jar
```

Na EC2, na pasta que contém o artefato entregue:

```bash
java -jar lojacarro.jar
```

O professor não precisa executar o script PowerShell ou instalar Maven para rodar o JAR pronto.

Precisa de Java compatível, MySQL, RabbitMQ e acesso aos bancos.

Aguardar as mensagens de inicialização de:

- Log;
- GerenciaUsuarios;
- TestDrive;
- LojaCarro.

Observar também erros de conexão, autenticação e consumo do RabbitMQ.

Uma mensagem `Started` não comprova, sozinha, que o fluxo completo está funcionando.

`Ctrl+C` encerra a execução e solicita o encerramento dos processos filhos.

Não iniciar os serviços individualmente ao mesmo tempo que o JAR completo.

### 9.3. Executar separadamente durante o desenvolvimento

Esta é uma alternativa ao JAR completo.

Para o LojaCarro, executar pelo IntelliJ:

```text
br.org.edu.ifrn.LojaCarro.LojaCarroApplication
```

Isso inicia apenas a API de veículos.

Na raiz de `lojacarro-teste`, em outro terminal:

```powershell
.\mvnw.cmd -f .\TestDrive\pom.xml spring-boot:run
```

Em outro terminal:

```powershell
.\mvnw.cmd -f .\Log\pom.xml spring-boot:run
```

Na pasta do GerenciaUsuarios:

```powershell
.\mvnw.cmd spring-boot:run
```

Também é possível executar a classe `Application` de cada serviço pelo IntelliJ.

## 10. Executar e compilar o frontend

Na pasta que contém `package.json` e `package-lock.json`:

```powershell
npm ci
```

Depois:

```powershell
npm start
```

Abrir:

```text
http://localhost:4200
```

A execução local precisa encaminhar as chamadas para:

| API | Porta |
|---|---:|
| Veículos | 8080 |
| Usuários e autenticação | 8081 |
| Test drives | 8083 |

Conferir as constantes de API e o proxy de desenvolvimento da versão utilizada.

### Testes Angular

```powershell
npx ng test --watch=false
```

### Compilação de produção

```powershell
npx ng build --configuration production
```

Na configuração Angular anteriormente fornecida, a saída está em:

```text
dist/frontend-lojacarro/browser
```

Confirmar o caminho no resultado da compilação.

Para compactar o conteúdo compilado:

```powershell
Compress-Archive -Path .\dist\frontend-lojacarro\browser\* -DestinationPath .\maria-frontend.zip -Force
```

O frontend de produção precisa ser servido pela infraestrutura definida para a EC2.

O proxy utilizado por `ng serve` não é incluído no ZIP de produção.

O servidor de arquivos precisa tratar as rotas do Angular, devolvendo `index.html` para as rotas da aplicação quando apropriado.

A versão atual do frontend ainda não foi recebida nesta revisão. Seus endereços, testes e empacotamento precisam de confirmação antes da entrega final.

## 11. Endpoints REST

Utilizar a URL base do serviço correspondente.

O Log não possui API HTTP nesta versão.

### 11.1. GerenciaUsuarios

Base local:

```text
http://localhost:8081
```

| Método | Caminho | Acesso | Resultado principal |
|---|---|---|---|
| POST | `/auth/cadastro` | Público | Cria CLIENTE; 201 |
| POST | `/auth/login` | Público | Retorna JWT e usuário; 200 |
| GET | `/usuario/listar` | GERENTE | Lista usuários |
| GET | `/usuario/{id}` | Próprio usuário ou GERENTE | Consulta usuário |
| DELETE | `/usuario/{id}` | GERENTE | Exclusão, se permitida pela integridade; 204 |

Consultar os dados privados de outro usuário sem autorização retorna 404.

### 11.2. LojaCarro

Base local:

```text
http://localhost:8080
```

| Método | Caminho | Acesso | Resultado principal |
|---|---|---|---|
| GET | `/carro/listarCarros` | Público | Catálogo disponível |
| GET | `/carro/{id}` | Público | Detalhes de veículo disponível com foto |
| GET | `/carro/{id}/foto` | Público | Arquivo da fotografia |
| GET | `/carro/gestao` | GERENTE / VENDEDOR | Lista de gestão |
| POST | `/carro/salvar` | GERENTE / VENDEDOR | Cadastro multipart; 201 |
| PUT | `/carro/{id}` | GERENTE / VENDEDOR | Atualização multipart |
| DELETE | `/carro/{id}` | GERENTE | Exclusão lógica; 204 |

Filtros opcionais do catálogo:

```text
marca
modelo
ano
precoMin
precoMax
```

### 11.3. TestDrive

Base local:

```text
http://localhost:8083
```

| Método | Caminho | Acesso | Resultado principal |
|---|---|---|---|
| GET | `/testdrive/disponiveis?carroId=ID&data=AAAA-MM-DD` | CLIENTE | Horários livres |
| POST | `/testdrive` | CLIENTE | Reserva; 201 |
| GET | `/testdrive/meus` | CLIENTE | Reservas do titular do token |
| GET | `/testdrive/gestao` | GERENTE | Gestão dos agendamentos |
| PATCH | `/testdrive/{id}/cancelar` | Titular CLIENTE ou GERENTE | Cancela reserva ativa e futura |
| PATCH | `/testdrive/{id}/realizar` | GERENTE | Marca como realizada após o término |

Filtros opcionais de gestão:

```text
data
carroId
```

As reservas duram 30 minutos, entre 08:00 e 18:00.

O relógio da agenda utiliza:

```text
America/Sao_Paulo
```

O último início padrão é 17:30.

A disponibilidade apresenta intervalos de 30 minutos. O backend também rejeita sobreposições parciais, como reservas às 14:00 e às 14:15 para o mesmo veículo.

## 12. Preparar contas de demonstração

As contas abaixo são sugestões fictícias para criar durante a preparação.

Elas não são criadas automaticamente e não representam credenciais reais de produção.

| Perfil após preparação | E-mail | Senha fictícia |
|---|---|---|
| GERENTE | gerente.apresentacao@exemplo.com | DemoGerente123! |
| CLIENTE A | cliente.a@exemplo.com | DemoCliente123! |
| CLIENTE B | cliente.b@exemplo.com | DemoCliente123! |

### 12.1. Cadastro

No Postman:

```text
POST http://localhost:8081/auth/cadastro
```

Selecionar:

```text
Body → raw → JSON
```

Enviar:

```json
{
  "nome": "Gerente Apresentação",
  "email": "gerente.apresentacao@exemplo.com",
  "senha": "DemoGerente123!"
}
```

Repetir para os dois clientes, alterando nome, e-mail e senha conforme a tabela.

Todos os usuários são criados inicialmente como CLIENTE.

### 12.2. Preparar o primeiro gerente

Com acesso autorizado ao banco, executar no DBeaver:

```sql
UPDATE maria.usuario
SET papel = 'GERENTE'
WHERE email = 'gerente.apresentacao@exemplo.com';
```

Conferir:

```sql
SELECT id, nome, email, papel
FROM maria.usuario
WHERE email IN (
    'gerente.apresentacao@exemplo.com',
    'cliente.a@exemplo.com',
    'cliente.b@exemplo.com'
);
```

Depois da alteração, fazer login novamente.

O perfil de um token já emitido não é alterado automaticamente quando o banco muda.

Um VENDEDOR de demonstração pode ser preparado da mesma forma, alterando somente a conta autorizada para `VENDEDOR`.

### 12.3. Login

No Postman:

```text
POST http://localhost:8081/auth/login
```

Selecionar `Body → raw → JSON`:

```json
{
  "email": "gerente.apresentacao@exemplo.com",
  "senha": "DemoGerente123!"
}
```

Copiar o campo:

```text
accessToken
```

Nas requisições protegidas:

```text
Authorization → Bearer Token
```

Colar apenas o token no campo correspondente.

Repetir o login com cada cliente quando for testar seu perfil.

## 13. Testar veículos e fotografias

Com token de GERENTE:

```text
POST http://localhost:8080/carro/salvar
```

Selecionar:

```text
Body → form-data
```

Criar:

| Chave | Tipo | Conteúdo |
|---|---|---|
| dados | Text | JSON abaixo |
| foto | File | Fotografia real JPG/JPEG, PNG ou WebP de até 5 MB |

Conteúdo de `dados`:

```json
{
  "marca": "Toyota",
  "modelo": "Corolla Demonstração",
  "anoFabricacao": 2023,
  "anoModelo": 2024,
  "cor": "Prata",
  "quilometragem": 25000,
  "combustivel": "Flex",
  "transmissao": "Automática",
  "preco": 125000.00,
  "descricao": "Veículo cadastrado para demonstração do projeto.",
  "situacao": "DISPONIVEL"
}
```

Não definir manualmente `Content-Type: application/json` nessa requisição.

Deixar o Postman gerar o cabeçalho multipart com o boundary.

Anotar o ID retornado.

### Conferir o cadastro

```text
GET http://localhost:8080/carro/listarCarros
```

```text
GET http://localhost:8080/carro/ID
```

```text
GET http://localhost:8080/carro/ID/foto
```

Substituir `ID` pelo identificador real.

Conferir também:

- arquivo criado na pasta `IMG`;
- referência gravada em `carro.arquivo_foto`;
- fotografia aparecendo no frontend.

No DBeaver:

```sql
SELECT id, marca, modelo, preco, situacao, arquivo_foto
FROM maria.carro
ORDER BY id DESC;
```

A imagem é validada pelo conteúdo no backend, recebe nome gerado e é armazenada em disco.

O banco guarda a referência ao arquivo, não os bytes da imagem.

### Persistência das fotografias

A pasta `IMG` é relativa ao diretório de onde o backend é iniciado.

Na EC2:

- executar a partir de uma pasta estável;
- garantir permissão de gravação;
- preservar `IMG` entre entregas;
- copiar as fotos existentes caso os registros do banco também sejam transferidos.

O JAR não transporta automaticamente as fotografias do computador de desenvolvimento.

### Atualização e exclusão lógica

Para editar:

```text
PUT /carro/ID
```

Utilizar form-data com o JSON completo em `dados`.

Uma nova `foto` é opcional quando o veículo já possui fotografia.

Para desativar, como GERENTE:

```text
DELETE /carro/ID
```

O registro permanece no banco com situação `INATIVO` e deixa de aparecer no catálogo público.

## 14. Testar agendamentos e permissões

### Reserva válida

1. Entrar como CLIENTE A.
2. Consultar `/testdrive/disponiveis`.
3. Informar um veículo disponível e uma data futura.
4. Copiar um horário devolvido pela API.
5. Enviar `POST /testdrive` como JSON.

Exemplo:

```json
{
  "carroId": 1,
  "dataHora": "2027-01-15T09:00:00",
  "observacoes": "Demonstração de test drive"
}
```

O ID e a data são ilustrativos. Utilizar um veículo existente, uma data futura e um horário realmente livre.

Anotar o ID da reserva retornada.

### Cenários para demonstrar

| Cenário | Resultado esperado |
|---|---|
| CLIENTE B tenta reservar o mesmo carro no mesmo horário | 409 Conflict |
| CLIENTE B tenta reservar 15 minutos após o início da reserva de A | 409 Conflict |
| Reserva com data `2000-01-01T09:00:00` | 400 Bad Request |
| Reserva fora do expediente | 400 Bad Request |
| CLIENTE B tenta cancelar a reserva de A | 404 |
| CLIENTE A cancela sua reserva ativa e futura | Situação CANCELADO |
| Consultar disponibilidade após cancelar | Horário volta a ficar livre |
| CLIENTE B reserva o horário liberado | Reserva permitida |
| CLIENTE acessa `/testdrive/gestao` | 403 Forbidden |
| Requisição sem token para `/testdrive/meus` | 401 Unauthorized |
| GERENTE consulta `/testdrive/gestao` | Lista de gestão |
| GERENTE tenta concluir reserva ainda futura | Operação recusada |

Cancelamento:

```text
PATCH http://localhost:8083/testdrive/ID/cancelar
```

Não precisa de corpo.

Para marcar como realizado:

```text
PATCH http://localhost:8083/testdrive/ID/realizar
```

Utilizar token de GERENTE e uma reserva ativa cujo término já ocorreu.

### Conferir no banco

```sql
SELECT t.id,
       u.nome AS cliente,
       c.modelo,
       t.data_hora,
       DATE_ADD(t.data_hora, INTERVAL 30 MINUTE) AS termino,
       t.status,
       t.criado_em
FROM maria.test_drive t
JOIN maria.usuario u ON u.id = t.usuario_id
JOIN maria.carro c ON c.id = t.carro_id
ORDER BY t.id DESC;
```

Esses resultados são critérios para a demonstração. Não representam um registro de que o roteiro manual já foi executado na EC2.

## 15. Verificar os logs

### 15.1. Operações auditadas atualmente

| Módulo | Operações |
|---|---|
| CARRO | CADASTRO, ATUALIZACAO, EXCLUSAO_LOGICA |
| TESTDRIVE | CADASTRO, CANCELAMENTO, REALIZADO |

O fluxo é:

```text
Operação confirmada
→ publicação de JSON
→ fila maria.auditoria
→ RabbitMQLogReceiver
→ LogService
→ maria_logs.logs
```

No TestDrive, a publicação é solicitada após o commit da transação.

Falhas de publicação são registradas no console. A operação de negócio já salva não é automaticamente desfeita.

Nesta versão, não existe outbox ou garantia de recuperação automática de publicações perdidas.

Portanto, sucesso no cadastro não comprova sozinho que a auditoria foi salva.

### 15.2. Conferir antes e depois de uma operação

Com as aplicações ligadas, consultar:

```sql
SELECT COALESCE(MAX(id), 0) AS ultimo_id
FROM maria_logs.logs;
```

Anotar o número retornado.

Depois:

1. Cadastrar ou editar um veículo pelo Postman ou frontend.
2. Anotar o ID do veículo.
3. Identificar o usuário do token utilizado.
4. Aguardar brevemente o processamento assíncrono.
5. Consultar os registros novos.

Substituir `ULTIMO_ID_ANOTADO` pelo número obtido:

```sql
SELECT id,
       `timestamp`,
       usuario_id,
       nome,
       modulo,
       operacao,
       entidade,
       entidade_id,
       descricao,
       dados
FROM maria_logs.logs
WHERE id > ULTIMO_ID_ANOTADO
ORDER BY id;
```

Conferir:

- `modulo = CARRO`;
- operação executada;
- `entidade_id` igual ao ID do veículo;
- `usuario_id` igual ao titular do token;
- detalhes em `descricao` e `dados`.

Criar ou cancelar um agendamento e repetir a verificação:

- `modulo = TESTDRIVE`;
- `entidade_id` igual ao ID do agendamento;
- operação correspondente.

### 15.3. Consultar os registros recentes

```sql
SELECT id,
       `timestamp`,
       usuario_id,
       nome,
       modulo,
       operacao,
       entidade_id,
       descricao,
       dados
FROM maria_logs.logs
ORDER BY id DESC
LIMIT 30;
```

### 15.4. Exibir o nome atual do usuário

```sql
SELECT l.id,
       l.`timestamp`,
       l.usuario_id,
       l.nome AS nome_registrado,
       u.nome AS nome_atual_usuario,
       l.modulo,
       l.operacao,
       l.entidade_id,
       l.descricao
FROM maria_logs.logs l
LEFT JOIN maria.usuario u ON u.id = l.usuario_id
ORDER BY l.id DESC
LIMIT 30;
```

O campo `nome` pode conter `Usuário ID N`, pois o consumidor utiliza esse texto quando a mensagem não traz o nome.

O identificador do usuário continua registrado.

O nome obtido pelo JOIN é o nome atual do cadastro, não necessariamente o nome histórico da operação.

### 15.5. Consultar o histórico de um veículo

Substituir `ID_DO_CARRO` pelo identificador real:

```sql
SELECT id,
       `timestamp`,
       operacao,
       usuario_id,
       descricao,
       dados
FROM maria_logs.logs
WHERE modulo = 'CARRO'
  AND entidade_id = ID_DO_CARRO
ORDER BY id;
```

### 15.6. Conferir no RabbitMQ

Se o plugin de gerenciamento estiver habilitado:

```text
http://localhost:15672
```

Entrar com a conta RabbitMQ autorizada.

No servidor compartilhado, não alterar a configuração para habilitar o painel sem orientação do responsável.

Em `Queues`:

1. Procurar `maria.auditoria`.
2. Conferir o virtual host `/`.
3. Verificar o consumidor conectado.
4. Observar as taxas de publicação e entrega.

| Campo | Significado |
|---|---|
| Ready | Mensagens aguardando entrega |
| Unacked | Mensagens entregues, mas ainda sem confirmação |

Uma fila com zero mensagens pode estar funcionando normalmente: o consumidor pode ter processado tudo rapidamente.

A confirmação final é encontrar o novo registro no MySQL.

Não utilizar o botão de consumir mensagens manualmente durante a demonstração, pois ele pode retirar mensagens que deveriam ser processadas pelo Log.

Se a auditoria não aparecer, conferir:

- console das aplicações;
- credenciais RabbitMQ;
- virtual host;
- permissões;
- nome da fila;
- conexão do Log com `maria_logs`.

A agenda utiliza São Paulo. A conversão de alguns horários da auditoria depende do fuso do processo Log; considerar a configuração da máquina ao comparar horários.

## 16. Testes automatizados

### 16.1. Executar testes do backend

Na raiz de `lojacarro-teste`, executar separadamente:

```powershell
.\mvnw.cmd clean verify
```

```powershell
.\mvnw.cmd -f .\TestDrive\pom.xml clean verify
```

```powershell
.\mvnw.cmd -f .\Log\pom.xml clean verify
```

Na raiz do GerenciaUsuarios:

```powershell
.\mvnw.cmd clean verify
```

O `gerar-entrega.ps1` também executa essas verificações durante a geração da entrega.

### 16.2. Resultado da cópia revisada

Execução realizada com Java 17 em Linux:

| Projeto | Testes | Falhas | Erros | Ignorados |
|---|---:|---:|---:|---:|
| LojaCarro | 6 | 0 | 0 | 0 |
| GerenciaUsuarios | 5 | 0 | 0 | 0 |
| TestDrive | 18 | 0 | 0 | 0 |
| Log | 2 | 0 | 0 | 0 |
| Total | 31 | 0 | 0 | 0 |

O script PowerShell ainda precisa ser executado no Windows da entrega. As operações Maven correspondentes foram executadas nesta revisão em Linux.

### 16.3. Testes unitários

Os oito testes de `TestDriveServiceTest` utilizam JUnit 5 e Mockito.

Verificam:

- rejeição de data passada;
- expediente;
- veículo vendido;
- conflito após bloqueio do veículo;
- reserva válida;
- titularidade;
- cancelamento de reserva passada;
- sobreposição parcial de 15 minutos.

### 16.4. Testes de integração

Os oito testes de `TestDriveApplicationTests` utilizam:

- Spring Boot Test;
- MockMvc;
- persistência em H2.

Verificam:

- exigência de token;
- proteção da gestão;
- sobreposição;
- reservas adjacentes;
- cancelamento e liberação do horário;
- privacidade;
- cancelamento pelo gerente;
- disputa simultânea pelo mesmo horário.

A publicação RabbitMQ é simulada nesses testes.

Outros testes verificam:

- CORS;
- privacidade dos usuários;
- carregamento de contexto;
- conversão e persistência de mensagem de log;
- funcionamento do iniciador.

O teste de log chama o receptor diretamente com JSON e persiste em H2. Não testa uma entrega real do broker RabbitMQ.

Os quatro testes do iniciador utilizam processos Java auxiliares e não substituem os testes funcionais.

### 16.5. Relatórios e cobertura

Os relatórios de execução ficam em:

```text
target/surefire-reports
```

Cada projeto possui sua própria pasta `target`.

Relatório de cobertura disponível:

```text
TestDrive/target/site/jacoco/index.html
```

Na última execução dessa cópia:

| Métrica do TestDrive | Resultado |
|---|---:|
| Linhas cobertas | 232 de 279 — 83,2% |
| Ramificações cobertas | 36 de 56 — 64,3% |

Esses números pertencem ao módulo TestDrive. Não representam cobertura global do sistema.

Os outros módulos ainda não possuem relatório JaCoCo configurado nesta revisão.

### 16.6. Angular e Selenium

Executar:

```powershell
npx ng test --watch=false
```

O documento exige pelo menos cinco testes Angular. Esses testes não estão incluídos nos 31 do backend.

Registrar o resultado da versão efetivamente entregue.

No Selenium IDE:

1. Abrir o projeto de testes salvo.
2. Iniciar as aplicações.
3. Executar login do cliente A.
4. Verificar rejeição de data passada.
5. Criar uma reserva válida.
6. Verificar indisponibilidade para o cliente B.
7. Cancelar como cliente A.
8. Verificar a liberação e reservar como B.
9. Entrar como gerente e consultar a gestão.

Cada cenário precisa verificar o resultado, não apenas executar cliques e pausas.

Se a versão entregue contiver o script WebDriver:

```text
e2e/lojacarro.test.mjs
```

Executar:

```powershell
node .\e2e\lojacarro.test.mjs
```

Conferir as credenciais, os seletores e os pré-requisitos definidos no script.

A execução Selenium não foi repetida nesta revisão e não está declarada como aprovada.

## 17. Publicação na AWS EC2

Antes da apresentação, confirmar:

- Java compatível;
- memória para os processos;
- bancos `maria` e `maria_logs`;
- acesso da conta fornecida aos dois bancos;
- RabbitMQ local com as permissões necessárias;
- forma de disponibilizar as três APIs ao frontend;
- diretório persistente e gravável para `IMG`;
- hospedagem dos arquivos compilados do Angular;
- tratamento das rotas do Angular;
- origem real do frontend autorizada no CORS.

As APIs precisam ser acessíveis por portas permitidas ou por um proxy já disponibilizado pela infraestrutura.

Entregar:

```text
lojacarro.jar
maria-frontend.zip
```

Executar o backend:

```bash
java -jar lojacarro.jar
```

Depois, acessar a aplicação pela URL publicada em outro computador e repetir:

1. Cadastro e login.
2. Operação autenticada.
3. Cadastro de veículo com fotografia.
4. Visualização da fotografia.
5. Reserva válida.
6. Rejeição de conflito.
7. Cancelamento e liberação.
8. Consulta administrativa.
9. Verificação dos logs no MySQL.

Reiniciar o backend e conferir que dados e fotografias continuam disponíveis.

`BUILD SUCCESS` não comprova rede, MySQL, RabbitMQ, disco ou navegação na EC2.

Não modificar a configuração do servidor compartilhado por conta própria.

### Endereços da entrega

| Informação | Situação |
|---|---|
| Repositório GitHub | Inserir o endereço real do repositório |
| Frontend publicado | Pendente: endereço não informado |
| APIs publicadas | Pendente: endereços/proxy não informados |
| Demonstração completa na EC2 | Pendente de execução |

## 18. Problemas frequentes

| Sintoma | Conferir |
|---|---|
| Access denied para aluno | Conta, senha, host e permissões |
| Unknown database | Existência do banco e permissão de criação |
| Porta em uso | Execuções antigas no IntelliJ ou outro JAR |
| 401 | Login, Bearer Token, validade e chave compartilhada |
| 403 | Perfil e regras do endpoint; no navegador, conferir também CORS |
| 415 ao salvar veículo | Form-data com `dados` Text e `foto` File |
| 409 ao reservar | Veículo indisponível ou horário conflitante |
| Foto ausente após mudar de máquina | Diretório de execução e preservação de `IMG` |
| Cadastro salvo sem log | Publicação RabbitMQ e consumidor |
| Front abre e APIs falham na nuvem | Endereços, proxy, CORS, portas e localhost |
| Serviço ausente no iniciador | Gerar pelo `gerar-entrega.ps1` |

## 19. Atendimento e pendências dos requisitos

Os fontes revisados implementam:

- gerenciamento de veículos;
- exclusão lógica;
- upload e recuperação de fotografias;
- catálogo público;
- autenticação JWT;
- senhas BCrypt;
- autorização por perfil;
- agendamentos com verificação de conflitos;
- cancelamento;
- gestão de agendamentos;
- auditoria das alterações de veículos e agendamentos.

A interface atual e a execução integrada na EC2 ainda precisam ser verificadas.

Pendências identificadas frente ao documento:

### RF07 — Auditoria de todas as operações

Os publicadores atuais não cobrem todas as operações.

Ainda faltam, entre outras:

- login;
- cadastro e gestão de usuários;
- consultas;
- tentativas de acesso negadas.

Também não existe recuperação garantida de eventos cuja publicação falhou.

### RNF01 — Informações confidenciais

Os segredos continuam em arquivos de propriedades.

O requisito de variáveis de ambiente não está atendido nesta configuração didática.

### RNF04 — Publicação

A publicação e a demonstração externa ainda não foram executadas nesta revisão.

### Frontend

É necessário revisar a versão atual, confirmar pelo menos cinco testes Angular e guardar as evidências.

### Cobertura

Existe relatório do TestDrive. Seu percentual não deve ser apresentado como cobertura global.

### Documentação final

Preencher os endereços reais do GitHub e da publicação e guardar as evidências dos roteiros executados.

O projeto deve ser defendido com base no comportamento e nas evidências da versão efetivamente entregue.

Este README não declara concluídas as etapas pendentes.

## 20. Referências técnicas

- Spring Boot: https://docs.spring.io/spring-boot/3.5/maven-plugin/packaging.html
- Angular: https://angular.dev/tools/cli/deployment
- RabbitMQ: https://www.rabbitmq.com/docs/queues
- DBeaver: https://dbeaver.com/docs/dbeaver/ER-Diagrams/