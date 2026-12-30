# Inventário operacional

Snapshot validado após a migração de 30/12/2026; reconsultar antes de cada operação.

| Componente | Checkout original | Destino atual | Saída de deploy |
|---|---|---|---|
| World | `A:/dev/drynor/drynor-world-server` | Dedicada `89.213.41.129`, `/opt/drynor/production`, projeto `drynor-game`, serviço `world` | JAR/gameplay em imagem Linux amd64; JDK 26 |
| Lobby | `A:/dev/drynor/drynor-lobby-server` | Mesmo projeto/host, serviço `lobby` | installDist em imagem Linux amd64; JDK 26 |
| Core/CS2 | `A:/dev/drynor/drynor-core` | Dependências dos servidores; sem processo independente | Recompilar consumidores efetivos |
| Cache | `cache-unpacked` → `A:/dev/drynor/cache` | Cache único montado por lobby/world | Apenas payload correspondente ao cache ativo, versionado na fonte |
| API | `site/drynor-api` | VPS caseira, `/home/neto/drynor-api/current`, projeto `drynor-api`, `drynor2-api` | Imagem Linux amd64, Dockerfile Node 22 Alpine |
| Progresso/hiscores | Mesmo checkout/imagem da API | `progress-worker`, profile `hiscores` | Atualizar quando afetado; não esquecer a mesma release da API |
| E-mail | Mesmo checkout/imagem da API | `email-worker`, profile `email` | Mesma configuração/segredos; drenagem e retries preservados |
| Site | `site/drynor-web` | Projeto Vercel existente, `drynor.com`/`www` | Build automático Vercel por push Git |
| Auth | `site/drynor-auth` | Vercel, `auth.drynor.com` | Build automático Vercel por push Git, sessão compartilhada |
| Dashboard | `site/drynor-dashboard` | Vercel, `admin.drynor.com` | Build automático Vercel por push Git, API primeiro se contrato mudou |
| Cliente | `drynor-client-v2` | GitHub `drynor-rsps/drynor-client-release` | JAR + Windows runtime, JDK 19, manifests separados |
| Launcher | `drynor-launcher` | GitHub configurado no electron-builder | Instaladores e metadata electron-updater |
| Bot Discord | `drynor-bot-discord` | VPS caseira, projeto `drynor-bot-discord`, serviço `bot` | Imagem Node 24 Linux; SQLite persistente |
| Wiki | Sem checkout presumido; usar skill wiki | Serviço próprio já existente | Fora do deploy comum; encaminhar a skill wiki para conteúdo, inspecionar infra se houver pedido específico |

As entradas de checkout sem prefixo são relativas a `A:/dev/drynor`. Ler `.vercel/project.json` sem segredos e confirmar o projeto ligado; não presumir hospedagem pela presença de um domínio Cloudflare. Site/auth/dashboard não foram migrados para a dedicada junto com o jogo.

## Persistência e rede

- Dedicada: 5 GB RAM/2 vCPU; world/lobby/Mongo têm orçamento próprio. Não subir uma segunda instância autoritativa, “blue-green” com o mesmo Mongo, ou testes que consumam fila/alterem contas reais.
- Compose vigente do jogo: `compose.candidate.yml` **mais** `compose.activate.yml`. O nome candidate é histórico: usar só esse arquivo perde a configuração pública. `compose.verify.yml` é somente ensaio e desativa Hub/progresso. Descobrir os arquivos atuais pelas labels/runtime; não assumir esses nomes para sempre.
- Dados ativos: `/opt/drynor/production/world/data`, `world/plugins`, `cache`, volume `drynor-production_mongo_data`. O banco antigo da caseira está retido, **não é mais a autoridade**. Não ressuscitar `/home/neto/drynor-rsps` nem usar `/opt/drynor/standby`.
- Lobby/world públicos: `lobby.drynor.com:43594` e `world1.drynor.com:43595`, DNS-only. API privada: Tailscale `100.89.153.28:4040`. Mongo 27017/social 4041 não publicados; 43596 loopback.
- A API e ambos os workers precisam manter `LOBBY_API_URL=http://100.89.153.28:4040` e as chaves existentes. World usa `https://api.drynor.com` e `https://auth.drynor.com`. Não voltar ao antigo `http://lobby:4040` da caseira.
- PostgreSQL `drynor2-api-postgres`, volume `drynor2-api-postgres`, guarda o saldo único, compras, Premier, sessões e auditoria; permanece na caseira. Não recriar esse serviço durante deploy de código.
- Mercado Pago é produção: preservar modo, coletor, token, assinatura, webhook `https://api.drynor.com/v1/store/webhooks/mercado-pago`, retorno e idempotência. Não mudar para sandbox ou fazer cobrança real como smoke test.

## Acesso

- Dedicada: OpenSSH com known_hosts estrito, identidade `C:/Users/netoc/.ssh/drynor-vps-dedicada`, chave criptografada carregada no ssh-agent. Não ler a chave, remover sua senha, aceitar host divergente nem enviar seu conteúdo.
- Caseira: usar a skill instalada `vps-caseira` e seu helper; credenciais permanecem fora do Git e de argumentos/logs. Falta de agente/credencial bloqueia acesso, não autoriza bypass.
- GitHub e Vercel: usar login já configurado; não registrar tokens ou env. Descobrir os conectores disponíveis antes de optar por fallback CLI.

Evidência histórica: `A:/dev/drynor/DOCS/infra/dedicated-vps-20261230/README.md`. A documentação registra o ocorrido, não é comando para repetir migração/restauração.
