# NitroPlay for Android TV

Cliente oficial do **NitroPlay** para Android TV, baseado em um fork customizado do [Wholphin](https://github.com/damontecres/Wholphin) (cliente open-source para Jellyfin).

## Customizações NitroPlay

- **Identidade visual completa NitroPlay**: nome do aplicativo (`NitroPlay`), `applicationId` dedicado (`com.nitroplay.tv`), ícones adaptativos/legados, banner Android TV e logo nas telas de conexão e seleção de perfil.
- **Servidor estático**: conectado diretamente à instância NitroPlay (`https://nitroplay.c-lot.co`), sem opção de trocar, adicionar ou remover servidores.
- **Integração automática com Seerr**: pré-configurado e fixado para `https://quero.itrio.com.br`, com autenticação automática usando as credenciais NitroPlay no login por usuário/senha e URL fixa no diálogo de configuração.
- **Atualizações**: apontado para as releases deste repositório (`itrio/nitroplay-androidtv`).

## Build local

```bash
./gradlew assembleDefaultDebug
```

Os APKs gerados ficam em `app/build/outputs/apk/default/debug/`.

## Créditos e Licença

Baseado no projeto open-source [damontecres/Wholphin](https://github.com/damontecres/Wholphin). Consulte o arquivo [LICENSE](LICENSE) para detalhes de licenciamento.
