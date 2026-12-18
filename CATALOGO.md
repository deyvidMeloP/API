# Catálogo relacional experimental

Implementação de leitura revisável, sem autorização de produção. O modelo físico canônico e a migração manual estão em MODELO-FISICO.md. As oito leituras antigas são condicionadas e ficam desativadas no perfil local; o padrão externo permanece compatível. Ver CORTE-LEGADO.md. A nova API é opt-in e recusa produção nesta etapa. Os scripts abaixo são exclusivos do cluster experimental 127.0.0.1:5434, kabum_catalog_model_20261128. Não são uma migração autorizada do Neon.

## Modelo e fonte de verdade

A taxonomia usa adjacency list com profundidade variável, slug global único, ordenação display_order/id e herança de visibilidade. Uma categoria inativa oculta seus descendentes. O produto publicado exige uma classificação principal; outras classificações são secundárias. Selecionar um pai inclui descendentes ativos por padrão. Não há inferência de profundidade pelo ID.

catalog.product e catalog.product_image são tabelas canônicas. Preço, estoque, publicação, fabricante, descrição e visitas ficam no produto físico; product_metadata deixa de existir. public.product/public.images são views de compatibilidade. As seis outras fontes antigas ficam delimitadas ao schema compatibility. GET não registra visitas; o POST executa a função incremental restrita sobre o contador canônico.

Fabricante é FK própria. As marcas legadas permanecem para leitura temporária; seus cadastros administrativos devem ficar congelados durante a transição ou receber journal revisado. Não há dual-write informal. Atributos curados possuem tipo enum/number/text, unidade canônica, cardinalidade, precisão, limites e aplicabilidade herdada. Texto não é faceta livre.

~~~mermaid
erDiagram
 CATEGORY ||--o{ CATEGORY : parent
 MANUFACTURER o|--o{ PRODUCT : maker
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

O pacote com.Kabum.catalog.model contém os mapeamentos JPA, incluindo relações com CatalogProduct. A configuração condicional acrescenta esses modelos ao Hibernate validate somente quando o catálogo está habilitado. O padrão continua validando apenas as entidades legadas.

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

A migração técnica usa NUMERIC(18,6) para base e NUMERIC(9,6) para percentual; Java usa BigDecimal. Preço anunciado é uma coluna gerada NUMERIC(18,2), com round(base_price*(1-coalesce(discount_percent,0)/100),2). O caso 149.95/10% permanece 134.96. Todos os consumidores leem a mesma coluna. NULL permanece indisponível, e dados antigos incompatíveis bloqueiam o preflight. O anunciado deve ficar abaixo de 10^12, compatível com os filtros existentes.

Ver MODELO-FISICO.md para precisão, capacidade, conversão, recuperação e limitações. Não há política nova de Prime/cartão/frete.

## Execução experimental

Use somente o clone próprio kabum_physical_20261216 do cluster identificado na porta 5434. Os originais permanecem preservados. É obrigatório KABUM_CATALOG_PHYSICAL_MODEL=true junto das confirmações existentes, perfil local e runtime kabum_test. A adaptação recusa outros nomes genéricos de banco. Hibernate validate e SQL init never permanecem ativos.

Ordem manual: 10-physical-preflight.sql, 11-canonical-product.sql, 12-decimal-query-functions.sql e 14-validate-physical-model.sql; depois, fora de BEGIN e como proprietário, migration/15-post-migration-maintenance.sql. O script 13 é recuperação opcional, não parte do caminho normal. Ver MODELO-FISICO.md antes de executar. Não reaplicar 01–09 nem fixtures já existentes, e não iniciar clientes durante o corte. Nenhum script é executado pelo Spring.

## Integridade e limites

FKs, PKs compostas e índice parcial impedem órfãos/pares duplicados/duas principais. Triggers de statement detectam ciclos, ausência de principal publicada, tipos, cardinalidade e aplicabilidade, inclusive mudanças em lote. A linha write_guard é atualizada antes de mudanças estruturais; impede write skew. A validação global serializa administração, sem envolver UPDATE de visitas. Atualizações de nome são validadas para não invalidar produtos publicados. Tipos/unidades de definição são imutáveis.

Para reclassificar principal, colocar em rascunho, ajustar vínculos e publicar na mesma transação. Produtos com principal oculta não aparecem nem por uma secundária visível. Não há endpoints administrativos nesta etapa; as validações SQL protegem a carga experimental e a futura administração.

Checks em catalog.product preservam dinheiro decimal válido e estoque não negativo nullable. Visitas são BIGINT não nulo e limitado ao inteiro seguro do cliente; nulo antigo vira zero. Imagens recebem FK para o produto e URL obrigatória. Dados legados incompatíveis precisam de quarentena/revisão antes de uma migração real; não afrouxar checks nem inventar dados para passar validate.

Não se garante throughput de importação comercial: o validador estrutural ainda percorre o catálogo. Paginação por offset é determinística no mesmo snapshot, mas alterações entre requisições podem mover linhas. Não há snapshot durável/cursor, autorização administrativa ou migração de produção implementada.

## Testes

Gradle test continua sem banco e exclui @Tag("postgres"). catalogTest seleciona @Tag("catalog") com confirmação experimental. A suíte antiga postgresTest e seus 20 testes permanecem no código, sem redirecionamento para o novo esquema. Não executar ambas por engano com credenciais de outro ambiente.

CatalogPostgresTests inicia Spring completo, valida destino 5434 antes das asserções e usa HTTP/repositories/JPA reais. As escritas são limitadas a fixtures; transações de integridade sofrem rollback, e alterações comerciais/visitas próprias são restauradas em finally. O proprietário separado só é fornecido ao teste, nunca ao servidor runtime.

Logs, planos, hashes e números efetivamente executados pertencem ao relatório externo desta tarefa. Não considerar contagens históricas como nova execução. Não houve substituição do Angular, deploy ou acesso ao Neon.

## Busca textual

Ver [BUSCA-CATALOGO.md](BUSCA-CATALOGO.md): q, relevância, sugestões por faixas, página/agregações compartilhadas e facetas disjuntivas. A função de 05 e a estratégia armazenada de 07 são preservadas na tabela canônica pela série 10–14; não reaplicar scripts históricos.

## Detalhe ampliado

Ver [DETALHES-CATALOGO.md](DETALHES-CATALOGO.md). A descrição opcional introduzida em 09 é copiada integralmente para catalog.product. Não há inicialização automática ou nova geração de conteúdo. Confirme a migração canônica; não reaplicar 05/07/08/09.

Preços e condições demonstrativas: consulte [PRECOS-CONDICOES.md](PRECOS-CONDICOES.md). O preço de filtro/ordem continua o anunciado.

Carrinho de visitante: consulta limitada POST /api/catalog/cart/quote, persistência somente de IDs/quantidades e totais atuais calculados no backend. Ver CARRINHO.md. Não há checkout ou pedido.
