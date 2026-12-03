# Busca textual experimental

## Contrato e significado

GET /api/catalog/products aceita q; GET /api/catalog/products/suggestions aceita somente q e limit (padrão 6, de 1 a 8) e retorna ProductCard[]. A segunda leitura reutiliza candidatos, elegibilidade e relevância do repositório, mas não calcula totais, limites de preço ou facetas. includeFacets=false na página ainda calcula total e limites, por isso não é o contrato de autocomplete.

O texto é normalizado em NFKC, aparado e tem espaços consecutivos reduzidos. A apresentação conserva caixa e acentos. Limites: 512 unidades UTF-16 antes da normalização, 120 pontos Unicode depois e oito termos separados por espaço. Controles, formatação invisível e surrogates isolados são recusados; espaços normais/tabulações/quebras são normalizados. Vazio equivale a ausência; sugestões exigem dois pontos Unicode. Parâmetros escalares repetidos e desconhecidos continuam recusados.

A comparação SQL usa NFKD, remove marcas U+0300–U+036F e converte para minúsculas. Isso atende aos acentos portugueses, não promete transliteração universal ou equivalência linguística para todos os idiomas. Cada termo é obrigatório e pode estar no nome ou no fabricante; correspondência parcial literal, em qualquer posição. Exemplo: Processador Aurora exige os dois termos, mesmo em campos distintos. %, _, !, aspas, barras, +, 東京 e emoji são literais; não existe sintaxe de consulta, OR, stemming, stopwords, correção aproximada ou expansão de sinônimos. Todos os valores são parâmetros vinculados; somente a quantidade limitada de predicados e o sort de whitelist mudam o SQL.

Com q, o padrão é relevance: nome inteiro exato, prefixo, frase em qualquer posição, todos os termos no nome, fabricante/combinação. Dentro de cada faixa, ID crescente. Visitas não participam. Sem q o padrão permanece id. price_asc, price_desc, visits_desc e id continuam explícitos. relevance sem q é inválido. A URL omite o sort padrão contextual; q+sort=id permanece explícito.

## Filtros e facetas

O texto restringe base antes de qualquer agregação e nunca é removido pelas contagens disjuntivas. OU dentro de grupo e E entre grupos, disponibilidade, descendentes, fabricantes e preço anunciado decimal permanecem. Pesquisa global com q oferece fabricante/preço/disponibilidade; atributos técnicos exigem refinar por categoria. Isso evita a união incoerente de facetas técnicas de categorias distintas. q global com seleção técnica explícita é recusado, não ignorado. Sem q, o contrato global anterior permanece.

## Estratégia e implantação local

LIKE/ILIKE simples não resolvem acentos sozinhos. A função imutável de normalização + LIKE escapado preserva modelos e pontuação. pg_trgm é uma aceleração opcional por GIN para substrings seletivas; termos curtos e muito amplos ainda podem exigir varredura. Full-text search foi considerado, mas tokenização, stemming e consulta por lexemas/prefixos não reproduzem a substring literal de modelos/pontuação escolhida. Não há Elasticsearch nem extensão obrigatória para a correção funcional.

Aplicar explicitamente 05-text-search.sql após a expansão já existente, como proprietário no laboratório 5434 confirmado. Ela cria somente catalog.search_normalize; não é SQL init nem migração de produção. 06-text-search-indexes.sql é opcional e exige pg_trgm previamente revisado/instalado em public. Não instala extensões automaticamente. Os scripts recusam outros clusters/destinos. Verificar disponibilidade, privilégios, espaço, custo de criação e manutenção dos índices antes de qualquer proposta futura. Alterar a função normalizadora exige reconstruir seus índices de expressão. Não alterar a collation/semântica sem revalidar resultados.

Referências: [pg_trgm PostgreSQL 16](https://www.postgresql.org/docs/16/pgtrgm.html), [parsers FTS](https://www.postgresql.org/docs/16/textsearch-parsers.html), [controles FTS](https://www.postgresql.org/docs/16/textsearch-controls.html). Medições e planos desta tarefa ficam no relatório externo; laboratório não é capacidade comercial.

## Angular

A URL q é a única fonte dos critérios aplicados. O campo da Navbar é rascunho, usa debounce de 300ms, cancela imediatamente a consulta anterior e não baixa coleções integrais. Enter pesquisa; setas escolhem uma sugestão; Enter ativa o ID escolhido; Escape/Tab/clique fora fecham. Home/End movimentam a opção ativa; sem opção, conservam edição. A escuta externa é um HostListener Angular, liberado com o componente. Cancelar não garante interromper SQL já iniciado. Erros permitem pesquisar o catálogo ou tentar sugestões novamente pela seta.

A árvore lateral e os breadcrumbs refinam conservando q e reiniciando critérios incompatíveis. Navegar para departamento pelo menu da Navbar inicia nova consulta, removendo q. Limpar filtros conserva q; Remover pesquisa remove somente q, converte relevance em id e volta à página zero. Filtros novos também voltam à página zero. Histórico, recarga e retorno de detalhes derivam da URL; sem storage/snapshot paralelo. A pesquisa de categorias continua separada no diálogo. Sugestões não incrementam visitas; uma tentativa após detalhe válido continua no componente de detalhe, sem retries.

A Home e sua Navbar legada não foram reconstruídas. Integrar o novo cabeçalho à Home experimental requer migrar seus consumidores de cores/comandos e preservar a busca/atalhos; é proposta futura separada. Builds normais e production continuam sem API experimental, sem fallback entre arquiteturas.

A consulta seleciona e ordena IDs antes de montar os cards, com LIMIT/OFFSET nessa fronteira. Totais e facetas continuam completos. Escopos de categorias, fabricantes e IDs de facetas são arrays JDBC tipados, evitando interpretar uma representação textual a cada linha. Esses ajustes preservam a ordenação e a elegibilidade, inclusive sem q.

Enviar uma pesquisa pela Navbar inicia resultados globais com página zero; os controles da página permitem refiná-la. A categoria lateral conserva q, enquanto o menu de departamentos inicia uma nova consulta. Não existe promessa de latência constante para termos muito amplos; índices de trigramas não eliminam o custo de contar/agregar todos os candidatos.

## Comentários adicionados

Nenhum comentário adicionado.
