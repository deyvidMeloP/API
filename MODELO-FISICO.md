# Modelo físico canônico do catálogo

Esta proposta substitui a composição física do protótipo somente em clones próprios do cluster experimental. Não é autorização de produção. O banco `kabum_test`, os clones anteriores e os scripts históricos 01–09 permanecem intactos. Para operação, use o clone `kabum_physical_20261216`; não execute o novo binário contra o esquema anterior sem migrá-lo.

## Fonte de verdade e responsabilidades

`catalog.product` é tabela, com nome, fabricante por FK, descrição, preço base decimal, percentual decimal, estoque nullable, publicação, slug, SKU opcional e visitas. `product_metadata` deixa de existir. `catalog.product_image` é a fonte física de todas as imagens. As classificações, atributos tipados, unidades, hierarquia e coleções existentes continuam relacionais e preservam seus IDs.

Visitas permanecem na linha de produto. Um UPDATE por PK evita junção e sincronização de uma segunda tabela; o volume demonstrado não justifica uma tabela de métricas. O runtime não recebe UPDATE: executa somente a função incremental restrita. Mudanças de visitas não tomam a trava estrutural. Separar métricas no futuro exige medir contenção real e o custo das leituras; não é uma exigência presumida.

```mermaid
erDiagram
    MANUFACTURER o|--o{ PRODUCT : manufacturer_id
    PRODUCT ||--o{ PRODUCT_IMAGE : product_id
    PRODUCT ||--o{ PRODUCT_CATEGORY : product_id
    CATEGORY ||--o{ PRODUCT_CATEGORY : category_id
    CATEGORY o|--o{ CATEGORY : parent_id
    CATEGORY ||--o{ CATEGORY_ATTRIBUTE : applicability
    ATTRIBUTE_DEFINITION ||--o{ CATEGORY_ATTRIBUTE : definition
    UNIT o|--o{ ATTRIBUTE_DEFINITION : unit_id
    ATTRIBUTE_DEFINITION ||--o{ ATTRIBUTE_OPTION : options
    PRODUCT ||--o{ PRODUCT_ATTRIBUTE_ENUM : values
    ATTRIBUTE_OPTION ||--o{ PRODUCT_ATTRIBUTE_ENUM : option
    PRODUCT ||--o{ PRODUCT_ATTRIBUTE_NUMBER : values
    PRODUCT ||--o{ PRODUCT_ATTRIBUTE_TEXT : values
    EDITORIAL_COLLECTION ||--o{ EDITORIAL_COLLECTION_PRODUCT : collection_key
    PRODUCT ||--o{ EDITORIAL_COLLECTION_PRODUCT : product_id
    PRODUCT ||--o| COMPATIBILITY_PRODUCT_RECORD : legacy_fields
```

## Dinheiro

Preço base: `NUMERIC(18,6)`, não negativo e abaixo de 10^12. Percentual: `NUMERIC(9,6)`, nullable, entre zero e cem. As escalas permitem dados com até seis casas sem reduzir os valores anteriores; não são políticas de Prime, cartão, parcelamento ou frete. O preflight recusa originais não finitos, negativos, percentuais inválidos, capacidade excedida e valores que perderiam casas. Não há correção silenciosa ou publicação de registros incompatíveis. Os originais permanecem disponíveis para revisão.

Preço anunciado: coluna gerada `NUMERIC(18,2)` com a expressão única `round(base_price * (1 - coalesce(discount_percent,0)/100),2)`. Desconto nulo conserva a semântica anterior de zero na expressão; o campo continua nulo. Preço base nulo produz anunciado nulo. O anunciado deve permanecer abaixo de 10^12, o mesmo limite dos filtros existentes. Um valor cujo arredondamento excederia esse contrato é recusado, inclusive no preflight.

149.95 com 10% resulta em 134.96. Para valores não negativos, o empate é arredondado para cima. Campos Java são BigDecimal; parâmetros de intervalos também. Não há Double intermediário nos cálculos novos. Cards, detalhe, ordenação, limites, facetas, vitrines e filtros leem a mesma coluna gerada. A API conserva strings decimais; o Angular não foi alterado.

`NUMERIC(p,s)` também arredonda entradas novas com escala maior. O runtime não pode fornecer essas escritas; um futuro cadastro/importador deve validar a escala antes de gravar. A migração executa essa validação explicitamente antes de qualquer coerção. Precisão binária perdida antes da migração não pode ser recuperada: a conversão conserva o valor decimal usado pela expressão pública anterior, e mantém o texto original no diagnóstico externo.

Referências: [tipos numéricos PostgreSQL 16](https://www.postgresql.org/docs/16/datatype-numeric.html), [colunas geradas PostgreSQL 16](https://www.postgresql.org/docs/16/ddl-generated-columns.html).

## Identificadores e conteúdo

Produto, imagem, fabricante, categoria, definição, opção e unidade mantêm INTEGER positivo. Isso coincide com parâmetros Java e IDs Angular; não há motivo demonstrado para promover todos a BIGINT. Identity BY DEFAULT permite a cópia dos IDs explícitos. As sequências são alinhadas acima dos valores existentes, sem recuar alocações anteriores. Lacunas de sequência não representam perda de produto.

SKU é nullable e único quando informado; nenhum código comercial foi inventado. Nomes não são únicos. O slug inicial permanece `product-ID`, único e dispensável para resolver rotas: o ID é a identidade. Não foram fabricadas datas de criação/atualização sem origem confiável.

Descrição permanece texto nullable, não vazio quando fornecido e com até 20.000 pontos Unicode. Não há HTML executável ou conteúdo comercial gerado. Estoque desconhecido, zero e positivo continuam distintos; disponibilidade é derivada, não uma segunda fonte persistida. Publicação é independente do estoque. Produtos publicados exigem nome e categoria principal.

## Imagens

A tabela tem ID, FK para produto, URL, posição, `is_primary` e origem `COLLECTION`/`PRIMARY`. Posição é única por produto; um índice parcial permite no máximo uma principal. Não há obrigação de imagem nem de principal. URLs repetidas são preservadas: não se impõe unicidade que descarte informação.

Os IDs adicionais antigos são conservados e sua ordem continua a ordem anterior de IDs. A principal antiga recebe um ID próprio e posição após as adicionais, inclusive quando a URL coincide com outra imagem. Nenhuma URL útil é descartada. O campo de card vem da principal. A galeria continua lendo adicionais ordenadas e usa a principal somente quando não há adicionais, preservando o contrato aprovado e seu fallback de ID nulo. Não houve alteração visual para incluir forçadamente a principal na galeria, nem download de imagens externas.

## Integridade e concorrência

FKs de classificações, atributos e coleções apontam à tabela canônica. Permanecem a principal única, a profundidade variável, a visibilidade herdada, enum múltiplo, número/unidade, texto, limites e aplicabilidade por categoria. Não se criam grupos de apresentação sem metadados curados nem tabelas por tipo de produto.

`catalog.write_guard` permanece: serializa mudanças estruturais e provoca conflito de serialização quando uma transação REPEATABLE READ tenta validar contra uma classificação antiga. As constraints de imagem e FKs protegem suas relações. O contador usa BIGINT entre zero e 9.007.199.254.740.991, preservando o contrato Number seguro do Angular. Nulo antigo vira zero, a semântica pública anterior. Overflow é recusado pela constraint, sem wrap ou substituição por total recebido do cliente.

`catalog.increment_product_visits(integer)` é SECURITY DEFINER, com caminho fixo, tabela qualificada e parâmetro tipado. Faz UPDATE incremental por PK e devolve quantidade afetada. PUBLIC não pode executá-la; o runtime pode. GETs nunca incrementam. O POST continua 204 sem corpo para sucesso e 404 para ausente. O cliente mantém uma tentativa após detalhe válido renderizado, sem retry ou promessa de entrega exatamente uma vez em falha de rede.

## Compatibilidade externa

Os oito GETs antigos continuam opcionais: local=false, padrão externo=true. `public.product` e `public.images` tornam-se views derivadas. As seis outras tabelas antigas passam para `compatibility`, com views públicas preservando seus formatos. `compatibility.product_record` guarda somente maker/delivery e IDs antigos e imagem vazia, quando necessários à reprodução do contrato; não contém preço, estoque ou visitas.

Fabricante comercial é exclusivamente a FK canônica. O maker antigo é um rótulo de compatibilidade, inclusive quando não há mapeamento aprovado. Marcas, categorias de facetas e departamentos legados não são reinterpretados como a taxonomia nova. Cadastros legados ficam congelados durante essa janela; não há sincronização bidirecional. `legacy` e `migration` conservam evidências e mapas históricos, fora do runtime comercial.

Entidades JPA antigas ficam delimitadas à leitura externa; seus nomes JSON são preservados. As relações novas usam CatalogProduct. ProductVisitRepository usa JDBC e a função incremental. O patch futuro de desligamento externo continua separado e não foi aplicado. Remover views/adapters físicos exige outro corte coordenado, revisão dos consumidores e preparação da validação JPA. Não apagar esses objetos enquanto ainda forem usados.

## Índices e execução

São preservados o normalizador Unicode e o B-tree de fabricante. A tabela nova tem B-trees de pesquisa normalizada, preço anunciado, visitas e fabricante publicado. Índices existentes de classificação e atributos continuam atendendo às junções. A unicidade de posição também atende às leituras de imagens por produto; não se acrescenta outro índice redundante para essa mesma chave.

A cópia via hash join pode dispersar a ordem física. O corte inclui CLUSTER pela PK e ANALYZE, dentro da transação/indisponibilidade planejada. Isso recupera a localidade das consultas ordenadas por ID. Não é manutenção automática nem promessa de que a correlação permanecerá igual após novas escritas. Consultas de visitas usam a coluna não nula diretamente, para corresponder ao índice. Não há instalação de GIN/GiST/pg_trgm, cache de resultados ou mudança global de planner.

NamedParameterJdbcTemplate, parâmetros vinculados, candidatos estreitos, Top-N antes da hidratação, faixas disjuntas de sugestões, contagens exatas, facetas disjuntivas e transações read-only REPEATABLE READ permanecem. Uma consulta ampla continua tendo custo para contar resultados exatos. Planos e medições estão no relatório externo, sem SLA comercial.

## Migração manual e recuperação

Antes de SQL, conferir processo, executável, diretório e listener do cluster existente; depois conferir `system_identifier=7713353416774040604`, cluster_name e endereço/porta. Usar proprietário separado. Os scripts novos recusam kabum_test e qualquer destino fora dos clones nomeados; não se modificaram guardas históricas.

1. Criar backup e clone identificado do banco anterior. Não reaplicar 05/07/08/09 ou fixtures existentes.
2. Executar `10-physical-preflight.sql`, guardar os valores originais e resolver qualquer divergência antes de continuar.
3. Encerrar os clientes/escritas e executar `11-canonical-product.sql`. Travas com timeout protegem a cópia/corte. Há comparação por registro antes de retirar as fontes físicas antigas; DROP usa RESTRICT.
4. Executar `12-decimal-query-functions.sql` e `14-validate-physical-model.sql`. Depois, fora de qualquer BEGIN, executar `migration/15-post-migration-maintenance.sql`, como proprietário. VACUUM ANALYZE estabelece a visibility map após a reescrita, permitindo os acessos index-only já presentes na referência. O script é manual e fica fora dos recursos do JAR. Só iniciar o binário novo depois de concluir toda a série.
5. Conferir dados independentemente, contratos, permissões, concorrência, planos e fluxos reais. Os scripts não rodam pelo Spring e não são idempotentes: repetição é recusada, não ignorada.

`13-recover-previous-model.sql` é recuperação opcional, não uma etapa normal de aplicação. Encerrar clientes, guardar backup corrente e voltar o binário compatível antes de usá-la. Ela reconstrói o modelo anterior a partir dos valores correntes, inclusive visitas posteriores à migração; não restaura contadores antigos de snapshots. Se dados novos não couberem no modelo antigo (por exemplo, contador acima de INTEGER, SKU/slug novos ou precisão irrepresentável), recusa toda a transação. Nesse caso manter o modelo canônico e recuperar/reconciliar por backup, sem descartar conteúdo. Não há promessa de down migration sem perda para qualquer evolução futura.

12 recusa o modelo físico anterior antes de alterar assinaturas. Cada script de DDL usa sua própria transação; a série inteira não é uma única transação. Se 12 falhar depois de 11 concluída, manter clientes parados e repetir a etapa corrigida ou usar 13, que também admite esse estado intermediário. Uma regressão provoca essa falha e confere visitas novas preservadas. Falha dentro de cada transação reverte seus dados e objetos. Posições de sequências, WAL e estatísticas não são identidade física recuperável por rollback. Não usar DROP CASCADE. Os scripts 01–09 permanecem como histórico do protótipo e não fingem ter criado o modelo novo.

## Executar o clone desta proposta

Perfil local, `KABUM_ISOLATED_DATABASE=true`, `KABUM_CATALOG_ENABLED=true`, `KABUM_CATALOG_EXPERIMENTAL=true` e `KABUM_CATALOG_PHYSICAL_MODEL=true`. Datasource exato `jdbc:postgresql://127.0.0.1:5434/kabum_physical_20261216`, usuário runtime `kabum_test` e senha privada somente no ambiente. A aplicação também verifica a identidade SQL persistente e a tabela física. Nenhum outro nome local genérico é aceito pela adaptação. Hibernate validate e SQL init never permanecem obrigatórios.

A Home, busca, filtros e detalhe usam o frontend versionado atual, sem alteração. Produção continua bloqueada. O clone migrado e backups ficam identificados na execução externa; os processos de validação devem estar encerrados na entrega. Não se iniciou povoamento comercial, compra ou políticas Prime/cartão/frete.

## Cobertura da chave primária

A PK continua única somente por ID e inclui search_name, published e manufacturer_id como payload. Não existe índice adicional duplicado por ID. A cobertura permite às faixas de substring ordenadas por ID evitar o heap quando a visibility map permite; não elimina a varredura de substrings. O índice cresce e amplia o custo de armazenamento/manutenção; visitas não fazem parte do payload. Planos, espaço e escrita concorrente foram medidos em clones próprios. Assim como o índice textual já existente, textos muito extensos podem exceder o limite de tupla de B-tree: uma futura importação precisa validar esse limite e pode exigir rever a cobertura antes de aceitar nomes extremos. [PostgreSQL 16: índices com cobertura](https://www.postgresql.org/docs/16/indexes-index-only-scans.html).



## Comentários adicionados

Nenhum comentário adicionado.
