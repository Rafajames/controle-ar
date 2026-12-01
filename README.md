# Controle Ar

Aplicativo Android Kotlin para controle de ar-condicionado por infravermelho (IR), usando o emissor integrado do telefone.

## Estado do projeto
Em desenvolvimento. A transmissão ainda precisa ser validada fisicamente no aparelho de ar-condicionado. O projeto não declara compatibilidade confirmada apenas porque o Mi Remote usa um perfil Gree.

## Decisões
- Kotlin, Android nativo, sem bibliotecas pesadas.
- minSdk 24 / targetSdk 34.
- Microfone fica fora da primeira fase.
- A busca inicial transmite somente estados com Power = ON.
- Nenhuma etapa de descoberta envia Power = OFF.
- O envio Android bem-sucedido confirma apenas que o sistema aceitou a transmissão, não que o ar recebeu o sinal.
- Mi Remote "Gree 21" é uma pista, não uma identificação definitiva.

## Compilar
Abra o repositório no Android Studio (Jellyfish ou mais recente) e aguarde a sincronização do Gradle. Também há workflow GitHub Actions para gerar APK debug.

## Segurança de teste
A primeira validação deve ocorrer com o ar já ligado. A busca transmite apenas comandos ON, inicialmente com configuração conservadora. Mudanças de temperatura/modo serão testadas apenas após identificar um perfil compatível.
