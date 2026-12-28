# CDG Browser — projeto Android inicial

Aplicativo independente criado do zero como navegador Android com Android WebView.

## Incluído nesta primeira versão
- Barra de endereço/pesquisa
- Página inicial com atalhos
- Abas múltiplas
- Voltar/avançar/recarregar
- Favoritos locais
- Histórico da sessão
- Downloads pelo DownloadManager
- Reprodução de vídeo HTML5 dentro das páginas
- Player HTML5 com controles CDG sobrepostos em tela cheia: reproduzir/pausar, busca na linha do tempo, mudo e sair da tela cheia
- Áudio HTML5 e controles oferecidos pelo player do site/WebView
- Alternância claro/escuro
- Alternância de navegação privada (não registra histórico da sessão)

## Não incluído
- Login ou serviços Samsung
- Sincronização em nuvem
- Bloqueador avançado de anúncios/rastreadores
- Proteção completa contra rastreamento
- Compatibilidade garantida com todos os players proprietários e DRM de sites (depende do site e do WebView)
- Perfil privado isolado por armazenamento separado

## Como gerar o APK
1. Abra a pasta no Android Studio (versão recente).
2. Aguarde a sincronização do Gradle.
3. Configure Android SDK 35 (ou ajuste compileSdk/targetSdk conforme o SDK instalado).
4. Use Build > Build Bundle(s) / APK(s) > Build APK(s).
5. O APK de depuração ficará em `app/build/outputs/apk/debug/app-debug.apk`.

O APK Samsung enviado foi tratado apenas como referência do produto; este projeto não incorpora código, bibliotecas ou serviços proprietários Samsung.
