# Migração progressiva do catálogo e próximos consumidores

Nota de versão: este documento conserva o diagnóstico/procedimento e, quando houver, os resultados históricos do protótipo. A operação e o modelo físico atuais do clone próprio estão em [MODELO-FISICO.md](MODELO-FISICO.md). Não usar os destinos/rollbacks históricos para executar a proposta canônica, nem reaplicar 01–09.

## Expansão e compatibilidade

Section/Subsection viram nós de uma única árvore; Categories/ProductCategory legados representam facetas e viram definições/opções/valores, não níveis de navegação. Departments é classificação textual redundante a retirar após migrar consumidores. Product.scId/sbcId deixam de decidir o escopo; maker e grupos Marca convergem para fabricante por mapas explícitos, nunca por fuzzy matching. Brands preserva os dois logos até sua substituição. IDs de tabelas legadas pertencem a namespaces distintos.

O produto, suas visitas e imagens mantêm uma fonte física. Na transição, public.product/public.images são compartilhados pelas leituras antiga e nova. Não restaurar contadores de um backup antigo como rollback de UI. Endpoints legados e campos físicos continuam disponíveis; nenhuma tabela antiga foi apagada. Nova taxonomia não deve ser artificialmente achatada para reproduzir três níveis.

O staging legado da fixture é fictício, sem dump/conexão ao Neon. Os mapas revisados em experimental-fixtures.sql preservam os 12 IDs. Fabricante Fixture não tem alias e permanece NULL, sem inventar marca; sockets/núcleos/GHz/W/DDR são dados de teste declarados. O staging preserva o bruto. Antes de um destino real, inventariar esquema, órfãos, ciclos, campos inválidos, múltiplas principais, homônimos e conflitos maker/Marca. Dados sem resolução não são publicados automaticamente.

## Etapas de migração e rollback

1. Aprovar modelo/contratos e otimizações com as evidências desta etapa.
2. Inventariar o destino autorizado, sem assumir correspondência com fixtures. Preparar migração própria; scripts experimentais recusam o Neon.
3. Expandir o esquema sob proprietário separado, criar mapas/quarentena e manter escrituras administrativas congeladas ou journal transacional revisado.
4. Comparar IDs, imagens, visitas, estoques, preços e filtros. Inclusão de descendentes e preço anunciado são mudanças aprovadas, não regressões a ocultar.
5. Habilitar um consumidor por flag após aprovação. A API nova permanece desativada por padrão nesta entrega; produção é recusada até revisão de implantação/migração.
6. Migrar menu, filtros, detalhes, Home e Footer; medir uso do legado e só depois propor sua retirada.

Rollback de leitura: desligar o consumidor novo, conservar tabelas/GETs antigos e a tabela de visitas corrente. Após novas classificações/escritas que não caibam no legado, rollback exige journal/reconciliação. Não há down migration que transforme qualquer árvore em três níveis sem perda. Não apagar tabelas para simular rollback.

## Angular futuro

CatalogApiService usará API_ORIGIN, DTOs tipados e HttpParams com uma codificação. CatalogRouteAdapter será a fonte explícita de categoria/atributos/preços/ordenação/página na URL; preservar Voltar/Avançar e links compartilháveis. A persistência por query aprovada substitui gradualmente snapshots por três nomes, sem localStorage paralelo concorrente.

CatalogFilterStore manterá uma fonte de estado para desktop/mobile. CatalogPageContainer usará switchMap, catchError interno, takeUntilDestroyed e estados loading/error/empty. Produtos, total, limites e facetas virão de /api/catalog/products?includeFacets=true. Limpar remove critérios da URL, volta à primeira página e consulta; não apenas fecha o painel.

ProductFilter deixará de construir relações via SearchSection/resolveRouteSelection/groupCategoriesByParent/filterCatalogByCategories/applyCatalogFilters e arrays productCategory/section/subsection/categories/auxPcProduct/nameGroup. CategoryMenu e componentes EnumFacet/NumericFacet/ManufacturerFacet serão guiados pelos DTOs, sem IDs especiais ou um componente por categoria. Categorias e atributos novos não exigirão editar Angular.

Navbar, BannerPair e Footer compartilharão a árvore de categorias. Expansão e navegação do menu serão ações distintas; preservar breakpoint unificado, foco, teclado e teardown. Destaques/editoriais precisam de configuração própria, não categorias fictícias. Mais Procurados usará sort=visits_desc por escopo, preservando o layout/Swiper já corrigido.

ProductMain consultará detalhe/related por ID, sem baixar coleções completas nem usar dtName/dtCategory/maker para relacionados. Preservar fallback, estoque, imagens, zoom, ciclo de vida e exatamente um POST de visita por abertura válida. ApiKabum consumirá páginas de cards. KabumServiceService ficará como adaptador legado até o corte; não duplicar timers compartilhados nem a lógica centralizada de visitas.

Relacionados iniciais: principal exata, exclusão da origem, visitas desc/ID, padrão 8 e máximo 24. Não completar silenciosamente com placas para processadores ou só por fabricante. Regras futuras de compatibilidade técnica/editoriais exigem definição específica.

## Pendências separadas

Migração monetária para NUMERIC/BigDecimal; regras Prime/cartão e frete; obrigatoriedade de atributos por categoria; aliases legados ambíguos; leitores de tela/dispositivos físicos; duas limitações históricas de arraste por mouse em Mais Procurados; otimização da validação estrutural para grandes importações. Nada disso autoriza ampliar a presente implementação ou remover dados antigos.

## Auditoria versionável de staging

legacy-audit.sql preserva group_map, brand_option_map e audit_legacy do protótipo. Detecta caminhos inválidos, ciclos/órfãos, duplicações, conflito maker/Marca, fabricante sem alias, escopo incompatível e escalares inválidos nas fixtures. Executar como proprietário apenas no banco experimental. Não corrige os registros nem substitui o inventário autorizado de um destino real. As duas tabelas auxiliares são de migração, sem entidades ou exposição na API pública.

Política aprovada em 29/11/2026: cálculo decimal para o preço principal à vista. O Angular futuro exibirá advertisedPrice da API, sem recalcular o desconto. Preservar duas casas e a mesma regra na exibição, filtragem e ordenação; 149.95 com 10% resulta em 134.96. A migração física de Double para NUMERIC/BigDecimal permanece uma etapa separada.

## Expansão de busca experimental

05-text-search.sql acrescenta a função normalizadora usada por q; 06-text-search-indexes.sql oferece GIN opcional após revisão de pg_trgm. Não são executados automaticamente. Ver BUSCA-CATALOGO.md; produção continua sem autorização.
