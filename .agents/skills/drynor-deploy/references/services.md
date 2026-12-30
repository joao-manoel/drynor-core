# API, workers, Vercel e bot

## API e workers na VPS caseira

Usar Docker Linux **local** com o Dockerfile/lockfile versionados. API atualmente usa Node 22 Alpine; Prisma e quaisquer módulos nativos precisam corresponder a Linux/musl/OpenSSL da imagem, não a node_modules gerado no Windows. Testar lint, typecheck, build e testes pertinentes; suites PostgreSQL reais para mudança transacional, em banco descartável local, sequenciais conforme AGENTS. Não trocar Node/Prisma/base image sem uma mudança deliberada de compatibilidade.

O Dockerfile atual inicia API com `prisma migrate deploy`; revisar migrations pendentes antes de qualquer restart. Usar a CLI do lockfile, nunca Prisma latest, migrate dev, db push, reset ou seed em produção. Schema primeiro com estratégia de expansão compatível com o código ativo, backup/restore verificados quando houver mudança e migrations em um executor controlado. Remoção de coluna/backfill destrutivo deve ser tarefa separada; rollback de imagem não desfaz dados. Overrides de comando só se revisados, não para pular migrations necessárias.

Enviar a imagem pronta com assets, migrations, gerador/CLI necessários e dist. Preservar o env remoto, alterando só chaves previstas, atomico/permissão restrita. Registrar symlink/release/imagens/volumes antes da promoção. Nunca copiar `.env` local para a VPS. Preservar `LOBBY_API_URL` da dedicada em **API e dois workers**, cookies, JWT, SMTP, S3 e Mercado Pago. Um env com tag antiga já causou risco de downgrade: comparar com a imagem real e fixar a release explicitamente.

Compose atual: profiles `hiscores` e `email`; inspeção/config precisa incluí-los para não esquecer workers. Recriar somente `api`, `progress-worker` e/ou `email-worker` afetados com `--no-build --no-deps`; não recriar PostgreSQL ou mudar seu volume/projeto. Não atualizar world/lobby para um deploy só de API. Respeitar drenagem do email-worker (60s no snapshot), cursores/locks de progresso e retries de entregas.

Validar `/health`, `/v1/world-status`, leitura autenticada mínima via lobby, status dos workers, fila/cursores e erros de sincronização. Site/SSO usam a mesma API. Testes do Hub precisam preservar a carteira/recibos e não efetuar compra real. Simulações financeiras ficam fora da produção. O script antigo `site/drynor-api/scripts/deploy-store-api.py` contém build remoto; não executar sua etapa build no novo fluxo.

## Site, auth e dashboard na Vercel

**Exceção confirmada pelo usuário: o build de release destes frontends é feito automaticamente na Vercel a partir do commit/push Git. Não substituir esse fluxo por prebuilt local nem desativar a integração.**

1. Descobrir projeto/team, repositório e branch de produção atualmente ligados. Inspecionar se preview/prod é disparado por cada branch. Não presumir que todo push é preview nem que commit local já disparou a Vercel: o evento remoto é o push/merge recebido pela integração.
2. No checkout original: revisar/commitar a mudança, executar lint, typecheck e testes disponíveis conforme AGENTS. Build local pode ser usado como check quando necessário, mas não é o artefato oficial enviado: a Vercel vai construir o commit no ambiente dela, com lockfile, Node e env configurados no projeto. Não enviar node_modules do PC.
3. Para branch de preview autorizada, fazer push e acompanhar o deployment do SHA exato. Para produção, integrar a revisão aprovada à branch configurada e fazer push somente quando as dependências estiverem prontas. Esse push pode publicar automaticamente: não tratá-lo como simples backup do Git. Não acionar um segundo deploy por CLI/conector se a integração já iniciou um.
4. Acompanhar build/deployment até READY, ou falha com diagnóstico limitado. Conferir commit, projeto e ambiente corretos, URL do deployment e domínio final/alias. Não declarar publicado só porque git push retornou sucesso ou o build local passou. Se o build remoto falhar, corrigir com novo commit; não reenviar repetidamente o mesmo conteúdo ou mudar secrets/Node sem evidência.
5. Preservar env de produção do provedor, cookie/SSO, API_URL, NEXT_PUBLIC_*, callbacks e política de acesso. Variáveis NEXT_PUBLIC são incorporadas no build. Não promover um preview com localhost/teste como se tivesse sido compilado para produção; seguir a integração/fluxo do projeto para gerar o build correto. Não puxar secrets para o PC sem necessidade.
6. Preview pode consultar produção se suas variáveis assim estiverem configuradas; ele não é isolamento de banco. Cookies .drynor.com/CORS podem não funcionar em vercel.app: não relaxar segurança para testar. Verificar SSO no domínio final depois da publicação e distinguir o que foi confirmado antes/depois. Não executar compras/cobranças reais como teste.
7. Para contrato novo, implantar primeiro a API compatível e depois os consumidores. Manter a URL/deployment anterior para rollback da promoção no provedor se necessário. Alinhar também o Git com um commit de reversão/correção para que o próximo push não reintroduza a falha; não fazer force-push ou confiar só num alias temporariamente revertido.

Site/auth/dashboard não exigem shutdown do jogo por serem frontends. Se uma mudança coordenada também afetar world/lobby, preparar compatibilidade e respeitar a janela explícita do jogo antes de publicar consumidores incompatíveis. Não desligar bancos, túneis ou outros projetos para publicar uma página.

## Bot Discord

Build Node 24 Linux no PC, scripts `check`, `test`, `build` conforme AGENTS/package; não usar a receita histórica que compila na caseira. Imagem pronta, `bot` apenas, sem alterar outros containers. Preservar shared/env e SQLite do bot com UID/GID corretos. Backup pela API SQLite/backup command ou janela própria, incluindo WAL; nunca copiar o arquivo ativo isoladamente.

Não iniciar bot local e produção com o mesmo token. Comandos slash e publicações não fazem parte automática de um deploy. Healthcheck de Gateway/heartbeat, integridade do SQLite e logs mínimos são probes; publicar uma mensagem ou disparar interações reais exige autorização e é teste distinto.

Wiki, mail, bancos, túneis, DNS e Tailscale são infraestrutura separada: inventariar dependências, não reconstruir ou reiniciar tudo porque um componente mudou.
