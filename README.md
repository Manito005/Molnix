# Jarvis para Android (5 até 17)

Assistente de voz nativo (Kotlin). Você fala, a IA (Groq ou Gemini, com a SUA chave) entende e o app executa:
abrir/fechar apps, sites, pastas, música, vídeo, ligar, WhatsApp, navegação, lanterna, volume, alarme, timer,
configurações, câmera, Voltar/Início/Recentes/Bloquear/Captura.

## Como gerar o APK pelo GitHub (sem PC)

No Termux:

    termux-setup-storage
    pkg install git unzip -y
    cp ~/storage/downloads/Jarvis-Android.zip ~ && cd ~
    unzip Jarvis-Android.zip && cd Jarvis-Android
    git init && git add -A && git commit -m "jarvis"
    git branch -M main
    git remote add origin https://github.com/SEU_USUARIO/jarvis.git
    git push -u origin main

(crie antes o repositório vazio "jarvis" no GitHub; na senha do push use um Personal Access Token com permissão "repo" e "workflow")

Depois: aba **Actions** > "Build APK" (roda sozinho, ~5 min) > ao terminar, baixe o `.apk` em
**Releases** (lado direito do repositório) ou no artefato "Jarvis-APK" (vem num .zip).
Instale o `app-debug.apk` (permita "instalar apps desconhecidos").

## Primeiro uso

1. Abra o app, permita Microfone, Contatos, Telefone e Notificações.
2. Toque no ⚙: cole a chave de API (Groq: console.groq.com/keys | Gemini: aistudio.google.com/apikey).
3. Escolha voz, idioma, tema de cores e estilo (Orbe, Reator Arc, Ondas).
4. Para FECHAR apps: ative a acessibilidade do Jarvis. No Android 13+, se o item estiver cinza:
   Configurações > Apps > Jarvis > menu ⋮ > "Permitir configurações restritas".
5. Para a palavra "Jarvis" em segundo plano: ligue a chave no ⚙ e permita "exibir sobre outros apps"
   e "sem otimização de bateria".

## Limites do Android (não dá pra contornar sem root)

- Ligar/desligar Wi-Fi, Bluetooth e dados: o Android 10+ só permite abrir a tela correspondente.
- Tocar vídeo/música automaticamente depende do app instalado (o Jarvis abre a busca/reprodução).
- Mensagem de WhatsApp: abre o chat com o texto pronto; você toca em enviar.
- Android 5 e 6 antigos podem falhar no HTTPS com as APIs por certificados desatualizados.
