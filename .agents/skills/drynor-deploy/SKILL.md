---
name: drynor-deploy
description: Prepara e executa deploys e releases do Drynor com builds locais e artefatos prontos para VPS/desktop, e sites publicados pelo build automático da Vercel via Git. Use para world, lobby, API/workers, site, auth, dashboard, cliente, launcher, cache e bot, com continuidade após shutdown programado pelo usuário.
---

# Deploy do Drynor

Fonte versionada: `A:/dev/drynor/drynor-core/.agents/skills/drynor-deploy`. A instalação em `~/.codex/skills/drynor-deploy` deve refletir a mesma revisão. Esta skill incorpora a regra do usuário de 30/12/2026 e substitui os procedimentos históricos de build remoto/parada automática. Não concede autorização para implantar componentes fora do pedido.

## Regras que determinam o fluxo

- **VPS/desktop: compilar, testar e empacotar no PC.** Enviar imagens Linux/artefatos já prontos; VPS não executa Gradle, npm ci, tsc, Next build ou Docker build. Reutilizar o mesmo artefato testado na promoção e no rollback.
- **Exceção explícita do usuário: site, auth e dashboard mantêm build automático na Vercel após push do commit para a branch configurada.** Fazer verificações locais adequadas; não desligar a integração Git, exigir prebuilt ou subir imagem desses frontends para VPS por conta própria. O push da branch de produção pode publicar: tratar esse push como etapa de deploy.
- **Nunca interromper world/lobby ativos por iniciativa do agente.** Não executar stop, restart, kill, down, recreate, troca de bind/cache ou sinal de shutdown nesses serviços enquanto ativos, inclusive em falha/rollback. `compose up` pode recriar e interromper: também está sujeito à regra. O usuário faz o shutdown programado e depois autoriza continuar. Essa etapa não pode ser dispensada por pressa, zero jogadores ou um pedido inicial de deploy.
- Construir e carregar imagens sem mexer nos containers ativos. Somente após todo o preparo: informar release, componentes afetados, verificações e recuperação; pedir o shutdown e **encerrar a etapa aguardando a resposta**. Não existe aprovação por tempo decorrido. Reabrir o plano se o artefato/escopo mudar.
- Ao receber “pode continuar”, reconsultar o estado real: serviços afetados parados, jogadores zero e saves/flush confirmados. Zero jogadores, timeout, `/health` indisponível ou uma mensagem do usuário isolada não provam parada. Se o Docker reiniciou o jogo automaticamente, avisar e aguardar a parada efetiva; não parar a nova instância por conta própria.
- Trabalhar nos checkouts originais `A:/dev/drynor`, com Git. Não clonar, criar worktrees, editar uma segunda cópia do projeto ou publicar fonte sem commit. Preservar mudanças alheias. Ler AGENTS do dono e padrões compartilhados antes de editar.
- Preservar saves, volumes, env de produção, identidades e recibos financeiros. Não copiar configuração/contas de desenvolvimento sobre produção. Nunca `down -v`, `git clean -fdx`, reset destrutivo, prune global ou limpeza de volumes para “facilitar” o deploy.
- Não usar Computer Use. Usar shell, APIs e conectores; pedir ao usuário o teste visual do cliente/launcher quando necessário. Não enviar anúncio Discord nem registrar comandos do bot sem autorização específica.

## Escolher apenas as referências pertinentes

| Pedido | Ler |
|---|---|
| Destino, dependências e credenciais | [inventário](references/inventory.md) |
| World, lobby, core/CS2 e cache | [jogo e shutdown](references/game.md) |
| API, workers, site, auth, dashboard e bot | [serviços e Vercel](references/services.md) |
| Cliente e launcher | [releases desktop](references/desktop.md) |
| Qualquer release: Git, artefatos, espaço e recuperação | [artefatos e retenção](references/artifacts.md) |

O inventário é um ponto de partida, nunca substitui inspecionar containers, mounts, imagens, Compose/env efetivo e configuração do provedor. Antes de tocar Vercel, confirmar projeto/team, branch e integração Git atual. Não criar projeto novo por link incorreto nem desativar o build automático escolhido pelo usuário.

## Executar em fases verificáveis

1. **Inspecionar.** Identificar ambiente, pedido, contratos afetados, revisões atuais, espaço/RAM, mecanismo de publicação automática e dados persistentes. Registrar o estado anterior sem segredos em `DOCS/deploy/<release>/`. Escolher somente as unidades afetadas, incluindo dependências realmente necessárias.
2. **Fixar a fonte.** Revisar diff, testar, commitar só o trabalho da tarefa e integrar à main quando for gerar release de produção. Verificar origem/ref remota; registrar SHA completo de cada repositório, inclusive core/CS2/cache quando entram no payload. Detectar mudanças em inputs de build sem exigir commit de documentos alheios. Mudança após o build invalida a identificação se entrar no artefato. Na Vercel, reservar o push que publica produção para a etapa de ativação.
3. **Build.** Para VPS/desktop, usar build local com lockfile e toolchain do projeto, um Gradle de composite por vez. Em imagens/functions Linux, usar Docker Linux local e runtime/ABI compatível; não enviar node_modules do Windows. Testes financeiros somente em banco descartável local. Verificar a inicialização Linux sem conectar fixtures à produção. Nos frontends Vercel, realizar checks locais e deixar o build de release para o Git integration; não confundir checks locais com o deployment remoto concluído. “Check de ferramentas” não significa build ou deploy validado.
4. **Preparar.** Nos frontends Vercel, registrar SHA, branch e projeto/ambiente, sem pacote Docker. Para VPS/desktop, selar manifest com release, commits, plataforma, hashes/tamanhos, testes e unidades. Transferir para staging privado com `.part`, verificar hash antes de carregar e fixar tags imutáveis. Não sobrescrever o ativo, trocar symlink ativo ou subir serviços para testar a transferência. Preservar o rollback anterior. Output de `compose config` completo pode expor segredos; usar `--quiet` ou ler em memória selecionando metadados seguros.
5. **Aguardar a janela do jogo, se aplicável.** Tudo deve estar pronto antes de solicitar shutdown. Exemplo: “Release X pronta, imagem enviada e conferida. Pode fazer o shutdown programado dos serviços Y? Vou aguardar você confirmar para continuar.” Vincular a retomada à mesma release. Validar estado recente e saves depois da resposta; atualizar também o backup consistente necessário com o estado já parado.
6. **Ativar somente o alvo.** Na Vercel, seguir o push/deployment do commit e conferir domínio/ambiente; não aplicar o fluxo de upload Docker. Para VPS, verificar manifesto, estado e janela; evitar corrida com outros deploys. Usar a composição e projeto corretos com imagem já carregada, `--no-build`, serviços explícitos e sem recriar banco/dependências por conveniência. Nunca usar scripts legados que escondem stop/build. Não reabrir automaticamente serviços parados por outro motivo.
7. **Conferir e encerrar.** Prontidão e contrato funcional, logs limitados, mounts, OOM/restarts e dependências; para jogo, registro do mundo, login, Hub e retorno ao lobby testados pelo usuário. Registrar resultado e limitações, concluir limpeza do que esta execução criou e informar versão, validações e pendências. Falha exige diagnóstico, não loop de restart/deploy.

## Guard auxiliar e limite de confiança

`python scripts/release_guard.py verify --manifest <manifest.json>` verifica os arquivos locais selados. `gate` aplica-se a bundles locais de VPS/desktop (não ao build Git da Vercel), acrescenta validação do staging e, para serviços de jogo, da confirmação de retomada e da evidência de parada recente. Ler o contrato em [artefatos](references/artifacts.md).

O guard só lê arquivos: não faz SSH, shutdown, deploy, limpeza ou autenticação do usuário. Campos declarados no JSON **não provam** teste, upload ou consentimento. Produzir a evidência a partir de observação real; usar `--user-continued` apenas quando houver resposta explícita na conversa. Não regenerar evidência com “parado” presumido nem reutilizá-la após reinício.

Em rollback de world/lobby, a mesma pausa vale se houver processo ativo. Depois de qualquer escrita nova, não restaurar saves antigos junto com a imagem anterior. Preservar o estado atual e avaliar compatibilidade de schema/recibos; imagem anterior não desfaz migração de dados.
