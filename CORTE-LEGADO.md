# Fronteira de compatibilidade das leituras antigas

ProductVisitController e ProductVisitService mantêm POST /api/products/{id}/visits independente das oito leituras antigas. O repository conserva o incremento atômico COALESCE + 1, 204 para sucesso, 404 para ausente e 400 para ID inválido. Não há leitura/escrita de total enviado pelo cliente nem retry automático.

No perfil local, kabum.legacy.reads-enabled=false impede o registro de ProductController e ProductService. As oito rotas integrais retornam 404 e não possuem fallback. O catálogo por ID e as visitas continuam funcionando. Perfis, identidade de banco, confirmações explícitas, Hibernate validate e SQL init never não foram relaxados.

O padrão sem propriedade continua true para compatibilidade com o frontend ainda publicado. A proposta futura de corte coordenado é um patch externo separado: muda somente o padrão das duas condições para false e sua regressão, conservando ativação explícita true para reversão durante a transição. Revisar consumidores externos antes de aplicar; este trabalho não publica ou ativa esse corte.

As sete entidades/repositories de leitura antigas permanecem para essa compatibilidade externa e validação do esquema existente. Product/ProductRepo também são necessários às relações JPA e ao incremento. public.product, public.images, views e FKs continuam necessários ao novo catálogo. Nenhuma tabela, coluna, constraint, índice, função, permissão ou fixture é removida por este trabalho. Migração física e monetária continuam tarefas separadas.

O laboratório existente contém 05/07/08/09. Confirmar processo/diretório/listener e system_identifier antes de SQL; não reaplicar scripts, não iniciar Neon/Render/5432/5433. Dados reais dos testes e contadores devem ser restaurados antes do encerramento.

## Comentários adicionados

Nenhum comentário adicionado.
