# Catálogo relacional experimental

Implementação de leitura revisável, ainda não publicada. As oito leituras antigas são condicionadas e ficam desativadas no perfil local; o padrão externo permanece compatível. Ver CORTE-LEGADO.md. A nova API é opt-in e recusa produção nesta etapa. Os scripts abaixo são exclusivos do cluster experimental 127.0.0.1:5434, kabum_catalog_model_20261128. Não são uma migração autorizada do Neon.

## Modelo e fonte de verdade

A taxonomia usa adjacency list com profundidade variável, slug global único, ordenação display_order/id e herança de visibilidade. Uma categoria inativa oculta seus descendentes. O produto publicado exige uma classificação principal; outras classificações são secundárias. Selecionar um pai inclui descendentes ativos por padrão. Não há inferência de profundidade pelo ID.

public.product continua sendo a única tabela de preço, estoque e visitas. catalog.product_metadata acrescenta fabricante/publicação, sem copiar os campos comerciais. catalog.product é uma VIEW dessa fonte. public.images também permanece a fonte das imagens adicionais; catalog.product_image é uma VIEW que ordena pelo ID legado. Assim, o POST legado incrementa exatamente o contador lido pela API nova. GET não registra visitas.

Fabricante é FK própria. As marcas legadas permanecem para leitura temporária; seus cadastros administrativos devem ficar congelados durante a transição ou receber journal revisado. Não há dual-write informal. Atributos curados possuem tipo enum/number/text, unidade canônica, cardinalidade, precisão, limites e aplicabilidade herdada. Texto não é faceta livre.

~~~mermaid
erDiagram
 CATEGORY ||--o{ CATEGORY : parent
 PRODUCT ||--o| PRODUCT_METADATA : extends
 MANUFACTURER o|--o{ PRODUCT_METADATA : maker
 PRODUCT ||--o{ PRODUCT_CLASSIFICATION : classifications
 CATEGORY ||--o{ PRODUCT_CLASSIFICATION : classifies
 CATEGORY ||--o{ CATEGORY_ATTRIBUTE : applicability
 ATTRIBUTE_DEFINITION ||--o{ CATEGORY_ATTRIBUTE : defines
 UNIT o|--o{ ATTRIBUTE_DEFINITION : canonical_unit
 ATTRIBUTE_DEFINITION ||--o{ ATTRIBUTE_OPTION : options
 PRODUCT ||--o{ PRODUCT_ENUM_VALUE : values
 ATTRIBUTE_OPTION ||--o{ PRODUCT_ENUM_VALUE : chosen
 PRODUCT ||--o{ PRODUCT_NUMBER_VALUE : measures
 ATTRIBUTE_DEFINITION ||--o{ PRODUCT_NUMBER_VALUE : defines
 PRODUCT ||--o{ PRODUCT_TEXT_VALUE : descriptions
 ATTRIBUTE_DEFINITION ||--o{ PRODUCT_TEXT_VALUE : defines
 PRODUCT ||--o{ IMAGES : additional
~~~

O pacote com.Kabum.catalog.model contém os mapeamentos JPA, incluindo relações com a entidade Product existente. A configuração condicional acrescenta esses modelos ao Hibernate validate somente quando o catálogo está habilitado. O padrão continua validando apenas as entidades legadas.

## Responsabilidades Java

- CatalogConfiguration: opt-in, EntityScan e registro das camadas novas.
- CatalogEnvironmentPostProcessor: recusa antecipada de destinos não autorizados antes de datasource/beans.
- CatalogFilterParser: limites, tipos, JSON sem chaves duplicadas/trailing tokens, dimensões e parâmetros permitidos.
- CatalogController: seis GETs; não serializa entidades nem aplica regras relacionais no cliente.
- CatalogQueryService: valida contexto das facetas e compõe DTOs numa transação read-only REPEATABLE READ.
- CatalogQueryRepository: SQL parametrizado, recursão, candidatos, agregações e mapeamento de DTOs.
- CatalogExceptionHandler: respostas application/problem+json sem SQL, stacktrace ou conexão no corpo.
- CatalogDtos: records com valores decimais como strings, composição de detalhes e facetas discriminadas.

As consultas de página e agregados compartilham o snapshot transacional. Total, limites e facetas usam um único conjunto materializado de candidatos; a página utiliza uma segunda consulta. Metadados e validação têm consultas adicionais pequenas. Não há cache de resultados ou materialized view.

## Endpoints

| GET | Resposta |
|---|---|
| /api/catalog/categories | Árvore ativa ordenada |
| /api/catalog/categories/{id} | Categoria, breadcrumb e filhos diretos |
| /api/catalog/products | Página, total, limites e facetas opcionais |
| /api/catalog/products/{id} | Produto, imagens, classificações e atributos |
| /api/catalog/products/{id}/related | Mesma principal exata; visitas desc/id; exclui origem |
| /api/catalog/categories/{id}/facets | Metadados e contagens disjuntivas |

O POST /api/products/{id}/visits permanece em controller/serviço próprios. Os oito GETs antigos dependem de kabum.legacy.reads-enabled; local=false, padrão externo=true para compatibilidade coordenada. O detalhe Angular atual continua sendo a autoridade para enviar uma visita por abertura válida. Não adicionar incrementos a cards, GETs ou relacionados.

Parâmetros de busca: categoryId opcional; includeDescendants=true; manufacturerId repetido; facets como JSON de IDs para arrays de opções; ranges como JSON de limites decimais em strings; minPrice/maxPrice; availability in-stock/out-of-stock/unknown; sort id/price_asc/price_desc/visits_desc; page a partir de zero; size 1–100, padrão 24; includeFacets=false.

Exemplo legível antes de codificar:

~~~text
/api/catalog/products?categoryId=110&facets={"20":[201,202],"10":[102]}&ranges={"30":{"min":"8"}}&minPrice=200.00&includeFacets=true
~~~

Codificar uma vez com HttpParams, sem encodeURIComponent prévio. A especificação está em src/main/resources/catalog/openapi.json e os tipos de adaptação em contracts/catalog-contracts.ts. O Java é a implementação; a especificação é verificada contra respostas reais nas validações externas.

Opções do mesmo atributo combinam por OU; atributos, fabricantes, preço e disponibilidade combinam por E. Contagens removem somente seu próprio grupo. Uma opção com count zero não desaparece. Contagens não são aditivas em atributos multivalorados. Intervalos numéricos e preços disponíveis ignoram somente o próprio intervalo. NULL produz limites nulos, não preços artificiais.

IDs ou filtros malformados/incompatíveis com o contexto: 400. Categoria inexistente/oculta ou produto não público: 404. Categoria válida sem produtos: 200, content vazio e total zero. Página além do fim conserva o total. Facetas separadas não compartilham snapshot com outra requisição independente.

O vocabulário de availability/type/source das facetas usa minúsculas, alinhado aos parâmetros e às definições SQL. Essa padronização substitui os literais maiúsculos do contrato apenas proposto anteriormente. ProductImage.source conserva PRIMARY/COLLECTION. O slug de produto inicial é product-{id}, descritivo e dispensável como identidade; o ID permanece a autoridade.

## Preço anunciado e migração monetária

Decisão aprovada: filtrar e ordenar pelo preço principal à vista da vitrine. A fórmula existente é preço - preço * desconto / 100. A API expõe basePrice e advertisedPrice; priceBasis é ADVERTISED_CASH. advertisedPrice é calculado por round(preço::numeric * (1 - coalesce(desconto,0)::numeric / 100), 2). NULL de desconto conserva a coerção a zero já usada pela aritmética JavaScript. Prime/cartão não entram na fórmula.

Decisão de arredondamento aprovada em 29/11/2026: cálculo decimal a duas casas, com empate arredondado para cima nos valores não negativos, conforme round(numeric,2) do PostgreSQL. O Angular futuro exibirá advertisedPrice retornado pela API, sem recalcular preço/desconto com ponto flutuante. O mesmo valor anunciado será usado na filtragem e ordenação. Assim, 149.95 com 10% resulta em 134.96; o valor 134.95 observado no Angular antigo não será reproduzido por compatibilidade. A nova API permanece experimental/desativada e o Angular atual não foi alterado. Exemplo real da fixture: 199.99 com 10.5% resulta em 178.99, e esse produto corresponde ao intervalo [178.99,178.99]. minPrice/maxPrice aceitam até dois decimais. Descontos fora de 0–100 não são corrigidos: advertisedPrice fica nulo e o cadastro exige revisão. Sem preço anunciado, o produto não atende intervalos de preço; ordenações deixam NULL por último.

Não houve alteração física de Double/double precision. O cast para numeric usado na projeção não recupera precisão perdida em gravações anteriores. Migração futura: inventariar valores inválidos/precisão; definir moeda/escala dos demais campos e preservar o arredondamento decimal aprovado do preço principal à vista; acrescentar colunas NUMERIC sem cortar antigas; preencher com regra revisada e relatório de divergências; mudar domínio/DTO monetário para BigDecimal; comparar leituras; só então retirar Double. Não converter silenciosamente todos os campos de desconto/Prime/cartão. As fórmulas antigas discount-3/discount-5 continuam uma pendência comercial.

## Execução experimental

Requisitos: cluster dedicado já existente, identidade física conferida, porta 5434 loopback; banco novo kabum_test; proprietário catalog_lab_owner e runtime kabum_test sem privilégios administrativos. Senhas exclusivas fora do Git, por ambiente saneado. Não reutilizar credenciais ou dados do cluster 5433.

Hibernate permanece validate, SQL init never. Habilitação explícita: KABUM_CATALOG_ENABLED=true e KABUM_CATALOG_EXPERIMENTAL=true, perfil local/integration/test, KABUM_ISOLATED_DATABASE=true e KABUM_TEST_DB_* apontando exatamente para jdbc:postgresql://127.0.0.1:5434/kabum_test com usuário kabum_test. A proteção anterior também continua ativa. Nenhum fallback para produção.

Ordem em banco vazio, com psql ON_ERROR_STOP:

1. src/test/resources/catalog/00-bootstrap.sql, somente para fixtures fictícias: cria as oito tabelas legadas, staging e dados preservados.
2. src/main/resources/catalog/01-schema.sql: expansão relacional, views, integridade, índices e travas.
3. src/main/resources/catalog/02-related-products.sql.
4. src/main/resources/catalog/03-facet-metadata.sql.
5. src/test/resources/catalog/experimental-fixtures.sql: mapas manuais e atributos exclusivamente experimentais.
6. src/test/resources/catalog/reference-queries.sql: referência de comparação, não necessária no runtime definitivo.
7. src/test/resources/catalog/legacy-audit.sql: mapas de grupos/Marca e auditoria de conflitos, sem migração automática.
8. src/main/resources/catalog/04-runtime-permissions.sql: leitura e somente UPDATE de visitas legado, sem DDL/TEMP/catalog write.

Scripts não idempotentes: exigem banco novo e não devem ser reaplicados sobre dados existentes. As guardas recusam outros bancos/portas/clusters. Nenhum script roda na inicialização Spring. Dados técnicos fictícios não foram inferidos dos nomes nem certificados como catálogo real.

## Integridade e limites

FKs, PKs compostas e índice parcial impedem órfãos/pares duplicados/duas principais. Triggers de statement detectam ciclos, ausência de principal publicada, tipos, cardinalidade e aplicabilidade, inclusive mudanças em lote. A linha write_guard é atualizada antes de mudanças estruturais; impede write skew. A validação global serializa administração, sem envolver UPDATE de visitas. Atualizações de nome são validadas para não invalidar produtos publicados. Tipos/unidades de definição são imutáveis.

Para reclassificar principal, colocar em rascunho, ajustar vínculos e publicar na mesma transação. Produtos com principal oculta não aparecem nem por uma secundária visível. Não há endpoints administrativos nesta etapa; as validações SQL protegem a carga experimental e a futura administração.

Checks em public.product preservam preço finito/não negativo, estoque e visitas não negativos, permitindo NULL. Imagens recebem FK para o produto e URL obrigatória. Dados legados incompatíveis precisam de quarentena/revisão antes de uma migração real; não afrouxar checks nem inventar dados para passar validate.

Não se garante throughput de importação comercial: o validador estrutural ainda percorre o catálogo. Paginação por offset é determinística no mesmo snapshot, mas alterações entre requisições podem mover linhas. Não há snapshot durável/cursor, autorização administrativa ou migração de produção implementada.

## Testes

Gradle test continua sem banco e exclui @Tag("postgres"). catalogTest seleciona @Tag("catalog") com confirmação experimental. A suíte antiga postgresTest e seus 20 testes permanecem no código, sem redirecionamento para o novo esquema. Não executar ambas por engano com credenciais de outro ambiente.

CatalogPostgresTests inicia Spring completo, valida destino 5434 antes das asserções e usa HTTP/repositories/JPA reais. As escritas são limitadas a fixtures; transações de integridade sofrem rollback, e alterações comerciais/visitas próprias são restauradas em finally. O proprietário separado só é fornecido ao teste, nunca ao servidor runtime.

Logs, planos, hashes e números efetivamente executados pertencem ao relatório externo desta tarefa. Não considerar contagens históricas como nova execução. Não houve substituição do Angular, deploy ou acesso ao Neon.

## Busca textual

Ver [BUSCA-CATALOGO.md](BUSCA-CATALOGO.md): q, relevância, sugestões por faixas, página/agregações compartilhadas e facetas disjuntivas. O backend otimizado exige a expansão explícita 07-search-storage.sql após a função de 05, com rollback separado; não aplicar automaticamente em bancos existentes.

## Detalhe ampliado

Ver [DETALHES-CATALOGO.md](DETALHES-CATALOGO.md). A proposta atual acrescenta descrição textual opcional por meio da expansão manual 09. O backend com catálogo habilitado exige essa coluna; não existe inicialização automática. 09 já está consolidada no laboratório autorizado. Confirme presença e identidade; não reaplicar 05/07/08/09.
