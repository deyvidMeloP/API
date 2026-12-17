# Vitrines da Home experimental

Leitura opt-in do catálogo existente, com os mesmos perfis, flags e restrições de banco. Não habilita produção nem SQL init. A função de normalização 05 e a estratégia de busca armazenada 07 são preservadas. O armazenamento atual é o de MODELO-FISICO.md: produtos, imagens e FKs canônicos, sem acesso às tabelas físicas antigas.

## Contratos

- `GET /api/catalog/showcases/{key}?limit=12&categoryId=100`: limite de 1 a 24; categoria opcional, positiva, visível, incluindo descendentes. Retorna `Showcase` com key, title, selection, categoryId, limit e products. Sem total, limites de preço ou facetas. Parâmetros desconhecidos ou repetidos são 400; categoria invisível e coleção ausente/inativa são 404.
- `most-visited` é reservado: selection `visits_desc`, visitas nulas como zero, desempate por ID. Não significa busca, desconto ou curadoria.
- Outras chaves consultam coleções editoriais ativas, ordenadas por display_order e ID. A seleção por categoria intersecta essa ordem, sem reclassificar produtos por texto.
- `GET /api/catalog/manufacturers?limit=12`: de 1 a 24 fabricantes relacionais com produto elegível; ordem por nome e ID. Retorna os DTOs Manufacturer já existentes. Não baixa produtos para deduplicar fabricantes.

Produtos precisam estar publicados e possuir categoria principal com todos os ancestrais visíveis. A consulta seleciona IDs com LIMIT antes de reutilizar a hidratação de ProductCard. Preços decimais, imagens, fabricante e disponibilidade mantêm o contrato atual. Cada operação usa uma transação read-only REPEATABLE READ; não há cache de resultados nem nova tentativa de POST.

## Armazenamento editorial

`08-editorial-collections.sql` cria somente duas tabelas: coleção (chave, título e ativo) e associação a produto (ID e ordem). FKs impedem órfãos; a ordem é única por coleção. O runtime recebe apenas SELECT. O script exige o cluster experimental conhecido em 5434/kabum_test, usa transação e lock_timeout, e não é executado pelo Spring. Não é idempotente: inspecione o destino e aplique uma única vez por preparação autorizada.

`08-editorial-collections-rollback.sql` remove somente essas duas tabelas com RESTRICT; exige a mesma identidade e falha se houver dependências posteriores. Não usa CASCADE, não desfaz 05/07 e elimina a curadoria que existir nessas tabelas. Requer decisão explícita antes de uso fora da validação temporária.

`src/test/resources/catalog/home-editorial-fixtures.sql` contém exclusivamente seleções demonstrativas por IDs, aprovadas para os títulos #SEGUE A CALL e DESTAQUE NINJA. Não é catálogo comercial nem decisão de descontos/prazos. Execute somente em um laboratório preparado, nunca automaticamente ao iniciar a aplicação. Os testes CatalogHomePostgresTests pressupõem 08 e essas fixtures; não sobrescrevem dados comerciais.

Os formatos HTTP de visita, pesquisa, facetas e relacionados são preservados. O contador amplia a capacidade para BIGINT seguro no cliente, e as entidades de compatibilidade leem views. A função 05, colunas/índices 07 e extensões opcionais não são reinstalados por esta proposta. Uma futura disponibilização exige revisão de conteúdo editorial, estratégia de migração e autorização próprias.
