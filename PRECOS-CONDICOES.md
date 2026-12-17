# Preços e condições de pagamento demonstrativos

## Definição e precedência

O preço base persistido continua NUMERIC(18,6). É a origem da fórmula aprovada; não representa preço histórico de venda comprovado. O percentual persistido continua NUMERIC(9,6), nullable. O preço anunciado é a coluna gerada NUMERIC(18,2): round(base_price * (1 - coalesce(discount_percent,0)/100),2). Nenhuma condição reaplica esse percentual.

O anunciado permanece o preço principal de Home, cards, catálogo, sugestões, relacionados e detalhe. Filtros, limites, facetas e ordenação continuam usando advertised_price. O identificador HTTP legado ADVERTISED_CASH é mantido por compatibilidade e significa o anunciado do catálogo; não garante Pix, checkout ou um benefício de pagamento. O preço alternativo Pix não muda os resultados dos filtros.

A referência exibida é o preço base arredondado para duas casas HALF_UP. Só é enviada para comparação quando estritamente maior que o anunciado. Não há promessa de preço anterior praticado. O percentual mostrado junto à referência é calculado sobre esses dois valores efetivamente exibidos, arredondado HALF_UP a duas casas, sem usar cegamente o percentual de origem. Nenhum preço riscado é inventado para uma comparação igual/maior.

## Configuração global demonstrativa

Na ausência de política comercial anterior, foram adotados explicitamente: Pix habilitado, redução adicional de 5% sobre o anunciado já arredondado; cartão habilitado pelo anunciado, até 10 parcelas, mínimo de R$ 5,00 em cada parcela de planos com duas ou mais parcelas. Uma parcela à vista no cartão é permitida abaixo desse mínimo. As condições são simulação para portfólio, não ofertas reais.

Propriedades: kabum.catalog.payment.pix-enabled=true; card-enabled=true; pix-discount-percent=5; max-installments=10; minimum-installment=5.00, todas sob o mesmo prefixo kabum.catalog.payment. Alterações exigem reiniciar o backend; não há endpoint administrativo ou cache dinâmico. A configuração é imutável e única para toda a aplicação, sem duplicação de registros por produto ou exceções por produto.

Validação de inicialização: percentual entre zero inclusive e cem exclusivo, até seis casas significativas decimais; máximo de parcelas inteiro de 1 a 12; mínimo positivo, menor que 10^12 e com até duas casas. Booleanos e números inválidos recusam a inicialização. Não há juros, taxa, acúmulo de campanhas, cupom ou Prime.

## Pix e centavos

Pix = round(anunciado * (1 - percentual_Pix/100),2), com BigDecimal e HALF_UP, uma única vez após o anunciado. A redução efetiva informada compara o total Pix arredondado com o anunciado, também HALF_UP a duas casas; pode ser zero em preços muito pequenos. Um total Pix arredondado para zero não é oferecido como pagamento.

Exemplo: base 149.95 com 10% gera anunciado 134.96; Pix de demonstração gera 128.21; cartão totaliza 134.96. O desconto de catálogo não é aplicado novamente sobre 134.96.

## Parcelamento exato

O total do cartão é convertido em centavos inteiros, sem double. Para cada quantidade n permitida, quociente = total_centavos / n e resto = total_centavos % n. As primeiras resto parcelas recebem quociente+1 centavos e as restantes recebem quociente. Os grupos são enviados em ordem e a soma é exatamente o total. Se a menor parcela ficar abaixo do mínimo, o plano não é enviado. Não existe ajuste oculto no último pagamento.

134.96 em dez parcelas: seis de 13.50 e quatro de 13.49. A interface mostra ambos os grupos. Não anuncia dez parcelas iguais a 13.50. A escolha local do plano somente seleciona um objeto recebido, sem recalcular valores, escrever no banco ou incrementar visitas.

## Disponibilidade e contrato

ProductCard recebe o campo aditivo commercial, compartilhado por todos os endpoints que retornam cards. Campos anteriores continuam. commercial inclui demonstrative=true, status, referencePrice/discountPercent nullable, Pix nullable e cartão nullable com total e lista limitada de planos/grupos. Valores monetários são strings BRL com duas casas; o percentual também é string decimal.

AVAILABLE exige preço positivo, estoque positivo conhecido e ao menos uma condição. NO_PRICE conserva preço ausente; ZERO_PRICE conserva zero, sem anunciar pagamento gratuito; OUT_OF_STOCK e UNKNOWN_STOCK distinguem estoque zero e não informado. DISABLED indica nenhuma condição disponível por configuração ou arredondamento. Estados indisponíveis não enviam Pix/cartão. O anunciado pode continuar visível mesmo sem condição disponível. Publicação e elegibilidade do produto continuam nas consultas existentes.

A API calcula tudo na hidratação dos IDs já selecionados, sem consulta extra, alteração do SQL de seleção, reconstrução de relações no Angular ou serviço paralelo de busca. O frontend valida unknown e formata strings. Quantidades de grupos são metadados de apresentação; a soma monetária e elegibilidade são responsabilidade do backend.

## Banco e laboratório

Não há alteração física nem nova migração: a configuração é global na aplicação. SQLs históricos e fórmulas geradas permanecem intactos. O clone próprio kabum_commercial_20261217 deriva do clone canônico já migrado; não reaplicar 05–15 ou fixtures históricas. Nenhum banco anterior recebe escrita.

A guarda mantém o alvo anterior por padrão e só admite o novo clone quando kabum.catalog.physical-database=kabum_commercial_20261217 estiver explícito, com physical-model/isolation/experimental, runtime kabum_test, URL exata em 127.0.0.1:5434, identidade física e SQL conferidas. A nova configuração não aceita nomes arbitrários ou conexão externa. Runtime continua SELECT e EXECUTE incremental, sem escrita comercial direta.

## Limites

Sem checkout, cobrança, operadoras, assinatura, Prime, cupom, financiamento, cálculo de frete, administração editorial ou oferta comercial real. Não é autorização de produção. O povoamento demonstrativo é uma etapa posterior. Binário e esquema físico devem ser compatíveis; não apontar automaticamente o binário anterior ao modelo canônico.

## Seleção de testes PostgreSQL

No clone comercial, executar as seis suítes canônicas anteriores e CatalogCommercialPostgresTests, por --tests explícito ou filtro equivalente. CatalogPhysicalMigrationTests conserva seus 14 casos e scripts anteriores, mas não é pertinente a esta etapa: seu destino é o clone de recuperação físico anterior. A fixture agora recusa a seleção comercial antes de conectar. Não executar essa suíte histórica sem autorização própria e destino correspondente. A exclusão da seleção comercial não remove casos nem enfraquece suas asserções.

## Comentários adicionados

Nenhum comentário adicionado.
