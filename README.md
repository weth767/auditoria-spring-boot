# Biblioteca de auditoria

Para instalar e testar em um microsserviço, consulte o [guia de integração](GUIA-INTEGRACAO-AUDITORIA.md).

Para criar o repositório e publicar versões no GitHub Packages, consulte o [guia de publicação](GUIA-PUBLICACAO-GITHUB.md).

Biblioteca para serviços Spring Boot 3.4 e Java 17. Eventos de negócio são gravados por JDBC; alterações em entidades e campos selecionados são versionadas pelo Hibernate Envers. São históricos distintos: configurar `auditoria.tabela` muda somente a tabela dos eventos. O Envers usa uma tabela por entidade auditada e uma tabela de revisões.

## Instalação

Execute `.\mvnw.cmd clean install` no Windows (ou `./mvnw clean install` em Linux/macOS) e adicione ao serviço:

```xml
<dependency>
    <groupId>io.github.weth767</groupId>
    <artifactId>auditoria-spring-boot</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

## Tabela de eventos

Configure em `application.yml`:

```yaml
auditoria:
  tabela: public.meus_eventos
  banco: postgresql # ou mysql
  criar-tabela: true
```

Os padrões são `evento_auditoria`, `postgresql` e criação automática habilitada. Selecione `mysql` para serviços que usam MySQL. Na inicialização, a biblioteca executa `CREATE TABLE IF NOT EXISTS` no banco da aplicação, usando os tipos adequados ao banco selecionado. São aceitos nomes minúsculos com letras, números e `_`, opcionalmente precedidos de schema (ou database, no MySQL). O schema deve existir, e o usuário do banco deve ter permissão de criação. Caso a criação falhe, a inicialização falha.

Com a criação automática habilitada, a biblioteca exige um `JdbcTemplate` e informa um erro na inicialização se ele não estiver disponível. Configure o `DataSource` e o driver JDBC no serviço. Se a criação falhar, a mensagem indica os pontos a verificar e preserva a causa original do banco.

Falhas de criação da tabela e de gravação de eventos são registradas no nível `ERROR`, com o nome da tabela e a exceção original do banco para diagnóstico. A biblioteca não inclui intencionalmente os dados do evento na mensagem, mas detalhes fornecidos pelo driver do banco podem conter dados; trate os logs conforme as políticas do serviço. A exceção continua sendo propagada e a transação pode ser revertida.

Uma tabela existente não é alterada nem validada: ela deve ter as colunas e tipos esperados. Para controlar o esquema por migration, use `criar-tabela: false` e crie a tabela previamente; há um [exemplo para PostgreSQL](src/main/resources/auditoria/evento-auditoria.sql). A configuração precisa corresponder ao banco efetivamente utilizado. No MySQL, configure a conexão e o servidor para usar UTC ao gravar e consultar instantes. A criação automática trata apenas a tabela de eventos, não as tabelas do Envers.

Injete `Auditoria` e registre o evento dentro da transação do serviço:

```java
@Transactional
public void aprovar(UUID solicitacaoId, UUID atorId) {
    // ... alteração de negócio ...
    auditoria.registrar(new EventoAuditoria(
        UUID.randomUUID(), Instant.now(), "APROVAR", "Solicitações",
        "SOLICITACAO", solicitacaoId.toString(), "compras", atorId.toString(),
        null, Map.of("status", "PENDENTE"), Map.of("status", "APROVADA"),
        Map.of()));
}
```

Para um evento simples, UUID e instante são gerados automaticamente:

```java
auditoria.registrar("APROVAR", "Solicitações", "SOLICITACAO", solicitacaoId.toString());
```

Também é possível passar o UUID e/ou o instante: `registrar(id, instante, acao, funcionalidade, alvoTipo, alvoId)`, `registrar(id, acao, funcionalidade, alvoTipo, alvoId)` ou `registrar(instante, acao, funcionalidade, alvoTipo, alvoId)`. Ao criar `EventoAuditoria`, valores `null` para ID ou instante também são substituídos automaticamente. Para incluir serviço, ator, correlação, estados ou contexto, use o construtor completo ou a sobrecarga que recebe esses campos. A ação é obrigatória; os demais dados de contexto podem ser `null`.

O método exige transação ativa; falhas de gravação causam erro e a reversão da transação reverte o evento. Para ações que falham, como login malsucedido, escolha explicitamente no serviço uma transação separada quando o evento precisar sobreviver ao rollback. Mapas são armazenados como JSON em colunas de texto. Não inclua senhas, tokens, códigos de verificação, links de acesso ou outros dados não autorizados.

## Usuário e IP opcionais

O serviço pode disponibilizar um único bean `ProvedorContextoAuditoria`; ele é consultado ao registrar o evento ou criar a revisão Envers. O serviço deve retornar o identificador extraído de um JWT já validado e o IP de origem confiável, quando disponíveis. Sem bean, ou quando o bean retorna `null`, os campos ficam nulos. Exemplo esquemático, adaptável à autenticação do serviço:

```java
@Bean
ProvedorContextoAuditoria provedorContextoAuditoria() {
    return () -> new ContextoAuditoria(
        usuarioDaOperacaoAtual(), // null se não houver usuário autenticado
        ipDaRequisicaoAtual()     // null se não houver requisição
    );
}
```

O provedor deve buscar os dados da execução atual a cada chamada e lidar com execução fora de requisições HTTP. Não armazene o token. Configure a origem do IP de modo compatível com proxies confiáveis; cabeçalhos encaminhados por clientes não são confiáveis por si só. Em tarefas assíncronas, o contexto precisa ser propagado pelo serviço quando necessário. Falhas no provedor são propagadas e podem reverter a transação.

Para eventos manuais, `atorId` e `ip` fornecidos no construtor completo de `EventoAuditoria` têm prioridade individual sobre o provedor. Por exemplo, com `atorId` explícito e `ip` nulo, o IP é preenchido pelo provedor. A coluna `ip` já consta da criação automática de tabelas novas; para uma tabela anterior, aplique uma migration como [este exemplo](src/main/resources/auditoria/adicionar-ip-eventos.sql), adaptando o nome configurado.

## Alterações em entidades

A biblioteca já inclui e ativa o Hibernate Envers. Para auditar apenas campos específicos, use `@Audited` em cada campo, e configure o nome da tabela de histórico por entidade quando necessário:

```java
@Entity
@AuditTable(value = "historico_produto", schema = "public")
public class Produto {
    @Id private UUID id;
    @Audited private String nome;
    private String dadoNaoAuditado;
}
```

Para auditar todos os campos da entidade, use `@Audited` na classe. Se precisar excluir algum campo, use `@NotAudited`:

```java
@Entity
@Audited
@AuditTable(value = "historico_produto", schema = "public")
public class Produto {
    @Id private UUID id;
    private String nome;
    private BigDecimal preco;
    @NotAudited private String dadoNaoAuditado;
}
```

As anotações são de `org.hibernate.envers`. Uma mudança apenas em campos não auditados não gera uma revisão. A criação, atualização e exclusão feitas pelo Hibernate geram revisões; o histórico contém os valores dos campos auditados da entidade, não apenas os campos alterados. Revise todos os campos antes de auditar uma entidade inteira.

Inclua nas migrations do serviço as tabelas de revisão e de auditoria, com colunas compatíveis com as entidades e a versão do Envers. A biblioteca registra a entidade `RevisaoAuditoria`, que usa a tabela `revisao_auditoria` com `id`, `instante`, `usuario_id` e `ip`. Há exemplos para um serviço sem histórico anterior em [PostgreSQL](src/main/resources/auditoria/revisao-postgresql.sql) e [MySQL](src/main/resources/auditoria/revisao-mysql.sql); as tabelas de histórico das entidades também precisam ser criadas por migration e referenciar essa revisão.

**Serviços que já usam Envers:** a biblioteca passa a usar uma revisão personalizada. Se já existir histórico (por exemplo, `revinfo`) ou outra entidade `@RevisionEntity`, não basta criar uma nova tabela vazia: é necessário planejar a migração das revisões, das chaves estrangeiras e do gerador de IDs, ou manter a revisão própria e integrar o provedor nela. É possível desabilitar a inclusão automática com `auditoria.revisao-contexto: false` quando a varredura de entidades do serviço não incluir o pacote da biblioteca; nesse caso a revisão própria precisa consumir o provedor. Não aplique os exemplos cegamente a históricos existentes.

O Envers grava as revisões na transação da alteração e captura apenas alterações feitas pelo Hibernate, não SQL direto ou operações JPQL em lote. A biblioteca não implementa consulta, autorização, exportação, retenção ou centralização dos históricos.
