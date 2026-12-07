# Publicação da biblioteca no GitHub

Este guia publica o código em um repositório GitHub e os artefatos Maven no GitHub Packages. O repositório e o pacote ainda precisam ser criados na sua conta ou organização. O projeto usa Java 17 e Maven Wrapper; não é necessário instalar o Maven separadamente.

**Acesso ao pacote:** mesmo quando o repositório é público, o registro Maven do GitHub exige autenticação para baixar dependências. Se a intenção for permitir downloads Maven anônimos, avalie publicar no Maven Central; o fluxo preparado aqui é para o GitHub Packages.

## 1. Preparar a primeira versão

1. Defina com a equipe se o repositório será público ou privado e quem será o proprietário no GitHub. Para código público, escolha e adicione uma licença apropriada antes da publicação; nenhuma licença foi escolhida automaticamente.
2. Revise os arquivos que serão publicados e remova qualquer informação confidencial. O `.gitignore` exclui saídas de compilação e configurações locais conhecidas, mas não detecta todos os segredos.
3. No `pom.xml`, altere a versão do projeto de `0.0.1-SNAPSHOT` para uma versão estável, por exemplo `0.1.0`. Não altere a versão do bloco `parent`. A versão usada na dependência será exatamente essa.
4. No PowerShell, na pasta do projeto, execute:

   ```powershell
   .\mvnw.cmd clean verify
   ```

   Prossiga quando os testes passarem. Verifique também se Git e Java 17 estão disponíveis (`git --version` e `java -version`).

## 2. Criar e enviar o repositório

1. No GitHub, crie um repositório vazio, por exemplo `auditoria-spring-boot`, na conta ou organização desejada. Escolha a visibilidade. Não inicialize com README, licença ou `.gitignore`, pois estes podem ser adicionados localmente.
2. Substitua `DONO` e `REPOSITORIO` abaixo pelo proprietário e nome efetivos. Execute na pasta do projeto:

   ```powershell
   git init -b main
   git add .
   git status
   # Revise a lista antes de criar o commit.
   git commit -m "Preparar biblioteca de auditoria para publicação"
   git remote add origin https://github.com/DONO/REPOSITORIO.git
   git push -u origin main
   ```

   Se o Git pedir identidade, configure `git config --global user.name "Seu Nome"` e `git config --global user.email "seu@email"`. Autentique o push conforme solicitado pelo GitHub ou use a URL SSH do repositório. Para uma organização, confirme que sua conta pode criar repositórios e publicar pacotes. O envio torna os arquivos visíveis conforme a visibilidade escolhida.
3. Na aba **Actions**, confira se o fluxo **Testes Maven** terminou com sucesso. Se Actions estiver desabilitado ou houver restrições da organização, ajuste as permissões com um administrador.

## 3. Publicar o pacote

1. Confirme que o commit enviado contém a versão estável, por exemplo `0.1.0`.
2. No GitHub, abra **Releases → Draft a new release**. Crie a tag `v0.1.0` apontando para o commit desejado na branch `main`; a tag deve ser `v` seguida exatamente da versão do `pom.xml`. Informe título e notas e escolha **Publish release**.
3. Em **Actions**, acompanhe **Publicar pacote Maven**. Ele confere a tag e a versão, executa os testes e publica usando o `GITHUB_TOKEN` automático, com `packages: write`. Não é necessário criar um segredo pessoal para esse fluxo. Se as políticas da organização impedirem a permissão ou publicação, um administrador deverá ajustá-las.
4. Confira o pacote na seção **Packages** do repositório e confirme a versão publicada. Uma release criada com falha não comprova que o pacote foi publicado: consulte os logs e execute novamente o job após corrigir a causa.

O fluxo usa a URL do próprio repositório automaticamente, portanto não é preciso editar o `pom.xml` com o nome da conta. Releases com versão `-SNAPSHOT` ou tag divergente falham antes da publicação. A publicação em si só pode ser verificada após o envio ao GitHub.

## 4. Consumir em outro projeto Maven

O consumidor precisa de acesso ao repositório/pacote. Crie um **personal access token (classic)** com escopo `read:packages`; para repositórios privados, conceda também o acesso exigido ao repositório, normalmente `repo`. Autorize o token para SSO se a organização exigir. Não coloque o token no código ou no Git.

No arquivo local `%USERPROFILE%\.m2\settings.xml` (Linux/macOS: `~/.m2/settings.xml`), acrescente o servidor abaixo dentro de `<servers>`. Se o arquivo já existir, integre o trecho à estrutura existente:

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  <servers>
    <server>
      <id>github-auditoria</id>
      <username>${env.GITHUB_USERNAME}</username>
      <password>${env.GITHUB_PACKAGES_TOKEN}</password>
    </server>
  </servers>
</settings>
```

Defina `GITHUB_USERNAME` e `GITHUB_PACKAGES_TOKEN` no ambiente local ou no gerenciador de segredos da CI, sem gravá-los no projeto. Em GitHub Actions de outro repositório, o `GITHUB_TOKEN` pode ser usado se tiver acesso de leitura ao pacote; caso contrário use um token autorizado armazenado como secret.

No `pom.xml` do projeto consumidor, substitua `DONO`, `REPOSITORIO` e a versão pelos valores reais. O `id` deve coincidir com o do `settings.xml`:

```xml
<repositories>
  <repository>
    <id>github-auditoria</id>
    <url>https://maven.pkg.github.com/DONO/REPOSITORIO</url>
  </repository>
</repositories>

<dependencies>
  <dependency>
    <groupId>io.github.weth767</groupId>
    <artifactId>auditoria-spring-boot</artifactId>
    <version>0.1.0</version>
  </dependency>
</dependencies>
```

Se já houver esses elementos no POM, adicione apenas os respectivos elementos filhos. Execute a compilação do consumidor e siga o [guia de integração](GUIA-INTEGRACAO-AUDITORIA.md) para configurar a biblioteca. Para confirmar que o download funcionou, teste em um ambiente sem essa versão previamente instalada no repositório Maven local.

## 5. Próximas versões

Atualize a versão no `pom.xml`, teste, faça commit e push; depois publique uma release com a tag correspondente, por exemplo `v0.1.1`. Use uma nova versão para cada distribuição. Após publicar, atualize a versão da dependência nos consumidores. Durante o desenvolvimento pode-se voltar a usar uma versão `-SNAPSHOT`, mas ela não será aceita pelo fluxo de release.

Referências oficiais: [registro Maven do GitHub Packages](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-apache-maven-registry) e [publicação Maven com GitHub Actions](https://docs.github.com/en/actions/tutorials/publish-packages/publish-java-packages-with-maven).
