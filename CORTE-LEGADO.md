# Fronteira de compatibilidade das leituras antigas

ProductVisitController e ProductVisitService mantêm POST /api/products/{id}/visits independente das oito leituras antigas. ProductVisitRepository executa a função restrita de incremento atômico, 204 para sucesso, 404 para ausente e 400 para ID inválido. Não há leitura/escrita de total enviado pelo cliente nem retry automático.

No perfil local, kabum.legacy.reads-enabled=false impede o registro de ProductController e ProductService. As oito rotas integrais retornam 404 e não possuem fallback. O catálogo por ID e as visitas continuam funcionando. Perfis, identidade de banco, confirmações explícitas, Hibernate validate e SQL init never não foram relaxados.

O padrão sem propriedade continua true para compatibilidade com o frontend ainda publicado. A proposta futura de corte coordenado é um patch externo separado: muda somente o padrão das duas condições para false e sua regressão, conservando ativação explícita true para reversão durante a transição. Revisar consumidores externos antes de aplicar; este trabalho não publica ou ativa esse corte.

As entidades/repositories de leitura antiga permanecem somente como adapters de compatibilidade externa. As relações novas usam CatalogProduct, e as visitas têm repository JDBC próprio. public.product/public.images são views; as outras seis tabelas antigas ficam em compatibility com views públicas. A fonte comercial é exclusivamente catalog.product. Ver MODELO-FISICO.md para a migração e a retirada futura dos adapters.

O laboratório existente contém 05/07/08/09. Confirmar processo/diretório/listener e system_identifier antes de SQL; não reaplicar scripts, não iniciar Neon/Render/5432/5433. Dados reais dos testes e contadores devem ser restaurados antes do encerramento.

## Comentários adicionados

Nenhum comentário adicionado.

## Campos antigos ausentes no catálogo povoado

O adapter Product usa Integer nullable para scId e sbcId, coerente com os inteiros anuláveis de public.product/compatibility.product_record. Produtos sem classificação antiga conservam null no JSON; os IDs antigos presentes continuam números. Não se infere classificação por nomes, não se altera o catálogo e não se fabrica identificador zero.

A regressão PostgreSQL compara os dois campos de todos os produtos por identidade com a view, incluindo nulos; a bateria existente mantém a verificação dos oito arrays HTTP. A compatibilidade é habilitada explicitamente apenas no teste isolado. O perfil local continua desativado e o padrão externo permanece vigente.
