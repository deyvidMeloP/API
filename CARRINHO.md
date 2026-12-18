# Carrinho de visitante

A rota /cart compartilha o layout do catálogo. O detalhe adiciona a quantidade escolhida à mesma linha quando o ID já existe. Limites: vinte produtos distintos, 99 unidades por produto e corpo JSON de 8192 bytes no endpoint. O cabeçalho mostra a soma inteira das quantidades. Não há favoritos, autenticação, frete, checkout, pagamento real ou pedido.

## Persistência

localStorage kabum.cart.v1 contém somente {version:1,items:[{productId,quantity}]}. Formato, versão, tamanho, IDs, quantidades e duplicatas são validados. Dados inválidos não quebram a página e são informados; uma inclusão explícita inicia a seleção válida. Falha ou ausência de storage mantém a seleção em memória com aviso único no carrinho. Não se persiste nome, preço, desconto, estoque, condição ou total. Não há sincronização automática entre abas; recarregar lê o estado salvo. Não existe tabela de carrinho.

## Consulta atual

POST /api/catalog/cart/quote recebe somente items, com productId e quantity inteiros. Campos extras, dinheiro enviado pelo cliente, JSON com documentos adicionais ou chaves repetidas, IDs repetidos e limites excedidos recebem 400. É uma consulta: não escreve dados, não reserva/reduz estoque e não altera visitas. O runtime permanece SELECT e EXECUTE incremental já existente. O método adicional permitido no harness é exclusivamente POST nesse caminho, além das visitas já autorizadas.

Uma consulta JDBC em lote seleciona os IDs publicados com categoria principal ancestralmente visível. Ausente/oculto retorna UNAVAILABLE com produto, estoque e totais nulos. Não há aquisição integral nem chamada por linha. Respostas preservam a ordem solicitada. A transação é read-only REPEATABLE READ.

Linhas preservam a quantidade solicitada. READY, NO_PRICE, ZERO_PRICE, OUT_OF_STOCK, UNKNOWN_STOCK, DISABLED e QUANTITY_EXCEEDS_STOCK distinguem os estados. Excesso de estoque oferece correção explícita para o máximo atual; outros itens podem ser removidos. Nada é ajustado silenciosamente. EMPTY não tem totais; BLOCKED mantém linhas e omite o total completo; COMPLETE tem totais atuais.

## Dinheiro

BigDecimal calcula anunciado unitário já recebido do banco vezes quantidade. Pix usa o Pix unitário já arredondado, vezes quantidade; cartão usa o anunciado unitário vezes quantidade. Totais são somas dessas linhas; condições agregadas somente quando oferecidas por todas as linhas. Exemplo: 134.96 anunciado e 128.21 Pix por unidade, quantidade três: 404.88 anunciado/cartão e 384.63 Pix. Não se aplica 5% novamente ao total. A política permanece Pix 5%, até dez parcelas e mínimo de R$ 5 para duas ou mais parcelas.

Os planos são calculados sobre o cartão agregado, dividindo centavos inteiros e distribuindo o resto nas primeiras parcelas; não se somam planos de cada produto. Strings decimais BRL são usadas no HTTP/TypeScript. Com os limites definidos, o total máximo fica abaixo de 2×10^15; o contrato agregado tem capacidade maior que o preço unitário. O frontend formata os valores e escolhe planos recebidos, sem fazer aritmética monetária.

## Estados assíncronos e revisão

Abrir /cart e editar/remover itens reconsulta a seleção atual. switchMap cancela a aquisição antiga; loading e erro não mostram totais antigos. Retry explícito consulta novamente. Isso não garante cancelar SQL já iniciado. Consulta e edição não visitam produtos; navegar ao detalhe continua a tentativa centralizada já existente.

O laboratório desta etapa usa exclusivamente kabum_cart_20261218, clone próprio de kabum_populated_20261217 no cluster identificado 7713353416774040604, 127.0.0.1:5434. Destino explícito, perfil local, isolamento/experimental/physical-model, usuário runtime kabum_test, Hibernate validate e SQL init never. Não reaplicar carga ou migrações. Launchers e evidências ficam em D:/KabumValidacoes/kabum-cart-20261218.

## Comentários adicionados

Nenhum comentário adicionado.
