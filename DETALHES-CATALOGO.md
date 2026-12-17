# Detalhe experimental por ID

GET /api/catalog/products/{id} conserva ProductCard, imagens ordenadas, classificações e atributos. Acrescenta description: string ou null, texto puro de até 20.000 caracteres, independente das especificações. Não há endpoint de escrita de descrição. O proprietário prepara conteúdo revisado; o runtime continua somente leitura. Nenhum texto comercial foi gerado para os produtos existentes.

## Preparação e reversão

A descrição nullable introduzida por 09 passa de product_metadata para catalog.product na série 10–14. Não reaplicar a expansão nem seu rollback ao clone migrado. O corte e a recuperação atuais estão em MODELO-FISICO.md; a recuperação preserva conteúdo e visitas correntes e recusa dados que não couberem no formato anterior. Hibernate validate e SQL init never permanecem ativos.

## Contratos preservados

O detalhe é composto no mesmo snapshot read-only REPEATABLE READ. A descrição faz uma leitura adicional por PK, sem adquirir produtos ou imagens integrais. As imagens ficam fisicamente em catalog.product_image; as adicionais preservam IDs e ordem anteriores. quando não há adicionais, a API usa a imagem principal, se existir. URLs repetidas permanecem identificáveis no DTO e a galeria as deduplica conservando a primeira ocorrência. Nenhuma nova política de prioridade foi inventada.

Relacionados conservam a categoria principal exata, produtos publicados, ancestrais visíveis, exclusão da origem e ordem visitas descendentes/ID. Não há comparação textual de fabricante/departamento. O POST incremental e atômico de visitas não mudou; GETs nunca incrementam.

Preço anunciado continua sendo o decimal aprovado: 149.95 com 10% resulta em 134.96. Prime, cartão, parcelamento, frete, vendedor, avaliações, garantias e administração comercial não foram definidos. O campo legado delivery é texto sem cadastro relacional ou garantia de qualidade e não foi promovido a vendedor no contrato.

## Modelo físico e pendências

A migração técnica para produto/imagens canônicos e NUMERIC/BigDecimal está implementada na proposta isolada. Descrição e imagens são preservadas. Ver MODELO-FISICO.md. A disponibilização externa, cadastro comercial, administração, Prime/cartão/frete/compra e povoamento amplo continuam separados.

## Comentários adicionados

Nenhum comentário adicionado.
