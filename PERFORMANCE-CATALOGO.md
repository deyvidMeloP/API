# Desempenho SQL do catálogo experimental

Nota de versão: este documento conserva o diagnóstico/procedimento e, quando houver, os resultados históricos do protótipo. A operação e o modelo físico atuais do clone próprio estão em [MODELO-FISICO.md](MODELO-FISICO.md). Não usar os destinos/rollbacks históricos para executar a proposta canônica, nem reaplicar 01–09.

PostgreSQL 16.2 em Windows, CPU Intel(R) Core(TM) i5-10300H CPU @ 2.50GHz, 4 núcleos/8 threads; RAM 7.9 GiB. shared_buffers=64MB, work_mem=4MB. Dados fictícios: 100012 produtos, árvore de 60 níveis e classificação secundária sobreposta. Não é catálogo nem carga comercial.

## Método

EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON), sem forçar índices ou seqscan. Uma execução de aquecimento e 12 medidas por cenário/estratégia. Mediana aritmética dos dois valores centrais; p95 por nearest-rank, portanto o maior valor nesta amostra pequena. Cache quente, sem reinicialização controlada do cache do sistema operacional. Sem carga de aplicação concorrente na medição final; processos de fundo do Windows não foram controlados. Não são latências HTTP.

## Faceta isolada: comparação com o protótipo

Mesmo banco original do laboratório e mesmos dados, preservando todos os IDs e contagens. O alias de preço base isola a alteração do algoritmo; o preço anunciado é validado separadamente no modelo final. A resolução da árvore é externa à query nova e deve ser somada ao custo da chamada.

| Cenário | Referência mediana/p95 ms | Nova mediana/p95 ms |
|---|---:|---:|
| broad | 588.655 / 662.345 | 336.781 / 352.477 |
| cpu | 269.855 / 312.767 | 159.776 / 190.826 |
| one-group | 345.974 / 362.858 | 208.789 / 216.274 |
| two-groups | 345.834 / 369.127 | 254.599 / 309.968 |
| number | 318.211 / 323.299 | 329.796 / 344.803 |
| deep-empty | 99.669 / 149.497 | 44.802 / 48.070 |

A consulta que antes ficava próxima de 345 ms passou de 345.974 para 208.789 ms nesta repetição. Há regressão localizada no cenário numérico da faceta isolada: não se afirma melhora universal.

## Painel completo no esquema compartilhado

Ambos usam a mesma base final, as mesmas seleções e o mesmo significado das facetas. A versão inicial resolve caminhos dentro da consulta e usa LEFT JOINs de valores/COUNT DISTINCT. A final resolve IDs de escopo uma vez, materializa candidatos estreitos, agrega valores a partir deles e junta depois as opções com zero. PKs e principal única tornam DISTINCT redundante. A semântica foi comparada integralmente com oráculo independente, incluindo preços, todos os IDs e cada contagem/limite.

| Cenário | Inicial mediana/p95 ms | Final mediana/p95 ms | IDs resultantes |
|---|---:|---:|---:|
| broad | 1604.856 / 1818.673 | 853.745 / 882.997 | 75009 |
| cpu | 719.132 / 828.726 | 343.620 / 366.605 | 25007 |
| one-group | 695.181 / 748.787 | 371.339 / 411.447 | 8335 |
| two-groups | 724.300 / 904.024 | 401.700 / 442.756 | 4168 |
| number | 934.560 / 1247.546 | 500.852 / 518.693 | 16668 |
| selective | 756.833 / 836.552 | 421.022 / 461.502 | 0 |
| ram | 732.142 / 971.718 | 441.740 / 522.981 | 12500 |
| deep | 265.645 / 278.329 | 98.838 / 120.483 | 1 |

A resolução recursiva de contexto custa adicionalmente cerca de 1.796–1.946 ms de mediana neste ambiente; p95 até 3.224 ms. Cada consulta preparada resolve seu contexto no mesmo snapshot transacional. A agregação não inclui a consulta da página, validação, mapeamento, rede ou serialização. Não comparar diretamente um painel inteiro com a única faceta de 345 ms.

A tentativa de montar um painel com funções PL/pgSQL de referência repetidas foi cancelada por demora e permanece evidência não aprovada; não há p95 finito atribuído a ela. A comparação anterior/final da tabela acima usa as duas estratégias nativas completas efetivamente medidas, não essa tentativa.

## Índices, limites e reprodução

Planos completos e contadores de buffers ficam nos artefatos externos da execução. As consultas utilizam as PKs, category_products_idx e índices de atributos conforme seletividade. A expressão de preço anunciado e o índice de visitas estão declarados para as ordenações; não se afirma que todos sejam escolhidos em toda consulta. A seleção de índices é decisão do planner, sem hints.

A carga reproduzível está em src/test/resources/catalog/synthetic-products.sql e exige clone novo de 12 produtos no banco kabum_catalog_perf da porta 5434. Os candidatos/agregações são exatamente src/main/resources/catalog/candidates.sql e facets.sql. Resolver visibleCategories/scopeCategories por category_path e executar no mesmo snapshot, com parâmetros. Não concatenar valores do cliente.

Sem cache/materialized view de contagens. Ainda há custo linear em escopos amplos e múltiplos grupos. Não há SLA, teste HTTP de carga, cache frio controlado, escritores comerciais concorrentes ou garantia de escalabilidade. O validador global de escrita continua seriando administração; otimizar subgrafos em tarefa própria se medições de importação exigirem.

A representação final mantém somente IDs reais de atributos e predicados booleanos de preço/fabricante. Opções são ordenadas por display_order/ID. As baterias finais foram sequenciais; resultados de tentativas sobrepostas continuam separados como evidências não utilizadas na comparação final.
