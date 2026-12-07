# Guia de integração da biblioteca de auditoria

Este guia apresenta um primeiro teste em um microsserviço Java 17 com Spring Boot 3.4, Spring Data JPA e Hibernate. A biblioteca oferece duas formas complementares de auditoria:

- **Eventos manuais:** ações escolhidas pelo serviço, como aprovar uma solicitação ou registrar um login.
- **Histórico de entidades:** criação, alteração e exclusão de campos selecionados, usando Hibernate Envers.

Faça o primeiro teste em um banco isolado. A biblioteca foi testada com H2 em modos de compatibilidade PostgreSQL e MySQL; ainda é necessário validar as migrations e a integração no banco real do microsserviço.

## Já instalei e adicionei a dependência. O que faço agora?

No microsserviço consumidor:

1. Configure `auditoria.banco` e `auditoria.tabela` no `application.yml`, conforme a seção 3.
2. Para testar um evento manual, injete `Auditoria` e chame `registrar` em um método transacional, conforme a seção 4. Inicie o serviço e confirme o registro na tabela de eventos.
3. Se quiser identificar usuário e IP, implemente o provedor opcional da seção 5.
4. Para auditar entidades automaticamente, selecione os campos e crie as tabelas Envers das seções 6 e 7 antes de testar a alteração.
5. Siga a seção 8 para verificar os registros e o rollback no banco isolado.

A criação automática de `evento_auditoria` não cria as tabelas Envers. Antes de habilitar entidades auditadas em um serviço que já usa Envers, leia a orientação de migração na seção 7.

## 1. Instalar a biblioteca no Maven local

No terminal, entre no diretório desta biblioteca e execute:

```powershell
cd CAMINHO_DA_BIBLIOTECA
.\mvnw.cmd clean install
```

É necessário ter um JDK 17 disponível no terminal. O Maven Wrapper baixa o Maven 3.9.9 na primeira execução, caso ainda não esteja em cache. O comando executa os testes e instala o JAR e o POM no repositório Maven local do usuário. Se você alterar a biblioteca, execute o comando novamente para atualizar o `SNAPSHOT` local.

Em Linux ou macOS, execute:

```bash
chmod +x mvnw
./mvnw clean install
```

Em outras máquinas ou no CI, a biblioteca também precisa estar instalada ou publicada em um repositório Maven compartilhado.

## 2. Adicionar ao microsserviço

No `pom.xml` do microsserviço, adicione:

```xml
<dependency>
    <groupId>io.github.weth767</groupId>
    <artifactId>auditoria-spring-boot</artifactId>
    <version>0.0.1-SNAPSHOT</version>
</dependency>
```

Atualize as dependências do projeto na IDE ou execute o build do microsserviço. A biblioteca traz o Envers como dependência. Se o serviço já usa outra versão de Spring Boot ou Hibernate, valide a compatibilidade antes de adotá-la.

## 3. Configurar a tabela de eventos

No `application.yml` do microsserviço, por exemplo para PostgreSQL:

```yaml
auditoria:
  banco: postgresql
  tabela: evento_auditoria
  criar-tabela: true
```

Para MySQL, use `banco: mysql`. O nome também pode conter o schema ou database, como `public.evento_auditoria`, desde que já exista. Quando o schema padrão da conexão é o desejado, basta informar o nome da tabela.

Com `criar-tabela: true`, a biblioteca tenta criar **somente a tabela de eventos manuais** na inicialização, caso não exista. O usuário do banco precisa ter permissão de criação. A biblioteca não altera ou valida uma tabela já existente; se ela foi criada por uma versão anterior, pode precisar da coluna `ip`: consulte o [exemplo de alteração](src/main/resources/auditoria/adicionar-ip-eventos.sql).

Para criar a tabela por migration, use `criar-tabela: false`. Há um [exemplo PostgreSQL](src/main/resources/auditoria/evento-auditoria.sql); adapte nome e tipos para o banco escolhido. No MySQL, configure servidor e conexão para usar UTC ao lidar com instantes.

## 4. Registrar eventos manuais

Injete `Auditoria` em um serviço Spring e registre o evento **dentro de uma transação ativa**:

```java
import io.github.weth767.auditoria.Auditoria;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SolicitacaoServico {
    private final Auditoria auditoria;

    public SolicitacaoServico(Auditoria auditoria) {
        this.auditoria = auditoria;
    }

    @Transactional
    public void aprovar(String solicitacaoId) {
        // Altere a solicitação nesta mesma transação.
        auditoria.registrar(
            "APROVAR", "Solicitações", "SOLICITACAO", solicitacaoId
        );
    }
}
```

O UUID do evento e o instante são gerados automaticamente nessa sobrecarga. A ação é obrigatória; funcionalidade, tipo e ID do alvo podem ser `null`. Também é possível informar UUID e/ou instante ou construir um `EventoAuditoria` com ator, IP, estados e contexto; consulte o [README](README.md).

O evento usa a mesma transação da operação: se ela for revertida, o evento também será. Para ações que falham e precisam deixar registro, como login malsucedido, planeje no microsserviço uma transação separada e teste seu comportamento.

Se precisar registrar o estado anterior e o posterior explicitamente, use a sobrecarga completa:

```java
import java.util.Map;

// Dentro de um método @Transactional, após obter os estados reais:
auditoria.registrar(
    "ALTERAR_STATUS", "Solicitações", "SOLICITACAO", solicitacaoId,
    "compras-service", null, null, // serviço, ator e correlação
    Map.of("status", "PENDENTE"),
    Map.of("status", "APROVADA"),
    null // contexto adicional
);
```

Nesse exemplo, um provedor configurado poderá preencher o ator e o IP ausentes. Os valores de estado devem vir da operação real; `Map.of` não aceita valores nulos. Para informar um IP ou um ator explicitamente, use o construtor completo de `EventoAuditoria`, descrito no [README](README.md).

## 5. Informar usuário e IP opcionalmente

Se quiser que a biblioteca inclua o contexto da operação, forneça um bean `ProvedorContextoAuditoria`. Ele deve obter os valores **da execução atual**, sempre que for chamado:

```java
import io.github.weth767.auditoria.ContextoAuditoria;
import io.github.weth767.auditoria.ProvedorContextoAuditoria;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfiguracaoContextoAuditoria {
    @Bean
    ProvedorContextoAuditoria provedorContextoAuditoria() {
        return () -> new ContextoAuditoria(
            buscarIdDoUsuarioAutenticado(), // implementar no serviço
            buscarIpDaRequisicao()          // implementar no serviço
        );
    }

    // Os dois métodos acima são exemplos: use os componentes reais do microsserviço.
}
```

O exemplo é esquemático e exige implementar os métodos conforme a aplicação. O identificador deve vir do usuário já autenticado, após a validação do JWT; não grave o JWT. Retorne `null` para dados indisponíveis. Tarefas agendadas podem não ter usuário nem requisição; em execução assíncrona, o serviço precisa propagar o contexto quando necessário.

Se o serviço usa **Spring Security e Spring MVC**, o exemplo abaixo mostra uma implementação concreta. Ele pressupõe que o processo de autenticação já validou o JWT e colocou o usuário no `SecurityContext`:

```java
import io.github.weth767.auditoria.ContextoAuditoria;
import io.github.weth767.auditoria.ProvedorContextoAuditoria;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Configuration
public class ConfiguracaoContextoAuditoria {
    @Bean
    ProvedorContextoAuditoria provedorContextoAuditoria() {
        return () -> {
            Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
            String usuarioId = null;
            if (autenticacao != null && autenticacao.isAuthenticated()
                    && !(autenticacao instanceof AnonymousAuthenticationToken)) {
                usuarioId = autenticacao.getName();
            }

            RequestAttributes atributos = RequestContextHolder.getRequestAttributes();
            String ip = atributos instanceof ServletRequestAttributes servlet
                    ? servlet.getRequest().getRemoteAddr()
                    : null;

            return new ContextoAuditoria(usuarioId, ip);
        };
    }
}
```

Esse exemplo exige que o microsserviço já possua as dependências de Spring Security e Spring Web. `getName()` retorna o nome do principal configurado pelo serviço, que pode ser um login e não o UUID do usuário. Se quiser gravar o UUID, extraia-o do principal já autenticado conforme o formato usado no microsserviço. `getRemoteAddr()` pode retornar o IP do proxy; configure o tratamento de proxies confiáveis no serviço antes de utilizá-lo como IP do cliente.

Nos eventos manuais, `atorId` e `ip` informados explicitamente têm prioridade individual sobre o provedor. Nas revisões Envers, a biblioteca consulta o provedor ao criar a revisão. Se não houver bean, os campos ficam vazios. Em ambientes com proxy, configure a obtenção do IP para confiar apenas em cabeçalhos de infraestrutura confiável.

## 6. Selecionar entidades e campos

Para auditar somente os campos selecionados, coloque `@Audited` nos campos:

```java
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.hibernate.envers.Audited;
import org.hibernate.envers.AuditTable;

@Entity
@AuditTable(value = "produto_aud")
public class Produto {
    @Id
    private String id;

    @Audited
    private String nome;

    private String observacaoInterna;
}
```

Para auditar todos os campos elegíveis da entidade, coloque `@Audited` na classe. Use `@NotAudited` nos campos que deseja excluir:

```java
@Entity
@Audited
@AuditTable(value = "produto_aud")
public class Produto {
    @Id private String id;
    private String nome;
    @NotAudited private String observacaoInterna;
}
```

As anotações de auditoria são do pacote `org.hibernate.envers`. O `schema` em `@AuditTable` é opcional. Sem `@AuditTable`, o Envers deriva o nome da tabela de histórico conforme sua configuração; confirme o nome físico gerado pela estratégia de nomes do serviço. Uma alteração somente em campos não auditados não gera revisão. O histórico mantém os valores dos campos auditados, e não apenas uma lista dos campos alterados.

Não inclua senhas, tokens, códigos de verificação, links de acesso ou dados cuja gravação não tenha sido aprovada.

## 7. Criar tabelas do Envers

As tabelas do Envers **não são criadas pela propriedade `auditoria.criar-tabela`**. Em um serviço novo, sem histórico Envers, prepare uma migration com:

1. A tabela `revisao_auditoria`, usando como referência os exemplos para [PostgreSQL](src/main/resources/auditoria/revisao-postgresql.sql) ou [MySQL](src/main/resources/auditoria/revisao-mysql.sql).
2. Uma tabela de histórico para cada entidade auditada, com as colunas, tipos e nomes gerados pelo mapeamento Envers e pela estratégia de nomes do serviço. A tabela precisa referenciar a revisão.

Por exemplo, **somente para o mapeamento simples de `Produto` mostrado acima**, com `id` e `nome` armazenados como `VARCHAR(255)`, o seguinte pode servir como ponto de partida após criar `revisao_auditoria`:

```sql
CREATE TABLE produto_aud (
    id VARCHAR(255) NOT NULL,
    rev INTEGER NOT NULL,
    revtype SMALLINT,
    nome VARCHAR(255),
    PRIMARY KEY (id, rev),
    FOREIGN KEY (rev) REFERENCES revisao_auditoria (id)
);
```

Adapte o SQL aos tipos, schema, nomes, relacionamentos e regras reais da entidade e confira-o contra o mapeamento Hibernate. Para MySQL, use uma engine transacional como InnoDB. Mapeamentos de relacionamentos, herança ou coleções podem exigir tabelas e colunas adicionais; esse exemplo não as cobre.

**Se o serviço já usa Envers**, não crie uma revisão vazia por cima do histórico existente. A biblioteca introduz sua própria entidade de revisão: é preciso planejar a migração da tabela de revisões, IDs e chaves estrangeiras, ou manter a revisão própria e integrá-la ao provedor. A propriedade `auditoria.revisao-contexto: false` desabilita a inclusão automática da entidade da biblioteca quando o pacote dela não é incluído pela varredura de entidades do serviço. Veja os detalhes no [README](README.md).

## 8. Executar o primeiro teste

1. Aplique as migrations necessárias no banco isolado e inicie o microsserviço.
2. Execute uma operação transacional que altere um campo auditado e registre um evento manual.
3. Consulte os dados, adaptando os nomes se necessário:

   ```sql
   SELECT * FROM evento_auditoria ORDER BY ocorrido_em DESC;
   SELECT * FROM produto_aud ORDER BY rev DESC;
   SELECT * FROM revisao_auditoria ORDER BY id DESC;
   ```

4. Confirme que o evento tem a ação e o alvo esperados, e que a revisão contém usuário e IP quando fornecidos pelo provedor.
5. Faça uma alteração apenas em campo não auditado e verifique que ela não cria uma nova revisão da entidade.
6. Provoque rollback da operação em um teste controlado e confirme que a alteração, o evento manual e a revisão da mesma transação não foram persistidos.

O Envers observa alterações feitas pelo Hibernate. SQL direto e operações em lote JPQL/SQL não são cobertos automaticamente. A biblioteca ainda não fornece telas, endpoints de consulta, exportação ou retenção de histórico.
