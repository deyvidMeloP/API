# Inicialização segura e integração local

Nota de versão: este documento conserva o diagnóstico/procedimento e, quando houver, os resultados históricos do protótipo. A operação e o modelo físico atuais do clone próprio estão em [MODELO-FISICO.md](MODELO-FISICO.md). Não usar os destinos/rollbacks históricos para executar a proposta canônica, nem reaplicar 01–09.

## Política da proposta revisada

Nenhuma execução tem fallback implícito para produção. Sem perfil ativo, perfil desconhecido ou combinação de perfis, o EnvironmentPostProcessor interrompe a inicialização antes dos initializers/beans. Um perfil default não substitui a escolha explícita de spring.profiles.active. spring.factories registra a proteção depois de ConfigData e antes de criar o datasource.

- Gradle bootRun escolhe local por padrão. Argumentos explícitos têm precedência; a configuração final continua sujeita à proteção.
- Eclipse deve definir --spring.profiles.active=local nos argumentos da aplicação, ou SPRING_PROFILES_ACTIVE=local. Sem isso, iniciar o main é recusado.
- java -jar deve informar --spring.profiles.active=local ou SPRING_PROFILES_ACTIVE=local no ambiente de desenvolvimento.
- gradlew.bat test usa perfil test e exclui o grupo postgres. Testes MVC e provas negativas não conectam a banco.
- gradlew.bat postgresTest usa integration e exige KABUM_ISOLATED_DATABASE=true. Não executar antes da confirmação física do banco e preparação revisada do esquema.

## Perfis local, test e integration

Datasource vem de KABUM_TEST_DB_URL, KABUM_TEST_DB_USERNAME e KABUM_TEST_DB_PASSWORD. Variáveis legadas DB_URL/DB_USERNAME/DB_PASSWORD não são fallback. Exigir KABUM_ISOLATED_DATABASE=true, banco/usuário kabum_test, URL PostgreSQL loopback (localhost, 127.0.0.1 ou ::1), sem credenciais ou parâmetros de encaminhamento. Exemplo público sem senha: jdbc:postgresql://127.0.0.1:5433/kabum_test.

As senhas devem ser exclusivas de teste e mantidas fora do Git. Loopback não prova isolamento: confirmar identidade do processo/cluster e ausência de proxy/túnel para o Neon antes de autorizar conexões.

O Binder do Spring verifica os valores finais, incluindo overrides de argumentos e nomes relaxados de variáveis. A URL principal não pode ser substituída por conexão própria do Hikari, JNDI, propriedades internas de datasource ou credenciais do pool. Ajustes de tamanho/timeouts do pool continuam possíveis. Propriedades Hibernate/JPA de conexão são recusadas. Inicialização SQL deve ser never; generate-ddl false; ações nativas JPA de esquema none. ddl-auto e hbm2ddl.auto aceitam somente validate ou none. Não usar update/create/create-drop para preparar testes.

## Requisitos de um futuro deploy no Render

Esta proposta muda deliberadamente a política de bootstrap. Não publicar o jar sem adaptar e revisar o ambiente do Render. Dockerfile/ENTRYPOINT continuam java -jar app.jar; não é necessário mudar a imagem ou as dependências. Antes de um futuro deploy:

1. Definir SPRING_PROFILES_ACTIVE=production explicitamente.
2. Definir KABUM_PRODUCTION_DATABASE=true somente no serviço publicado cuja identidade do banco foi revisada. Essa confirmação não deve existir no ambiente local.
3. Preservar DB_URL, DB_USERNAME e DB_PASSWORD existentes no gerenciador de segredos do Render. Não copiá-los para testes, frontend ou Git.
4. Confirmar o esquema em ambiente apropriado antes do deploy: production agora usa validate, generate-ddl=false e SQL init never. Não existe DB_DDL_AUTO para reativar update silenciosamente; tentativas de geração de esquema são recusadas. Se validate falhar, revisar a divergência e propor a migração separadamente, sem alterar produção automaticamente.
5. Definir ou confirmar KABUM_CORS_ALLOWED_ORIGINS=https://deyvidmelop.github.io. Não acrescentar /siteKabum/ à origem. Outros domínios HTTPS precisam de confirmação e inclusão explícita.

Sem perfil e confirmação de produção, o novo artefato falha por intenção. Isso é uma exigência de migração da configuração do próximo deploy, não uma alteração realizada na implantação atual. O sistema publicado não foi reiniciado nem modificado. Selecionar production e fornecer conscientemente a confirmação e credenciais permite banco externo por design; essas escolhas exigem revisão operacional.

## CORS

A origem https://deyvidmelop.github.io foi confirmada por GET do HTML de https://deyvidmelop.github.io/siteKabum/, resposta 200 sem redirecionamento e base href=/siteKabum/. JavaScript publicado não foi executado. A API administrativa de Pages não pôde ser consultada; não se afirma inventário completo de outros domínios/ambientes. A evidência completa fica no relatório externo da revisão.

Perfis isolados permitem somente origens de loopback, inicialmente http://localhost:4200 e http://127.0.0.1:4200. KABUM_CORS_ALLOWED_ORIGINS aceita lista explícita; em produção as origens devem ser HTTPS e não loopback. GET, POST e preflight OPTIONS são suportados; Content-Type permitido e credenciais CORS desabilitadas. Origens não listadas e métodos de preflight não autorizados são recusados. CORS não é autenticação e não restringe clientes fora do navegador.

## Contratos preservados

GETs /api/products, /images, /brands, /departments, /section, /subsection, /categories e /productCategory retornam arrays das entidades. POST /api/products/{id}/visits continua incremental/atômico, 204 sem corpo e 404 quando o produto não existe. Não foram alterados controllers além da remoção do wildcard, serviços, repositories, entidades ou caminhos. MockMvc valida a serialização; persistência ainda não foi testada nesta etapa.

## Próxima integração real

PostgreSQL 16.2 e seus utilitários estão instalados, e um serviço local PostgreSQL está em execução; sua identidade e seus bancos não foram inspecionados. Docker CLI está instalado, mas o engine não estava disponível na revisão. Não houve instalação, início de serviço, provisionamento, migração ou conexão.

Na próxima tarefa, preferir um cluster PostgreSQL 16 separado em D:/KabumValidacoes/Postgres/kabum_test, porta livre 5433, escuta apenas 127.0.0.1, autenticação scram-sha-256 e senha local exclusiva. Isso evita assumir isolamento do serviço existente. Alternativa: iniciar o engine Docker sob autorização e executar PostgreSQL com volume/rede dedicados, imagem de versão fixada e porta publicada somente em loopback; não usar o socket/serviço real para inferir isolamento automaticamente.

Criar banco kabum_test e papel runtime kabum_test NOSUPERUSER/NOCREATEDB/NOCREATEROLE/NOREPLICATION; preparar o esquema com um papel proprietário separado e conceder apenas os privilégios necessários ao runtime. Não usar qualquer URL, senha ou dump do Neon. Registrar identidade do cluster/processo e destino da porta antes das primeiras consultas.

Preparar DDL revisado a partir das oito entidades versionadas, respeitando a PhysicalNamingStrategyStandardImpl e case folding do PostgreSQL. IDs são atribuídos pela aplicação/fixtures, sem GeneratedValue; relações são IDs escalares, sem associações JPA. Tabelas: product, images, brands, departments, section, subsection, categories e product_category. Integer/int vira integer; Double, double precision; String sem tamanho explícito, varchar(255). Validar os nomes exatos das colunas e nullability inferível, sem afirmar que o esquema do Neon corresponde. Não acrescentar constraints de negócio presumidas sem revisão.

Fixtures mínimas: produtos com espaços/acentos/%/nomes especiais, múltiplas imagens e ausência de imagens; seções/subseções, categorias em dois grupos e hierarquia, IDs esparsos, relações representativas; estoque/desconto/preço e visitas em limites pertinentes. Dados inválidos devem ser cenários isolados, sem corromper a fixture de sucesso. Conferir IDs exatos nos filtros e no detalhe.

Depois de conferir isolamento, executar validate/contextLoads, testes repository reais e oito GETs com JSON real. Verificar persistência após commit/reabertura da sessão, rollback, visitas a produto inexistente e COALESCE de contador legado nulo sem materializar o null num atributo Java primitivo. Para concorrência: 20 clientes liberados por latch antes das transações, 25 POSTs por cliente, 500 respostas 204 e total final exatamente inicial+500 por consulta independente após os commits. Nenhum cliente envia valor absoluto. Testar também produto diferente em paralelo e erro sem perda dos dados anteriores.

Somente então iniciar Spring local e Angular development, com os KABUM_TEST_DB_* e confirmação exclusivos do teste. Validar CORS/preflight reais, Home/filtros/detalhes/retorno e persistência do incremento. A configuração de produção não participa desse processo. Toda limpeza futura deve atuar somente nas fixtures e no cluster isolado previamente identificados.
