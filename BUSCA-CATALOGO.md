# Busca textual experimental

## Contrato e significado

GET /api/catalog/products aceita q; GET /api/catalog/products/suggestions aceita somente q e limit (padrão 6, de 1 a 8) e retorna ProductCard[]. As sugestões compartilham elegibilidade, correspondência e faixas de relevância, mas usam consultas próprias de IDs; não passam pelas agregações ou classificações de atributos. includeFacets=false na página ainda calcula total e limites, por isso não é o contrato de autocomplete.

O texto é normalizado em NFKC, aparado e tem espaços consecutivos reduzidos. A apresentação conserva caixa e acentos. Limites: 512 unidades UTF-16 antes da normalização, 120 pontos Unicode depois e oito termos separados por espaço. Controles, formatação invisível e surrogates isolados são recusados; espaços normais/tabulações/quebras são normalizados. Vazio equivale a ausência; sugestões exigem dois pontos Unicode. Parâmetros escalares repetidos e desconhecidos continuam recusados.

A comparação SQL usa NFKD, remove marcas U+0300–U+036F e converte para minúsculas. Isso atende aos acentos portugueses, não promete transliteração universal ou equivalência linguística para todos os idiomas. Cada termo é obrigatório e pode estar no nome ou no fabricante; correspondência parcial literal, em qualquer posição. Exemplo: Processador Aurora exige os dois termos, mesmo em campos distintos. %, _, !, aspas, barras, +, 東京 e emoji são literais; não existe sintaxe de consulta, OR, stemming, stopwords, correção aproximada ou expansão de sinônimos. Todos os valores são parâmetros vinculados; somente a quantidade limitada de predicados e o sort de whitelist mudam o SQL.

Com q, o padrão é relevance: nome inteiro exato, prefixo, frase em qualquer posição, todos os termos no nome, fabricante/combinação. Dentro de cada faixa, ID crescente. Visitas não participam. Sem q o padrão permanece id. price_asc, price_desc, visits_desc e id continuam explícitos. relevance sem q é inválido. A URL omite o sort padrão contextual; q+sort=id permanece explícito.

## Filtros e facetas

O texto restringe base antes de qualquer agregação e nunca é removido pelas contagens disjuntivas. OU dentro de grupo e E entre grupos, disponibilidade, descendentes, fabricantes e preço anunciado decimal permanecem. Pesquisa global com q oferece fabricante/preço/disponibilidade; atributos técnicos exigem refinar por categoria. Isso evita a união incoerente de facetas técnicas de categorias distintas. q global com seleção técnica explícita é recusado, não ignorado. Sem q, o contrato global anterior permanece.

## Estratégia e implantação local

LIKE/ILIKE simples não resolvem acentos sozinhos. A função imutável de normalização + LIKE escapado preserva modelos e pontuação. pg_trgm é uma aceleração opcional por GIN para substrings seletivas; termos curtos e muito amplos ainda podem exigir varredura. Full-text search foi considerado, mas tokenização, stemming e consulta por lexemas/prefixos não reproduzem a substring literal de modelos/pontuação escolhida. Não há Elasticsearch nem extensão obrigatória para a correção funcional.

O modelo físico e a sequência atuais estão em MODELO-FISICO.md. No clone migrado, search_name e seu B-tree pertencem a catalog.product; fabricante permanece em catalog.manufacturer. A função de 05-text-search.sql continua sendo a definição da normalização; não reaplicar esse script em bancos que já a possuem. 07 descreve a expansão histórica sobre a fonte antiga. Não reaplicá-la ao clone canônico; a série nova transfere essa estratégia. O script acrescenta somente search_name gerado e armazenado em public.product e catalog.manufacturer, mais dois índices B-tree com text_pattern_ops e desempate por ID. Não mantém outra cópia de produto, preço ou relação comercial. O PostgreSQL atualiza a coluna derivada na mesma escrita do nome; valores diretos são recusados. Não existe dual-write Java/Angular.

07 é não idempotente e não roda no Spring: verificar colunas/índices ausentes, dependências, privilégios, espaço e janela de bloqueio antes de aplicá-lo. ADD COLUMN gerado reescreve a tabela; CREATE INDEX comum bloqueia escritas e mantém a transação aberta. lock_timeout de cinco segundos limita a espera pela trava, não a duração total da operação. A proposta serve ao laboratório, não constitui migração online de produção. Hibernate validate, SQL init never e privilégios runtime restritos permanecem.

A reversão descrita a seguir pertence ao protótipo 07, não ao clone canônico. Para este, usar a recuperação 13 e as condições de MODELO-FISICO.md. No protótipo: primeiro voltar o binário para a versão anterior; remover apenas índices opcionais próprios que dependam de search_name, se existirem; aplicar explicitamente 07-search-storage-rollback.sql. Ele usa RESTRICT, sem CASCADE, e não remove a função de 05 nem dados comerciais. Reaplicação exige inspeção, nunca um IF NOT EXISTS que esconda uma definição incompatível. Alterar o corpo de search_normalize não reescreve valores armazenados automaticamente: exige recomputação/recriação revisada das colunas e índices, com nova prova de equivalência. Collation, versão Unicode e normalização não devem mudar implicitamente.

06-text-search-indexes.sql continua sendo a alternativa histórica de índices de expressão, não um pré-requisito do caminho armazenado. pg_trgm não é obrigatório. GIN/GiST sobre search_name foram medidos somente em clones; seletividade, tamanho e planos preparados determinaram resultados diferentes. Nenhuma extensão é instalada pela aplicação. Uma estrutura auxiliar ou coluna mantida por trigger exigiria mais sincronização e privilégios, sem benefício comprovado frente à coluna gerada neste experimento.

Referências: [pg_trgm PostgreSQL 16](https://www.postgresql.org/docs/16/pgtrgm.html), [parsers FTS](https://www.postgresql.org/docs/16/textsearch-parsers.html), [controles FTS](https://www.postgresql.org/docs/16/textsearch-controls.html). Medições e planos desta tarefa ficam no relatório externo; laboratório não é capacidade comercial.

## Execução das consultas

Um CatalogSearchQuery pertence somente à requisição. Resolve os IDs visíveis/do contexto uma vez e normaliza o texto e seus termos uma vez no PostgreSQL. A busca de fabricantes produz arrays de IDs por termo, sem multiplicar produtos ou fazer uma normalização do fabricante por candidato. Todo valor continua vinculado; fragmentos estruturais vêm do código e do sort validado. Não há cache global de resultados.

Sugestões percorrem faixas disjuntas na ordem exato, prefixo, frase, termos no nome, fabricante/combinação. Cada faixa ordena por ID e usa somente o número de vagas restantes; a próxima só é consultada se necessário. Faixas matematicamente vazias são omitidas. O LIMIT nunca corta candidatos de uma faixa superior para favorecer uma inferior. Ao final são hidratados no máximo oito cards. Não há OFFSET, total, preço calculado para candidatos descartados ou leitura de atributos nesse caminho.

A página usa candidatos materializados uma vez, compartilhados por seleção dos IDs, total, limites e facetas disjuntivas na mesma instrução SQL. CTEs de atributos selecionados só existem quando há seleções. A hidratação lê somente os IDs da página em uma segunda consulta, na ordem já determinada. O endpoint de facetas isolado conserva sua agregação. Metadados, candidatos, sugestões e hidratação permanecem no mesmo snapshot REPEATABLE READ do serviço; não há tabela temporária, resultado global mutável ou cache entre usuários.

O preço anunciado é lido diretamente da coluna gerada de catalog.product; candidatos e hidratação não repetem a fórmula. Totais, limites e facetas são exatos, portanto uma consulta ampla ainda precisa processar o conjunto correspondente. Sem facetas não significa sem total ou limites.

Planos customizados e genéricos foram comparados: explicitar um intervalo binário de prefixo piorou um plano genérico e foi rejeitado. Permanece LIKE parametrizado; não há alteração global de plan_cache_mode, work_mem, prepareThreshold ou configuração PostgreSQL para favorecer o benchmark. Cancelar HTTP não garante interromper o SQL já iniciado.

## Angular

A URL q é a única fonte dos critérios aplicados. O campo da Navbar é rascunho, usa debounce de 300ms, cancela imediatamente a consulta anterior e não baixa coleções integrais. Enter pesquisa; setas escolhem uma sugestão; Enter ativa o ID escolhido; Escape/Tab/clique fora fecham. Home/End movimentam a opção ativa; sem opção, conservam edição. A escuta externa é um HostListener Angular, liberado com o componente. Cancelar não garante interromper SQL já iniciado. Erros permitem pesquisar o catálogo ou tentar sugestões novamente pela seta.

A árvore lateral e os breadcrumbs refinam conservando q e reiniciando critérios incompatíveis. Navegar para departamento pelo menu da Navbar inicia nova consulta, removendo q. Limpar filtros conserva q; Remover pesquisa remove somente q, converte relevance em id e volta à página zero. Filtros novos também voltam à página zero. Histórico, recarga e retorno de detalhes derivam da URL; sem storage/snapshot paralelo. A pesquisa de categorias continua separada no diálogo. Sugestões não incrementam visitas; uma tentativa após detalhe válido continua no componente de detalhe, sem retries.

Home, Navbar e detalhe usam somente a busca nova em development e experimental. O frontend legado foi retirado da proposta local; production permanece bloqueada sem HTTP ou fallback.

A consulta seleciona e ordena IDs antes de montar os cards, com LIMIT/OFFSET nessa fronteira. Totais e facetas continuam completos. Escopos de categorias, fabricantes e IDs de facetas são arrays JDBC tipados, evitando interpretar uma representação textual a cada linha. Esses ajustes preservam a ordenação e a elegibilidade, inclusive sem q.

Enviar uma pesquisa pela Navbar inicia resultados globais com página zero; os controles da página permitem refiná-la. A categoria lateral conserva q, enquanto o menu de departamentos inicia uma nova consulta. Não existe promessa de latência constante para termos muito amplos; índices de trigramas não eliminam o custo de contar/agregar todos os candidatos.

## Comentários adicionados

Nenhum comentário adicionado.
