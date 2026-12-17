# PostgreSQL isolado para integração

Nota de versão: este documento conserva o diagnóstico/procedimento e, quando houver, os resultados históricos do protótipo. A operação e o modelo físico atuais do clone próprio estão em [MODELO-FISICO.md](MODELO-FISICO.md). Não usar os destinos/rollbacks históricos para executar a proposta canônica, nem reaplicar 01–09.

Este esquema é derivado das oito entidades JPA atuais. Não representa o esquema do Neon nem uma migração proposta para produção. Os scripts estão em `src/test/resources/postgresql/schema.sql` e `fixtures.sql`; execute-os separadamente, nessa ordem, somente em um banco de testes novo e identificado. Não são executados automaticamente pelo Spring ou pelo Gradle.

## Identidade e permissões

Antes de qualquer conexão, confirme o executável `postgres.exe`, seu PID, diretório de dados e listener de loopback. Depois, confirme banco, usuário, endereço, porta e `cluster_name` por consulta de identidade antes de executar alterações. Loopback sozinho não comprova isolamento: não reutilize túneis, proxies, serviços ou credenciais desconhecidos.

O banco deve se chamar `kabum_test`. Use um papel proprietário `kabum_owner` separado do runtime `kabum_test`; ambos sem SUPERUSER, CREATEDB, CREATEROLE, REPLICATION ou vínculo entre si. O bootstrap administrativo pertence exclusivamente ao cluster isolado. Remova privilégios públicos de conexão, criação e tabelas. Conceda CONNECT ao runtime e USAGE no esquema. O script de esquema concede SELECT nas oito tabelas e UPDATE somente em `product.visits_product`, necessários aos endpoints existentes. O runtime não pode inserir produtos, alterar preços ou criar o esquema. Os testes usam o proprietário apenas para preparação e cenários de escrita não expostos pela API.

Senhas exclusivas devem ficar fora do Git, dos scripts SQL, dos relatórios e de argumentos de linha de comando. Autenticação deve usar SCRAM-SHA-256. Não use credenciais, dumps ou variáveis de produção.

## Mapeamento do esquema

| Entidade | Tabela | Chave primária |
|---|---|---|
| Product | product | id_product |
| Images | images | image_id |
| Brands | brands | br_id |
| Departments | departments | dt_id |
| Section | section | sc_id |
| Subsection | subsection | sbc_id |
| Categories | categories | ct_id |
| ProductCategory | product_category | pc_id |

`PhysicalNamingStrategyStandardImpl` preserva os nomes declarados. Como identificadores não são delimitados por aspas, PostgreSQL converte nomes como `imageUrl`, `sc_Id` e `br_ImageUrl1` para `imageurl`, `sc_id` e `br_imageurl1`. Os scripts seguem essa regra. IDs são atribuídos explicitamente; não há sequências nem GeneratedValue.

`int`/`Integer` são integer; `Double` é double precision; strings sem tamanho explícito são varchar(255). Não há precisão/escala monetária declarada. Os testes preservam o contrato atual e demonstram que ponto flutuante não oferece aritmética decimal exata; uma eventual migração para BigDecimal/NUMERIC exige revisão independente dos contratos e do esquema publicado.

Não há associações JPA ou foreign keys declaradas: relações são campos escalares. O esquema não inventa FKs, índices secundários, unicidade de nomes ou do par produto-categoria. Há somente índices de chave primária. As fixtures verificam a consistência dos IDs usados pelo frontend e usam zero para raízes de hierarquia. Isso não impede que outros dados inválidos sejam inseridos pelo proprietário.

Fora das chaves primárias, não há `nullable=false` nas entidades inspecionadas; o esquema mantém as colunas nullable. Os campos Java primitivos de IDs relacionados não representam SQL NULL: fixtures válidas preenchem esses campos. A aplicação ainda precisa de uma política explícita para registros inválidos nesses campos. Para visitas, o armazenamento usa Integer e a leitura pública devolve zero para um contador legado nulo, sem escrever no banco. O UPDATE com COALESCE continua tratando NULL atomicamente. O teste comprova a leitura do NULL e sua preservação física antes do incremento.

## Execução segregada

Para o contexto de integração, configure exclusivamente:

- SPRING_PROFILES_ACTIVE=integration.
- KABUM_ISOLATED_DATABASE=true.
- KABUM_TEST_DB_URL=jdbc:postgresql://127.0.0.1:5433/kabum_test.
- KABUM_TEST_DB_USERNAME=kabum_test.
- KABUM_TEST_DB_PASSWORD: senha runtime exclusiva, obtida de armazenamento local privado.
- KABUM_TEST_CLUSTER_NAME: identidade do cluster conferida nesta execução.
- KABUM_TEST_SCHEMA_OWNER_PASSWORD: senha exclusiva do proprietário, apenas no processo de testes.

`gradlew.bat test` continua excluindo o grupo postgres. `gradlew.bat postgresTest` executa o contexto e os testes reais somente quando a confirmação de isolamento está presente. A suíte pressupõe as fixtures fornecidas, não popula o banco automaticamente e deve ser executada sem outros processos modificando esses dados. Usa transações/limpeza de seus registros temporários; o contador legado é recolocado em NULL ao fim dos testes pertinentes.

Mantenha Hibernate `validate`, SQL init `never` e generate-ddl `false`. Não use update/create para preparar ou reparar o banco. Copie o projeto para uma pasta de validação no D: antes de compilar/testar, com TEMP/TMP e caches externos. O relatório da execução registra o cluster concreto, scripts de início/encerramento, evidências, hashes e comandos utilizados. Nunca inicie uma instância de produção a partir dessas instruções.

O teste HTTP de concorrência deve usar somente o Spring local identificado: 20 clientes, 25 POSTs vazios por cliente e consulta independente após as 500 respostas 204. O resultado exigido é contador inicial + 500. O usuário runtime não recebe privilégios extras para contornar testes que falham.
