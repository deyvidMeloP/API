# Detalhe experimental por ID

GET /api/catalog/products/{id} conserva ProductCard, imagens ordenadas, classificações e atributos. Acrescenta description: string ou null, texto puro de até 20.000 caracteres, independente das especificações. Não há endpoint de escrita de descrição. O proprietário prepara conteúdo revisado; o runtime continua somente leitura. Nenhum texto comercial foi gerado para os produtos existentes.

## Preparação e reversão

A versão nova, quando o catálogo estiver habilitado, exige 09-product-description.sql aplicado explicitamente após as estruturas existentes. O script acrescenta apenas uma coluna nullable text com CHECK em catalog.product_metadata, sem copiar preço, estoque, visitas ou dados de public.product. Não há backfill, SQL init, extensão ou execução automática pelo Spring. Hibernate permanece validate. Não reaplicar 05, 07, 08 ou suas fixtures.

09 e seu rollback exigem kabum_test, loopback 127.0.0.1:5434 e cluster_name kabum_catalog_model_20261128; antes de qualquer SQL, confira também processo, diretório e system_identifier 7713353416774040604. Execute como proprietário separado, nunca como runtime ou contra Neon. 09 já está consolidada no laboratório autorizado; esta limpeza não reaplica nem reverte sua estrutura. Confirmar a coluna e o CHECK existentes antes de executar o catálogo.

Para reverter, encerre os clientes novos e volte o binário antes de executar 09-product-description-rollback.sql. DROP COLUMN usa RESTRICT e elimina descrições que existirem; exporte conteúdo aprovado e revise dependências antes de qualquer decisão futura. O rollback não remove 05/07/08, fabricantes, categorias, coleções, imagens ou contadores.

## Contratos preservados

O detalhe é composto no mesmo snapshot read-only REPEATABLE READ. A descrição faz uma leitura adicional por PK, sem adquirir produtos ou imagens integrais. A ordem de public.images continua definida pela view catalog.product_image; quando não há adicionais, a API usa a imagem principal, se existir. URLs repetidas permanecem identificáveis no DTO e a galeria as deduplica conservando a primeira ocorrência. Nenhuma nova política de prioridade foi inventada.

Relacionados conservam a categoria principal exata, produtos publicados, ancestrais visíveis, exclusão da origem e ordem visitas descendentes/ID. Não há comparação textual de fabricante/departamento. O POST incremental e atômico de visitas não mudou; GETs nunca incrementam.

Preço anunciado continua sendo o decimal aprovado: 149.95 com 10% resulta em 134.96. Prime, cartão, parcelamento, frete, vendedor, avaliações, garantias e administração comercial não foram definidos. O campo legado delivery é texto sem cadastro relacional ou garantia de qualidade e não foi promovido a vendedor no contrato.

## Migração física posterior

A tabela antiga tem preço Double, estoque, desconto, maker textual, delivery, imageurl, visitas e IDs de níveis fixos; não possui descrição. Esta coluna de metadados não antecipa sua substituição. A etapa definitiva deve revisar dinheiro NUMERIC/BigDecimal, identidade/códigos comerciais, nulabilidade, separação de conteúdo, imagem/ordem, cadastro de vendedor e integridade. Preservar IDs e visitas correntes; não transformar fixture em catálogo comercial.

## Comentários adicionados

Nenhum comentário adicionado.
