# Anjel-AI — Protótipo Nativo Android

> ⚠️ **AVISO DE SEGURANÇA — LEIA ANTES DE INSTALAR**
>
> Este é um **protótipo mínimo, feito para testes**. Ele usa o
> Serviço de Acessibilidade do Android, que consegue ler a tela e
> tocar em botões como uma pessoa. Isso é poderoso e perigoso:
>
> - Ele lê tudo o que está na tela do app em primeiro plano.
> - Ele **nunca** envia mensagens sozinho no WhatsApp ou em
>   qualquer outro app de mensagens.
> - Ele **nunca** toca em botões de pagamento ou de confirmação
>   sem você confirmar a ação na tela do chat.
> - Ele **nunca** lê telas de apps de banco — o código se recusa
>   a listar nós quando o app em primeiro plano parece ser de banco.
> - **Nenhuma ação é executada sozinha.** A IA só propõe UMA
>   próxima ação em JSON, o app mostra a proposta, e só executa
>   depois que você tocar em **Confirmar**.
>
> Use de preferência num celular reserva ou de testes, e nunca
> num aparelho com contas bancárias que você não pode perder.
>
> **WhatsApp:** automatizar o WhatsApp pode violar os Termos de
> Uso do WhatsApp e levar à restrição ou ao banimento da conta.
> Este protótipo não envia mensagens no WhatsApp, não lê o
> histórico do WhatsApp e não deve ser usado para isso.

## O que é

Um app Android nativo mínimo, em Kotlin, com:

1. Um chat simples em português que fala com a Gemini direto
   do celular, só por HTTPS.
2. Um `AccessibilityService` (`AnjelAccessibilityService`) que
   lista botões clicáveis, toca num botão pelo texto exato,
   abre um app pelo nome do pacote, volta e rola a tela.
3. Uma camada de ferramentas simples: o chat pede à Gemini
   que proponha **uma** próxima ação em JSON
   (`open_app`, `tap_text`, `go_back`, `scroll` ou `ask_user`).
   O app mostra a proposta e só executa após confirmação.

## O que ele pode fazer (neste protótipo)

- Conversar com a Gemini em português e criar programas em HTML
  (como a versão web).
- Mostrar erros claros da API: 400, 403, 404, 429, 503 e falha de rede.
- Guardar a chave da Gemini só em `EncryptedSharedPreferences`
  (nada de chave no código e nada salvo em texto simples).
- Trocar o modelo entre `gemini-3.5-flash-lite` (padrão) e
  `gemini-3.8-flash`, ou digitar outro modelo.
- Propor uma ação por vez e executá-la só após você confirmar.
- Abrir um app instalado pelo nome do pacote, por exemplo
  `com.google.android.apps.maps`.
- Listar textos clicáveis na tela atual e tocar num deles.

## O que ele NÃO pode fazer ainda

- Não controla o celular sozinho, não faz várias ações em sequência
  sem confirmar cada uma.
- Não lê mensagens do WhatsApp, não envia mensagens, não lê
  notificações e não abre conversas específicas.
- Não lê telas de banco (bloqueado de propósito).
- Não tem backend: a chave fica no aparelho, protegida pelo
  `EncryptedSharedPreferences`, mas ainda é uma chave de cliente.
  Para distribuir o app, use um backend.
- Não foi compilado, instalado nem testado — estes arquivos são
  só o código-fonte.

## Permissões necessárias

- `INTERNET` — para falar com a API da Gemini por HTTPS.
- `ACCESS_NETWORK_STATE` — para verificar se há internet.
- Serviço de Acessibilidade — ativado manualmente em
  **Configurações → Acessibilidade → Anjel AI**.
  Sem isso, as ações de tela não funcionam; o chat continua
  funcionando.

## Como compilar no Android Studio

1. Instale o Android Studio (versão recente) com o SDK 34.
2. Abra a pasta `native-prototype/` como projeto.
3. Deixe o Android Studio baixar o Gradle e as dependências.
4. Conecte o celular com depuração USB ou use um emulador
   (Android 8.0 ou mais recente, `minSdk 26`).
5. Rode o app (`Run ▶`).
6. No app, cole sua chave da Gemini, escolha o modelo e toque
   em **Salvar chave**.
7. Ative o serviço em **Configurações → Acessibilidade →
   Anjel AI** e confirme.

## Como compilar pelo GitHub Actions (opcional)

Crie um workflow parecido com o da versão web, com:

- `actions/checkout`
- `setup-java` (Java 17, distribuição Temurin)
- `./gradlew assembleDebug`
- `upload-artifact` com o APK em
  `app/build/outputs/apk/debug/app-debug.apk`

Não suba sua chave da Gemini para o GitHub. A chave é digitada
no app, no celular.

## Estrutura

```
native-prototype/
  README.md
  settings.gradle.kts
  app/build.gradle.kts
  app/src/main/AndroidManifest.xml
  app/src/main/java/com/anjel/ai/MainActivity.kt
  app/src/main/java/com/anjel/ai/AnjelAccessibilityService.kt
  app/src/main/java/com/anjel/ai/GeminiClient.kt
  app/src/main/res/layout/activity_main.xml
  app/src/main/res/xml/accessibility_service_config.xml
```

## Riscos

- O Serviço de Acessibilidade vê a tela. Não use este protótipo
  em apps de banco, pagamento ou com dados sensíveis abertos.
- A automação do WhatsApp pode levar à restrição da conta.
  Não use este protótipo para enviar mensagens no WhatsApp.
- A chave da Gemini, mesmo criptografada no aparelho, pode gerar
  custos se alguém tiver acesso ao celular desbloqueado.
  Apague a chave no app quando não for usar.
- Este código é original e mínimo, feito para estudo. Revise o
  código antes de compilar e não instale APKs de fontes que você
  não confia.
