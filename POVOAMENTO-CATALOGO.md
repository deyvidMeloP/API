# Catálogo povoado para avaliação local

Esta carga acrescenta 1.000 produtos fictícios ao modelo físico canônico, preservando os 12 produtos anteriores. O destino exclusivo é kabum_populated_20261217, clone de kabum_commercial_20261217 no cluster identificado 7713353416774040604, 127.0.0.1:5434, cluster_name kabum_catalog_model_20261128. Não aplicar no banco de origem nem reaplicar migrações 05–15.

São 21 famílias, 21 categorias novas e oito fabricantes novos. Distribuição: Hardware 624; Computadores 120; Monitores 80; Periféricos 136; Redes 40. Há 965 produtos novos publicados e 35 não publicados. Estoques: 898 positivos, 74 zerados e 28 desconhecidos, incluindo os não publicados. Todos começam com zero visitas. Os contadores dos produtos anteriores são preservados.

Os nomes combinam modelos fictícios e diferenças técnicas reais dentro da definição do conjunto: capacidades, frequência, memória, interface, resolução, potência e configuração. Não se atribuem especificações a modelos comerciais reais. Descrições são texto puro. SKU e slug são únicos. O anunciado gerado no banco e a política global de Pix/cartão permanecem inalterados.

## Conteúdo e aplicação

O diretório demo/catalog-population-20261217 contém records.json, products-manifest.json, manifest.json, payload.sql, load.sql, verify.sql e recover.sql. O payload é compartilhado pelos scripts, que devem permanecer juntos. Estes arquivos não ficam em resources e não são executados pelo Spring ou incorporados ao catálogo frontend.

Depois de conferir processo, executável, diretório, listener e identidade SQL, como catalog_lab_owner, no destino exato e sem outros clientes de escrita, executar psql -X --no-password --set=ON_ERROR_STOP=1 -h 127.0.0.1 -p 5434 -U catalog_lab_owner -d kabum_populated_20261217 -f load.sql. Credenciais somente em ambiente privado, nunca no comando ou em arquivos versionados. O script verifica identidade e proprietário, bloqueia a escrita estrutural, importa os registros, classifica antes de publicar e compara os conjuntos por chave e conteúdo. Repetição é recusada antes das escritas; não há upsert silencioso.

Os IDs são explícitos e reservados no manifesto. Sequências somente avançam acima dos registros já existentes; não são reinicializadas. Nenhuma tabela, coluna, função, índice ou permissão de runtime comercial foi criada ou alterada. A guarda Java admite o novo nome somente quando explicitamente selecionado; o padrão físico anterior permanece.

As duas coleções editoriais existentes recebem doze seleções novas de famílias diferentes. Os dezesseis vínculos anteriores permanecem, com suas posições deslocadas em +100, conservando a ordem. Seus valores originais estão no manifesto e são restaurados na recuperação. A vitrine de mais visitados continua usando contadores reais; não se fabricou tráfego para promover a carga.

## Conferência e recuperação

Executar verify.sql com a mesma identidade/proprietário. A verificação estrita compara os campos inseridos, inclusive visitas iniciais zero. Depois de navegação real, é esperado que visitas tenham mudado: não ignorar essa diferença e não sobrescrever contadores automaticamente.

recover.sql remove somente os registros e vínculos identificados da carga e devolve as posições editoriais anteriores. Antes de qualquer remoção, recusa mudanças de conteúdo, novos vínculos ou visitas posteriores. Se houver visitas novas, preserva tudo e exige reconciliação/backup corrente pelo responsável; não apaga nem repõe esses incrementos por um snapshot antigo. Não usa DROP CASCADE, exclusões amplas ou retorno de sequências.

A recuperação foi executada no clone durante a preparação. O ensaio final ocorre dentro de transação revertida, comparando os 35 conjuntos originais. Também há prova de incremento posterior que causa recusa de recuperação e permanece persistido até a restauração exclusiva desse incremento de teste. O clone final continua povoado para revisão.

## Imagens

São 21 renders principais compartilhados por famílias visualmente equivalentes e quatro recortes do mesmo render para doze galerias representativas: 25 arquivos WebP únicos, aproximadamente 1,4 MB. Não há cópias por SKU, imagens remotas ou banners nos produtos novos. Os doze produtos antigos conservam seus recursos e campos anteriores. O inventário e os PNGs originais estão preservados na execução. Nenhuma geração adicional foi feita após a mudança de estratégia solicitada.

Os headsets usam USB, variando transdutor, impedância e comprimento de cabo. Webcams usam USB-A, variando resolução, taxa de quadros e foco. Essas escolhas conservam coerência com os conectores visíveis sem gerar outras imagens. Os recortes não são apresentados como ângulos diferentes nem como outros produtos.

## Testes

map-images.cjs confere deterministicamente as 1.000 associações por família e seleciona as três primeiras variantes publicadas com estoque positivo das quatro famílias com galeria. Sem argumento, apenas confere; com caminho de saída, grava o mapa em JSON. Não chama IA nem duplica assets.

population.test.cjs verifica identidades, conteúdo, aplicabilidade, atributos, arquivos e hashes. Executar com node --test, fornecendo KABUM_POPULATION_ASSET_ROOT para frontend/src/assets/catalog-population. Os casos inválidos ficam em invalid-fixtures/ e devem falhar dentro de transações próprias; não compõem a carga válida.

Os testes PostgreSQL anteriores pertinentes foram executados no clone ainda com os doze produtos de baseline. Suas expectativas de contagem não são reaplicadas indiscriminadamente ao catálogo povoado. Os testes históricos de migração e da porta 5433 permanecem fora do destino autorizado. O runtime continua somente SELECT e EXECUTE incremental.

## Comentários adicionados

Nenhum comentário adicionado.
